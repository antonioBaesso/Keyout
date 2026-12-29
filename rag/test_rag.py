#!/usr/bin/env python3
"""Testes da divisão de documentos e do gabarito do RAG."""
import json
import unittest

import rag


def split(text):
    return list(rag.chunks(text))


class ChunksTest(unittest.TestCase):
    def test_comentario_de_shell_nao_e_titulo(self):
        text = (rag.ROOT / "rag/docs/device-owner.md").read_text()
        script = [c for c in split(text) if "adb shell dpm list-owners" in c[1]]
        self.assertEqual(1, len(script), "o roteiro adb foi dividido")
        self.assertEqual("Roteiro adb dos critérios da etapa 1", script[0][0])
        self.assertIn("# 5. Desinstalação liberada", script[0][1])

    def test_cercas(self):
        cases = {
            "crases": "```bash\n# x\n```",
            "til": "~~~\n# x\n~~~",
            "til com crases dentro": "~~~\n```\n# x\n~~~",
            "cerca maior": "````\n```\n# x\n```\n# y\n````",
            "marca com texto não fecha": "```\n``` bash\n# x\n```",
            "recuada": "  ```\n# x\n  ```",
            "sem fechamento": "```\n# x",
        }
        for name, code in cases.items():
            with self.subTest(name):
                self.assertEqual([("A", f"# A\n\n{code}")], split(f"# A\n{code}\n"))

    def test_titulo_depois_da_cerca(self):
        self.assertEqual([("A", "# A\n\n```\n# x\n```"), ("B", "# B\n\nfim")],
                         split("# A\n```\n# x\n```\n# B\nfim\n"))

    def test_crases_na_linha_nao_abrem_bloco(self):
        self.assertEqual(["A", "B"], [title for title, _ in split("# A\n```x``` texto\n# B\nfim")])

    def test_bloco_grande_fica_inteiro(self):
        code = "```\n" + "linha\n\n" * rag.MAX_CHARS + "```"
        parts = split(f"# A\n\nantes\n\n{code}\n\ndepois")
        self.assertEqual(["# A\n\nantes", f"# A\n\n{code}", "# A\n\ndepois"], [body for _, body in parts])

    def test_secao_grande_repete_os_titulos(self):
        paragraph = "p" * (rag.MAX_CHARS // 2)
        parts = split("# A\n## B\n" + f"{paragraph}\n\n" * 3)
        self.assertEqual([("B", f"# A\n\n## B\n\n{paragraph}")] * 3, parts)

    def test_leva_os_titulos_de_cima(self):
        text = "# A\nintro\n## B\n### C\ntexto\n## D\noutro"
        self.assertEqual([("A", "# A\n\nintro"), ("C", "# A\n\n## B\n\n### C\n\ntexto"), ("D", "# A\n\n## D\n\noutro")],
                         split(text))

    def test_texto_sem_titulo(self):
        self.assertEqual([("", "openapi: 3.1.0")], split("openapi: 3.1.0\n"))


class EvaluationTest(unittest.TestCase):
    def test_gabarito(self):
        cases = json.loads(rag.EVALUATION.read_text())
        self.assertEqual(25, len(cases))
        self.assertGreaterEqual(sum(case["parafrase"] for case in cases), 10)
        for case in cases:
            with self.subTest(case["pergunta"]):
                titles = [title for title, _ in split((rag.ROOT / case["arquivo"]).read_text())]
                self.assertIn(case["titulo"], titles)


if __name__ == "__main__":
    unittest.main()
