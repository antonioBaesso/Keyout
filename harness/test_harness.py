#!/usr/bin/env python3
"""Testes do harness. Usa um adb falso e projetos temporários: não toca em aparelho nem em remoto."""
import json
import os
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

HARNESS = Path(__file__).resolve().parent
TEST = "app/src/test/java/FooTest.kt"


class HarnessTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name, "projeto")
        self.sdk = Path(temp.name, "sdk")
        for name in (TEST, "app/src/main/java/Foo.kt", "app/build/x.txt", "README.md"):
            self.write(name, "class X\n")
        self.devices("emulator-5554")

    def write(self, name, text):
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text)

    def devices(self, *serials):
        adb = self.sdk / "platform-tools/adb"
        adb.parent.mkdir(parents=True, exist_ok=True)
        lines = "".join(f"{s}\\tdevice\\n" for s in serials)
        adb.write_text(f"#!/bin/sh\nprintf 'List of devices attached\\n{lines}'\n")
        adb.chmod(0o755)

    def run_script(self, script, event=None):
        env = {k: v for k, v in os.environ.items() if k not in {"ANDROID_SERIAL", "ANDROID_SDK_ROOT"}}
        env.update(CLAUDE_PROJECT_DIR=str(self.root), ANDROID_HOME=str(self.sdk))
        return subprocess.run([sys.executable, str(script)], input=json.dumps(event or {}), env=env,
                              capture_output=True, text=True)

    def check(self, expected, commands):
        for command in commands:
            with self.subTest(command=command):
                event = {"tool_name": "Bash", "cwd": str(self.root), "tool_input": {"command": command}}
                result = self.run_script(HARNESS / "pre_tool.py", event)
                self.assertEqual(expected, result.returncode, result.stderr)
                if os.environ.get("MOSTRAR"):
                    print(f"{'BLOQUEADO' if expected else 'permitido'}  {command!r}\n           {result.stderr.strip()}")

    def test_adb_bloqueado(self):
        self.check(2, [
            "adb -s R58M123 shell ls",
            "/home/x/Android/Sdk/platform-tools/adb -s R58M123 install app.apk",
            '"$ANDROID_HOME/platform-tools/adb" -s R58M123 shell ls',
            "ADB=~/Android/Sdk/platform-tools/adb; $ADB -s R58M123 shell ls",
            "ANDROID_SERIAL=R58M123 adb shell ls",
            "export ANDROID_SERIAL=R58M123 && adb shell ls",
            "adb -s 192.168.0.10:5555 shell ls",
            "adb -d shell ls",
            "adb connect 192.168.0.10",
            "cd app && sudo adb -s R58M123 reboot",
            "bash -c 'adb -s R58M123 reboot'",
            'echo "$(adb -s R58M123 shell ls)"',
            "bash <<EOF\nadb -s R58M123 reboot\nEOF",
        ])

    def test_adb_sem_serial_depende_dos_aparelhos_conectados(self):
        self.check(0, ["adb shell ls", "adb -e shell ls"])
        self.devices("emulator-5554", "R58M123")
        self.check(2, ["adb shell ls", "/opt/sdk/adb shell ls", "adb -e shell ls"])
        self.devices()
        self.check(2, ["adb shell ls"])

    def test_adb_permitido(self):
        self.check(0, [
            "adb devices -l 2>&1",
            "adb -s emulator-5554 shell rm /sdcard/x",
            "ADB=~/sdk/adb; S=emulator-5554; $ADB -s $S shell ls",
            "grep -rn adb rag/docs",
            "git commit -m 'roteiro adb -d'",
            "cat > x.md <<'EOF'\nadb -s R58M123 reboot\nEOF",
        ])

    def test_push_forcado(self):
        self.check(2, [
            "git push --force",
            "git push -f origin main",
            "git push -uf origin main",
            "git push --force-with-lease",
            "git push origin +main",
            "git -C . push origin main --force",
            "git add . && git push --force",
        ])
        self.check(0, ["git push", "git push -u origin main", "git push --follow-tags", "git log --grep=--force"])

    def test_apagar_testes(self):
        self.check(2, [
            f"rm {TEST}",
            f"rm -f {self.root}/{TEST}",
            "rm -rf app/src/test",
            "rm -rf app/src",
            "rm -rf app/src/*",
            "rm -rf app/src/{test,androidTest}",
            "cd app/src/test/java && rm FooTest.kt",
            f"git rm {TEST}",
            f"git rm --cached {TEST}",
            f"mv {TEST} /tmp/",
            "find app -name '*Test.kt' -delete",
            "find app/src/test -type f -exec rm {} +",
            "find app -name '*Test.kt' | xargs rm",
        ])
        self.check(0, [
            "rm -rf app/build",
            "rm README.md",
            "rm app/src/main/java/Foo.kt",
            "find . -name '*.tmp' -delete",
            f"mv {TEST} app/src/test/java/BarTest.kt",
            "rm -rf /tmp/outro/src/test",
        ])

    def test_git_clean_com_teste_nao_versionado(self):
        subprocess.run(["git", "init", "-q"], cwd=self.root, check=True)
        self.check(2, ["git clean -fd"])
        self.check(0, ["git clean -nd"])

    def test_check_arch(self):
        script = HARNESS / "check_arch.py"
        self.assertEqual(0, self.run_script(script).returncode)
        cases = [
            (TEST, "    @Ignore\n"),
            (TEST, '    @Ignore("depois") @Test fun x() {}\n'),
            (TEST, "    @org.junit.Ignore\n"),
            ("app/src/androidTest/java/BarTest.kt", "import org.junit.Ignore\n"),
            ("app/src/main/java/Foo.kt", "addUserRestriction(admin, UserManager.DISALLOW_FACTORY_RESET)\n"),
            ("app/src/main/java/Foo.kt", 'addUserRestriction(admin, "no_factory_reset")\n'),
            ("app/src/main/java/feature/x/domain/Foo.kt", "import android.content.Context\n"),
        ]
        for name, text in cases:
            with self.subTest(text=text):
                self.write(name, text)
                result = self.run_script(script)
                self.assertEqual(2, result.returncode)
                self.assertIn(name, result.stderr)
                if os.environ.get("MOSTRAR"):
                    print("BLOQUEADO  " + result.stderr.strip())
                self.write(name, "class X\n")
        self.write("app/src/main/java/Foo.kt", "// DISALLOW_FACTORY_RESET fica desligado\n")
        self.assertEqual(0, self.run_script(script).returncode)

    def test_stop_gate(self):
        gate = self.root / "harness/stop_gate.py"
        # verify.sh falso: registra cada execução e falha se existir o arquivo "quebrado".
        self.write("harness/verify.sh", 'cd "$(dirname "$0")/.."\necho x >> .git/execucoes\ntest ! -e .git/quebrado\n')
        shutil.copy(HARNESS / "stop_gate.py", gate)

        def git(*args):
            subprocess.run(["git", "-c", "user.name=t", "-c", "user.email=t@t", *args],
                           cwd=self.root, check=True, capture_output=True)

        def step(label, code, total, event=None):
            result = self.run_script(gate, event)
            runs = self.root / ".git/execucoes"
            count = len(runs.read_text().split()) if runs.exists() else 0
            self.assertEqual((code, total), (result.returncode, count), label)
            if os.environ.get("MOSTRAR"):
                print(f"{label}: saída {code}, verificações até aqui {count}")

        git("init", "-q")
        git("add", ".")
        git("commit", "-qm", "x")
        step("primeira vez verifica", 0, 1)
        step("nada mudou: pula", 0, 1)
        self.write("README.md", "novo\n")
        step("só documentação mudou: pula", 0, 1)
        self.write("app/src/main/java/Foo.kt", "class Y\n")
        git("commit", "-qam", "y")
        step("código mudou, mesmo já commitado: verifica", 0, 2)
        self.write("app/src/main/java/Novo.kt", "class Z\n")
        (self.root / ".git/quebrado").touch()
        step("código quebrado: impede de encerrar", 2, 3)
        step("segunda tentativa: sem loop", 0, 3, {"stop_hook_active": True})
        step("continua quebrado: verifica de novo", 2, 4)


if __name__ == "__main__":
    unittest.main()
