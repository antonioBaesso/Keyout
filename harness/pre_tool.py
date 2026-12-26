#!/usr/bin/env python3
"""Hook PreToolUse: barra adb fora do emulador, git push forçado e exclusão de testes.

É uma proteção contra acidentes, não uma sandbox: lê o texto do comando e não enxerga o que
um script ou programa chamado por ele faz.
"""
import fnmatch
import glob
import json
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = os.path.abspath(os.environ.get("CLAUDE_PROJECT_DIR", Path(__file__).resolve().parent.parent))

SHELLS = {"sh", "bash", "zsh", "fish", "dash", "ksh"}
# Comandos que só citam os nomes procurados, sem executá-los.
TEXT_ONLY = {"echo", "printf", "grep", "egrep", "fgrep", "rg", "cat", "ls", "head", "tail", "less", "which",
             "type", "file", "stat", "wc", "sed", "awk", "man", "test", "[", "cp", "chmod", "pgrep", "pkill",
             "killall", "ps", "mkdir", "touch"}
RESERVED = {"if", "then", "elif", "else", "do", "while", "until", "!", "{", "time"}
ASSIGNMENT = re.compile(r"(\w+)=(.*)", re.S)
HEREDOC = re.compile(r"([^\n]*)(?<!<)<<(?!<)-?\s*(['\"]?)(\w+)\2([^\n]*)\n(.*?\n)??\s*\3(?=\n|$)", re.S)

EMULATOR = re.compile(r"emulator-\d+")
ADB_WITHOUT_DEVICE = {"devices", "version", "help", "start-server", "kill-server", "disconnect", "mdns"}
DELETERS = {"rm", "unlink", "rmdir", "shred", "trash", "trash-put"}
TEST_PATH = re.compile(r"(^|/)src/(test|androidTest)\w*(/|$)|\w+Tests?\.(kt|java)$|(^|/)test_\w+\.py$")
SKIPPED_DIRS = {"build", ".git", ".gradle", ".kotlin", ".venv"}


# --- Leitura do comando ---------------------------------------------------------------------

def drop_heredocs(text):
    """Remove o corpo dos heredocs, que é texto, exceto quando ele alimenta um shell."""
    def replace(match):
        before, _, _, after, body = match.groups()
        runs = SHELLS & {os.path.basename(w) for w in re.split(r"[\s|;&]+", before + " " + after)}
        return f"{before} {after}" + (f"\n{body or ''}" if runs else "")
    return HEREDOC.sub(replace, text)


def segments(text):
    """Divide o texto em comandos simples, cada um como lista de palavras sem aspas."""
    text = drop_heredocs(text).replace("\\\n", " ")
    result, words, word, quote, i = [], [], None, None, 0
    while i < len(text):
        char = text[i]
        if quote:
            if char == quote:
                quote = None
            elif char == "\\" and quote == '"' and i + 1 < len(text):
                i += 1
                word += text[i]
            else:
                word += char
        elif char in "'\"":
            quote, word = char, word or ""
        elif char == "\\" and i + 1 < len(text):
            i += 1
            word = (word or "") + text[i]
        elif char == "#" and word is None:
            while i + 1 < len(text) and text[i + 1] != "\n":
                i += 1
        elif char == "&" and (text[i - 1:i] in {">", "<"} or text[i + 1:i + 2] == ">"):
            word = (word or "") + char  # redirecionamento, como 2>&1
        elif char in " \t\r\n;|&()`":
            if word is not None:
                words.append(word)
                word = None
            if char not in " \t\r" and words:
                result.append(words)
                words = []
        else:
            word = (word or "") + char
        i += 1
    if word is not None:
        words.append(word)
    return result + [words] if words else result


def expand(word, variables):
    known = {**os.environ, **variables}
    word = re.sub(r"\$\{(\w+)\}|\$(\w+)", lambda m: known.get(m[1] or m[2], m[0]), word)
    return os.path.expanduser(word)


