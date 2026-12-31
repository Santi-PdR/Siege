#!/usr/bin/env python3
"""Ocho pruebas historicas terminan antes de tiempo: aqui se ejecuta lo que saltan.

test_release_014, 040, 050, 562, 564, 566, 567 y 570 hacen ``raise SystemExit(0)``
en cuanto ven la version 5.77.13, y lo escrito debajo dejaba de comprobarse sin que
nadie lo notara. Esta prueba quita esa salida, ejecuta cada sentencia por separado
(y cada vuelta de los bucles) y compara lo que ya no se cumple con un inventario
razonado, ``historical_contracts_577.json``:

* algo que deja de cumplirse y no figura en el inventario es una regresion;
* algo inventariado que vuelve a cumplirse obliga a retirar su renglon.

No relaja ninguna comprobacion: las que siguen valiendo vuelven a exigirse.
"""
import ast
import contextlib
import io
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CLIENT = ROOT / "src/main/java/uy/santipdr/siege/client"
LEDGER = json.loads((ROOT / "tests/historical_contracts_577.json").read_text(encoding="utf-8"))
SUITES = ("014", "040", "050", "562", "564", "566", "567", "570")


def exits(node):
    return any(isinstance(n, ast.Raise) and "SystemExit(0)" in ast.unparse(n) for n in ast.walk(node))


def attempt(node, scope, name):
    module = ast.fix_missing_locations(ast.Module([node], []))
    try:
        with contextlib.redirect_stdout(io.StringIO()):
            exec(compile(module, name, "exec"), scope)
        return None
    except (Exception, SystemExit) as error:
        return error


def checks(node):
    return sum(isinstance(n, ast.Assert) for n in ast.walk(node))


def run(suite):
    """Devuelve (comprobaciones hechas, {clave: motivo}) de lo que quedaba oculto."""
    path = ROOT / f"tests/test_release_{suite}.py"
    tree = ast.parse(path.read_text(encoding="utf-8"))
    guards = [n.lineno for n in tree.body if isinstance(n, ast.If) and exits(n)]
    assert guards, f"{path.name}: ya no termina antes de tiempo; retirar {suite} de esta prueba"
    scope = {"__file__": str(path), "__name__": "__main__"}
    done, failed, retired = 0, {}, set()
    for node in tree.body:
        if isinstance(node, ast.If) and exits(node):
            continue
        hidden = node.lineno > min(guards)
        steps = [(f"{suite}:{node.lineno}", node)]
        if hidden and isinstance(node, ast.For) and checks(node):
            values = eval(compile(ast.Expression(node.iter), path.name, "eval"), scope)
            steps = []
            for index, value in enumerate(values):
                scope["_vuelta"] = value
                body = [ast.Assign([node.target], ast.Name("_vuelta", ast.Load()))] + node.body
                steps.append((f"{suite}:{node.lineno}[{index}]", ast.If(ast.Constant(True), body, []), value))
        for step in steps:
            key, part = step[:2]
            if len(step) == 3:
                scope["_vuelta"] = step[2]
            for n in ast.walk(part):
                if not hasattr(n, "lineno"):
                    n.lineno = n.end_lineno = node.lineno
                    n.col_offset = n.end_col_offset = 0
            error = attempt(part, scope, path.name)
            if not hidden:
                assert error is None, f"{key}: {error!r}"
                continue
            done += checks(part)
            if error is None:
                continue
            if isinstance(error, FileNotFoundError) and Path(error.filename).stem in LEDGER["retirados"]:
                if isinstance(part, ast.Assign):
                    retired.update(t.id for t in part.targets if isinstance(t, ast.Name))
                continue
            if isinstance(error, NameError) and error.name in retired:
                continue
            failed[key] = f"{type(error).__name__}: {error} | {ast.unparse(node)[:150]}"
    return done, failed


def main():
    for name in LEDGER["retirados"]:
        assert not (CLIENT / f"{name}.java").exists(), f"{name}: sistema retirado que volvio al proyecto"
    known = {key: group["motivo"] for group in LEDGER["superadas"] for key in group["claves"]}
    assert sum(len(g["claves"]) for g in LEDGER["superadas"]) == len(known), "clave repetida en el inventario"
    done, failed = 0, {}
    for suite in SUITES:
        count, lost = run(suite)
        done += count
        failed.update(lost)
    if "--lista" in sys.argv:
        for key, why in failed.items():
            print(key, "" if key in known else "NUEVA", why)
        return
    fresh = [f"{k}: {v}" for k, v in failed.items() if k not in known]
    assert not fresh, "comprobaciones antiguas que dejaron de cumplirse:\n" + "\n".join(fresh)
    fixed = [k for k in known if k not in failed]
    assert not fixed, "vuelven a cumplirse; retirarlas del inventario: " + ", ".join(fixed)
    print(f"{done} comprobaciones que se saltaban, ejecutadas; {len(known)} superadas y explicadas")


main()
