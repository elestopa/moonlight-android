#!/usr/bin/env python3
"""Checks for notas_version.py (run by CI before building)."""
import os
import subprocess
import sys
import tempfile
import unittest

SCRIPT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "notas_version.py")

PREV = """# Lista de cambios

## Próxima versión (en pruebas)

### Bitrate
- Uno viejo.
"""

NOW = """# Lista de cambios

## Próxima versión

### Bitrate
- Uno viejo.
- Uno nuevo, que sigue
  en otra línea.

### Canal
- Pruebas.

## diana-56
- No debe salir.
"""


def run(now="", prev="", commits="", notas=""):
    with tempfile.TemporaryDirectory() as d:
        paths = []
        for name, text in (("now", now), ("prev", prev), ("commits", commits)):
            p = os.path.join(d, name)
            with open(p, "w", encoding="utf-8") as f:
                f.write(text)
            paths.append(p)
        env = dict(os.environ, NOTAS=notas)
        out = subprocess.run([sys.executable, "-I", SCRIPT] + paths, env=env,
                             capture_output=True, text=True, encoding="utf-8", check=True)
        return out.stdout.strip()


class NotasVersion(unittest.TestCase):
    def test_only_new_changelog_items(self):
        self.assertEqual(run(NOW, PREV, "Algo (#3)"),
                         "### Bitrate\n- Uno nuevo, que sigue en otra línea.\n\n### Canal\n- Pruebas.")

    def test_commits_when_changelog_has_nothing_new(self):
        self.assertEqual(run(NOW, NOW, "Primero (#17)\nMerge branch x\nSegundo"),
                         "- Primero\n- Segundo")

    def test_typed_notes_win(self):
        self.assertEqual(run(NOW, PREV, "x", notas="Uno; dos"), "- Uno\n- dos")

    def test_fallback(self):
        self.assertEqual(run(), "- Mejoras y correcciones.")


if __name__ == "__main__":
    unittest.main()