def inspect(text, cwd, variables=None):
    """Devolve o motivo do bloqueio ou None."""
    variables = dict(variables or {})
    everything = segments(text)
    for raw in everything:
        words = [expand(w, variables) for w in raw]
        if "$" in raw[0] and " " in words[0]:  # CMD="adb shell"; $CMD
            words = words[0].split() + words[1:]
        for word in words:
            for inner in re.split(r"\$\(|`", word)[1:]:
                if reason := inspect(inner, cwd, variables):
                    return reason
        while words and words[0] in RESERVED:
            words = words[1:]
        exported = bool(words) and words[0] in {"export", "declare", "local"}
        if exported:
            words = words[1:]
        local = {}
        while words and (match := ASSIGNMENT.fullmatch(words[0])):
            local[match[1]] = match[2]
            words = words[1:]
        if exported or not words:
            variables.update(local)
            continue
        head = os.path.basename(words[0])
        scope = {**variables, **local}
        if head == "cd" and len(words) > 1:
            cwd = os.path.normpath(os.path.join(cwd, words[1]))
        elif head == "eval":
            if reason := inspect(" ".join(words[1:]), cwd, scope):
                return reason
        elif head in TEXT_ONLY or words[:2] == ["command", "-v"]:
            continue
        elif reason := inspect_words(words, cwd, scope, everything):
            return reason
    return None


def inspect_words(words, cwd, variables, everything):
    if os.path.basename(words[0]) == "find" and (reason := check_find(words[1:], cwd)):
        return reason
    for i, word in enumerate(words):
        name, args = os.path.basename(word), words[i + 1:]
        if name in SHELLS:
            for previous, arg in zip([word] + args, args):
                if " " in arg or re.fullmatch(r"-\w*c", previous):
                    if reason := inspect(arg, cwd, variables):
                        return reason
            return None
        if re.fullmatch(r"adb(\.exe)?|\$\{?ADB\}?", name):
            return check_adb(args, variables)
        if name == "git":
            return check_git(args, cwd)
        if name in DELETERS:
            if "xargs" in [os.path.basename(w) for w in words[:i]]:
                # Os alvos vêm de outro comando: vale qualquer menção a testes no pipeline.
                mentions = [w for segment in everything for w in segment]
                if any(re.search("test", w, re.I) or is_test(w, cwd) for w in mentions):
                    return deletion("alvos vindos de xargs")
            return check_delete(args, cwd)
        if name == "mv":
            return check_move(args, cwd)
    return None


# --- adb ------------------------------------------------------------------------------------

