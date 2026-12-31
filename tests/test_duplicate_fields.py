"""El chequeo de simbolos avisa de un campo declarado dos veces en el mismo tipo.

Traza: en la 5.77.18 una hora y una lista se llamaron ``opened`` en la misma
pantalla. Los nombres vivian en un conjunto, asi que el segundo se perdia sin
ruido y solo lo atajo la compilacion de Forge. Esta prueba fija que ahora se ve.
"""
import importlib.util
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).with_name("java_symbols.py")
spec = importlib.util.spec_from_file_location("java_symbols", HERE)
checker = importlib.util.module_from_spec(spec)
spec.loader.exec_module(checker)

tree = checker.PARSER.parse(b"class A { private int x; private int x; }")
problems = []
for node in tree.root_node.named_children:
    checker.duplicate_fields(node, Path("A.java"), problems)
assert problems, "un campo repetido no se detecta"
assert "repetido x" in problems[0], problems[0]

clean = checker.PARSER.parse(b"class B { private int x; private int y; }")
silent = []
for node in clean.root_node.named_children:
    checker.duplicate_fields(node, Path("B.java"), silent)
assert not silent, silent

result = subprocess.run([sys.executable, str(HERE)], capture_output=True, text=True)
assert result.returncode == 0, result.stdout + result.stderr
print("campos repetidos detectados y fuentes actuales sin duplicados")
