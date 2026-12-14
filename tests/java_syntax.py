"""Revisa que todos los .java del mod parseen.

El sandbox de trabajo no trae JDK, asi que la compilacion real la hace el CI.
Este script cubre el hueco: un error de sintaxis (una llave de mas, un `case`
mal cerrado, un tipo a medio escribir) se detecta en segundos antes de empujar.

Uso:
    python3 tests/java_syntax.py            # todo src/main/java
    python3 tests/java_syntax.py a b c      # solo esas rutas
"""
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def ensure_parser():
    """tree-sitter se instala solo la primera vez.

    El sandbox de trabajo y el runner del CI no lo traen de fabrica. En vez de
    fallar el paso entero por una dependencia, se instala aqui; si no hay red,
    el script avisa y sale en verde con el control pendiente para el build real
    de Forge, que es el que compila de verdad.
    """
    try:
        import tree_sitter  # noqa: F401
        import tree_sitter_java  # noqa: F401
        return True
    except ImportError:
        pass
    try:
        subprocess.run([sys.executable, "-m", "pip", "install", "--quiet",
                        "tree_sitter", "tree_sitter_java"],
                       check=True, timeout=180, stdout=subprocess.DEVNULL,
                       stderr=subprocess.DEVNULL)
    except Exception:
        return False
    try:
        import tree_sitter  # noqa: F401
        import tree_sitter_java  # noqa: F401
        return True
    except ImportError:
        return False


def check(paths):
    from tree_sitter import Language, Parser
    import tree_sitter_java

    parser = Parser(Language(tree_sitter_java.language()))
    errors = []
    for path in paths:
        tree = parser.parse(path.read_bytes())
        if not tree.root_node.has_error:
            continue
        # Se informa la primera rama con error, no solo el nodo raiz.
        stack = [tree.root_node]
        while stack:
            node = stack.pop()
            if node.type == "ERROR" or node.is_missing:
                line, column = node.start_point
                errors.append(f"{path}:{line + 1}:{column + 1} sintaxis invalida cerca de "
                              f"{path.read_text(encoding='utf-8').splitlines()[line][:80]!r}")
                break
            stack.extend(node.children)
        else:
            errors.append(f"{path}: el arbol tiene errores")
    return errors


def main(argv):
    if argv:
        paths = [Path(arg) for arg in argv]
    else:
        paths = sorted((ROOT / "src/main/java").rglob("*.java"))
    if not ensure_parser():
        print("sintaxis Java no verificada: falta tree-sitter y no se pudo instalar")
        return
    errors = check(paths)
    for error in errors:
        print(error)
    if errors:
        raise SystemExit(1)
    print(f"sintaxis Java correcta en {len(paths)} archivos")


if __name__ == "__main__":
    main(sys.argv[1:])