def connected_devices():
    """Usa o adb do SDK, nunca o caminho citado no comando, que ainda não foi aprovado."""
    homes = [os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT"), os.path.expanduser("~/Android/Sdk")]
    candidates = [os.path.join(h, "platform-tools", "adb") for h in homes if h] + [shutil.which("adb")]
    adb = next((c for c in candidates if c and os.access(c, os.X_OK)), None)
    if not adb:
        return []
    try:
        output = subprocess.run([adb, "devices"], capture_output=True, text=True, timeout=10).stdout
    except (OSError, subprocess.TimeoutExpired):
        return []
    return [line.split("\t")[0] for line in output.splitlines() if "\t" in line]


def check_adb(args, variables):
    serial = variables.get("ANDROID_SERIAL") or os.environ.get("ANDROID_SERIAL")
    forbidden = None
    i = 0
    while i < len(args) and args[i].startswith("-"):
        option = args[i]
        if option.startswith("-s"):
            serial = option[2:] or (args[i + 1] if i + 1 < len(args) else "")
            i += not option[2:]
        elif option == "-e":
            serial = None  # -e também aceita aparelho por Wi-Fi: confere a lista
        elif option == "-d" or option[:2] in {"-t", "-H", "-P", "-L"}:
            forbidden = option
            i += option in {"-t", "-H", "-P", "-L"}
        i += 1
    command = args[i] if i < len(args) else None
    if command is None or command in ADB_WITHOUT_DEVICE:
        return None
    hint = "Use só emulador: adb -s emulator-5554 ..."
    if forbidden:
        return f"adb {forbidden} não garante que o alvo é um emulador. {hint}"
    if command in {"connect", "pair"}:
        return f"adb {command} liga um aparelho pela rede. {hint}"
    if serial:
        return None if EMULATOR.fullmatch(serial) else f"adb em '{serial}', que não é emulador. {hint}"
    devices = connected_devices()
    others = [d for d in devices if not EMULATOR.fullmatch(d)]
    if others:
        return f"há aparelho conectado que não é emulador ({', '.join(others)}). {hint}"
    return None if devices else f"nenhum emulador conectado para confirmar o alvo do adb. {hint}"


# --- git ------------------------------------------------------------------------------------

def check_git(args, cwd):
    i = 0
    while i < len(args) and args[i].startswith("-"):
        if args[i] == "-C" and i + 1 < len(args):
            cwd = os.path.normpath(os.path.join(cwd, args[i + 1]))
        i += 2 if args[i] in {"-C", "-c", "--git-dir", "--work-tree", "--namespace"} else 1
    command, rest = (args[i], args[i + 1:]) if i < len(args) else (None, [])
    if command == "push":
        forced = [a for a in rest if a.startswith(("--forc", "+")) or a == "--mirror" or re.match(r"-[a-zA-Z]*f", a)]
        if forced:
            return f"git push forçado ({forced[0]}) reescreve o histórico remoto. Peça ao usuário para executar."
    if command == "rm":
        return check_delete(rest, cwd)
    if command == "mv":
        return check_move(rest, cwd)
    if command == "clean" and not any(a == "--dry-run" or re.match(r"-[a-zA-Z]*n", a) for a in rest):
        listed = subprocess.run(["git", "ls-files", "--others"], cwd=cwd, capture_output=True, text=True).stdout
        if any(is_test(path, cwd) for path in listed.splitlines()):
            return deletion("git clean, com testes ainda não versionados")
    return None


# --- Exclusão de testes ---------------------------------------------------------------------

def deletion(target):
    return f"isso apaga arquivos de teste ({target}). Corrija o teste ou peça ao usuário para executar."


def relative(path, cwd):
    """Caminho relativo ao projeto, ou None se estiver fora dele."""
    path = os.path.relpath(os.path.join(cwd, path), ROOT)
    return None if path == ".." or path.startswith("../") else path


def is_test(path, cwd):
    path = relative(path, cwd)
    return path is not None and not SKIPPED_DIRS & set(path.split("/")) and bool(TEST_PATH.search(path))


def tests_under(path, cwd):
    """Arquivos de teste dentro do diretório."""
    rel = relative(path, cwd)
    if rel is None:
        if not (ROOT + "/").startswith(os.path.normpath(os.path.join(cwd, path)).rstrip("/") + "/"):
            return
        rel = "."
    if SKIPPED_DIRS & set(rel.split("/")):
        return
    for folder, subfolders, files in os.walk(os.path.join(ROOT, rel)):
        subfolders[:] = [s for s in subfolders if s not in SKIPPED_DIRS]
        for file in files:
            if is_test(os.path.join(folder, file), ROOT):
                yield os.path.join(folder, file)


def braces(path):
    match = re.search(r"\{([^{}]*,[^{}]*)\}", path)
    if not match:
        return [path]
    return [p for option in match[1].split(",") for p in braces(path[:match.start()] + option + path[match.end():])]


def targets(args, cwd):
    for arg in (a for a in args if not a.startswith("-")):
        for path in braces(arg):
            yield from [path] + glob.glob(os.path.join(cwd, path))


def check_delete(args, cwd):
    for path in targets(args, cwd):
        if is_test(path, cwd) or next(tests_under(path, cwd), None):
            return deletion(path)
    return None


def check_move(args, cwd):
    paths = [a for a in args if not a.startswith("-")]
    if len(paths) > 1 and not is_test(paths[-1], cwd):
        for path in targets(paths[:-1], cwd):
            if is_test(path, cwd):
                return deletion(f"{path} sai da pasta de testes")
    return None


def check_find(args, cwd):
    if "-delete" not in args and not DELETERS & {os.path.basename(a) for a in args}:
        return None
    first = next((i for i, a in enumerate(args) if a.startswith(("-", "(", "!"))), len(args))
    names = [args[i + 1] for i, a in enumerate(args[:-1]) if a in {"-name", "-iname"}]
    for path in args[:first] or ["."]:
        for test in [path] * is_test(path, cwd) + list(tests_under(path, cwd)):
            if not names or any(fnmatch.fnmatch(os.path.basename(test).lower(), n.lower()) for n in names):
                return deletion(f"find em {path}")
    return None


def main():
    event = json.load(sys.stdin)
    command = event.get("tool_input", {}).get("command") or ""
    try:
        reason = inspect(command, event.get("cwd") or ROOT)
    except Exception as error:  # na dúvida, bloqueia só o que poderia ser um dos casos barrados
        risky = re.search(r"\b(adb|push|clean|mv|find|" + "|".join(DELETERS) + r")\b", command)
        reason = f"não foi possível analisar o comando ({error!r})" if risky else None
    if reason:
        print("Bloqueado pelo harness: " + reason, file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main())
