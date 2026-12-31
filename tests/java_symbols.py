"""Resolves SIEGE's own symbols without compiling.

``java_syntax.py`` accepts any well-formed file, so a call to a method that no
class declares used to survive until the first real build. This check covers
the project's own code: unqualified calls, calls and constructors of project
classes (name and argument count), and constants of project classes. Symbols
inherited from Minecraft or Java are out of its reach and are not reported,
except in classes whose whole hierarchy is visible here.
"""
from __future__ import annotations

import sys
from pathlib import Path

try:
    import tree_sitter_java
    from tree_sitter import Language, Parser
except ImportError:
    raise SystemExit("java_symbols: falta tree_sitter / tree_sitter_java; no se comprobó nada")

ROOT = Path(__file__).resolve().parents[1]
SOURCES = sorted((ROOT / "src/main/java").rglob("*.java"))
PARSER = Parser(Language(tree_sitter_java.language()))
TYPE_NODES = {"class_declaration", "record_declaration", "enum_declaration", "interface_declaration"}
IMPLICIT = {"values", "valueOf", "ordinal", "name", "compareTo", "equals", "hashCode", "toString", "getClass"}

# Members of the Minecraft/Forge bases used unqualified by this project.
INHERITED = {
    "addRenderableWidget", "addRenderableOnly", "addWidget", "removeWidget", "clearWidgets", "rebuildWidgets",
    "setInitialFocus", "getValue", "setFocused", "getFocused", "children", "renderBackground", "renderDirtBackground",
    "hasControlDown", "hasShiftDown", "hasAltDown", "init", "onClose", "changeFocus", "clearFocus", "magicalSpecialHackyFocus",
    "getX", "getY", "setX", "setY", "getWidth", "getHeight", "setWidth", "setHeight", "isHovered", "isFocused", "isHoveredOrFocused",
    "isMouseOver", "getMessage", "setMessage", "setTooltip", "getTooltip", "getTitle", "isPauseScreen", "removed",
    "resize", "tick", "isDragging", "setDragging", "narrationEnabled", "renderWidget", "defaultButtonNarrationText",
    "getServers", "setTextColor", "setTextColorUneditable", "setBordered",
    "setCursorPosition", "setHighlightPos",
}
INHERITED_FIELDS = {"width", "height", "font", "minecraft", "title", "active", "visible", "value", "message",
                    "DEFAULT_NARRATION", "serverSelectionList"}
JAVA_LANG = {
    "String", "Math", "Integer", "Long", "Float", "Double", "Boolean", "Character", "System", "Thread", "Object",
    "StringBuilder", "Class", "Runtime", "Exception", "RuntimeException", "IllegalArgumentException", "Byte", "Short",
    "IllegalStateException", "SecurityException", "LinkageError", "Error", "Throwable", "ProcessBuilder", "Process",
    "UnsupportedOperationException", "NumberFormatException", "Runnable", "Iterable", "CharSequence", "AssertionError",
    "InterruptedException", "NullPointerException", "Record", "Enum", "ReflectiveOperationException", "Number",
    "IndexOutOfBoundsException", "Override", "Deprecated", "SuppressWarnings", "FunctionalInterface", "Void",
    "ArithmeticException", "ClassCastException", "OutOfMemoryError", "Comparable", "AutoCloseable",
    "NoSuchFieldException", "NoSuchMethodException", "ClassNotFoundException", "IllegalAccessException", "SafeVarargs",
    "java", "javax", "net", "org", "com", "uy", "ProcessHandle", "StackTraceElement", "ThreadLocal", "ClassLoader", "Module",
}
DECLARING = {"variable_declarator", "formal_parameter", "catch_formal_parameter", "resource", "enhanced_for_statement",
             "spread_parameter"}


class Type:
    def __init__(self, node, name, outer):
        self.node, self.name, self.outer = node, name, outer
        self.methods: dict[str, set] = {}
        self.fields: set[str] = set()
        self.constructors: set = set()
        self.nested: dict[str, Type] = {}
        self.bases: list[str] = []
        self.kind = node.type


def text(node) -> str:
    return node.text.decode("utf-8")


def arity(parameters):
    real = [c for c in parameters.named_children if c.type in ("formal_parameter", "spread_parameter")]
    if any(c.type == "spread_parameter" for c in real):
        return ("at least", len(real) - 1)
    return len(real)


def accepts(options, count) -> bool:
    return any(o == count if isinstance(o, int) else count >= o[1] for o in options)


def base_names(node):
    names = []
    for child in node.children:
        if child.type in ("superclass", "super_interfaces", "extends_interfaces"):
            stack = [child]
            while stack:
                current = stack.pop()
                if current.type in ("type_identifier", "scoped_type_identifier"):
                    names.append(text(current).split(".")[-1])
                elif current.type != "type_arguments":
                    stack.extend(current.named_children)
    return names


def collect(node, outer, registry):
    kind = Type(node, text(node.child_by_field_name("name")), outer)
    kind.bases = base_names(node)
    body = node.child_by_field_name("body")
    members = list(body.named_children) if body else []
    for member in list(members):
        if member.type == "enum_body_declarations":
            members.extend(member.named_children)
        if member.type == "enum_constant":
            kind.fields.add(text(member.child_by_field_name("name")))
    if node.type == "record_declaration":
        parameters = node.child_by_field_name("parameters")
        kind.constructors.add(arity(parameters))
        for p in parameters.named_children:
            if p.type == "formal_parameter":
                name = text(p.child_by_field_name("name"))
                kind.fields.add(name)
                kind.methods.setdefault(name, set()).add(0)
    for member in members:
        if member.type == "method_declaration":
            kind.methods.setdefault(text(member.child_by_field_name("name")), set()).add(
                arity(member.child_by_field_name("parameters")))
        elif member.type == "constructor_declaration":
            kind.constructors.add(arity(member.child_by_field_name("parameters")))
        elif member.type in ("field_declaration", "constant_declaration"):
            for child in member.named_children:
                if child.type == "variable_declarator":
                    kind.fields.add(text(child.child_by_field_name("name")))
        elif member.type in TYPE_NODES:
            nested = collect(member, kind, registry)
            kind.nested[nested.name] = nested
    if outer is None:
        registry[kind.name] = kind
    return kind


def closed(kind, registry, seen=()) -> bool:
    """True when every base is declared here, so nothing can be inherited unseen."""
    if kind in seen:
        return True
    for base in kind.bases:
        target = resolve_type(base, kind, registry)
        if target is None or not closed(target, registry, (*seen, kind)):
            return False
    return True


def declared_names(node) -> set[str]:
    """Every local introduced anywhere under ``node``: precise enough to catch a missing name."""
    names, stack = set(), [node]
    while stack:
        current = stack.pop()
        if current.type in DECLARING:
            name = current.child_by_field_name("name")
            if name is not None:
                names.add(text(name))
        elif current.type == "lambda_expression":
            parameters = current.child_by_field_name("parameters")
            if parameters.type == "identifier":
                names.add(text(parameters))
            elif parameters.type == "inferred_parameters":
                names.update(text(c) for c in parameters.named_children)
        elif current.type in ("instanceof_expression", "type_pattern", "record_pattern_component"):
            names.update(text(c) for c in current.named_children[1:] if c.type == "identifier")
        elif current.type in TYPE_NODES:
            names.add(text(current.child_by_field_name("name")))
        stack.extend(current.named_children)
    return names


def value_position(node) -> bool:
    """True when an identifier is read as a variable rather than naming something else."""
    parent = node.parent
    if parent.type in ("method_invocation", "field_access"):
        return parent.child_by_field_name("object") == node or (
            parent.type == "method_invocation" and parent.child_by_field_name("name") != node)
    if parent.type in DECLARING or parent.type in ("method_declaration", "constructor_declaration", "compact_constructor_declaration",
                                                   "enum_constant", "labeled_statement", "break_statement", "continue_statement",
                                                   "inferred_parameters", "scoped_identifier", "package_declaration",
                                                   "import_declaration", "marker_annotation", "annotation",
                                                   "element_value_pair", "type_pattern", *TYPE_NODES):
        value = parent.child_by_field_name("value")
        return value == node
    if parent.type == "lambda_expression":
        return parent.child_by_field_name("body") == node
    if parent.type == "instanceof_expression":
        return parent.named_children[0] == node
    if parent.type == "switch_label":
        return False
    if parent.type == "method_reference":
        return parent.named_children[0] == node
    return True


def check_names(root, registry, path, problems):
    imports, wildcard = set(JAVA_LANG), False
    for node in root.named_children:
        if node.type == "import_declaration":
            wildcard = wildcard or any(c.type == "asterisk" for c in node.children)
            imports.add(text(node.named_children[0]).split(".")[-1])

    def visit(node, scope, names, opaque):
        if node.type in TYPE_NODES:
            name = text(node.child_by_field_name("name"))
            kind = registry.get(name) if scope is None else scope.nested.get(name)
            if kind is None:
                return
            scope, names = kind, names | all_fields(kind, registry)
            opaque = opaque or not closed(kind, registry)
        elif node.type in ("method_declaration", "constructor_declaration", "field_declaration", "static_initializer",
                           "compact_constructor_declaration", "enum_constant", "block"):
            if node.type != "block" or node.parent.type == "class_body":
                names = names | declared_names(node)
        if node.type == "class_body" and node.parent.type == "object_creation_expression":
            return
        if node.type == "identifier" and value_position(node):
            name = text(node)
            known = name in names or name in imports or (opaque and name in INHERITED_FIELDS) or name == "length"
            local_type = resolve_type(name, scope, registry) is not None
            if not known and not local_type and not (wildcard and name[:1].isupper()):
                problems.append(f"{path.relative_to(ROOT)}:{node.start_point[0] + 1}: {name} no está declarado")
        if node.type == "type_identifier" and node.parent.type != "scoped_type_identifier":
            name = text(node)
            if name not in imports and name not in names and resolve_type(name, scope, registry) is None and not wildcard \
                    and len(name) > 1 and name not in ("var",) and not inherited_type(scope, name, registry):
                problems.append(f"{path.relative_to(ROOT)}:{node.start_point[0] + 1}: falta importar {name}")
        for child in node.named_children:
            visit(child, scope, names, opaque)

    for node in root.named_children:
        if node.type in TYPE_NODES:
            visit(node, None, set(), False)


def inherited_type(scope, name, registry) -> bool:
    while scope is not None:
        for base in scope.bases:
            target = resolve_type(base, scope, registry)
            if target is None:
                # Button.OnPress and similar come with an external base.
                return name in ("OnPress", "CreateNarration")
            if name in target.nested:
                return True
        scope = scope.outer
    return False


def all_fields(kind, registry, seen=()) -> set[str]:
    names = set(kind.fields)
    for base in kind.bases:
        target = resolve_type(base, kind, registry)
        if target is not None and target not in seen:
            names |= all_fields(target, registry, (*seen, kind))
    return names


def lookup(kind, name, registry, table="methods", seen=()):
    if kind is None or kind in seen:
        return None
    found = getattr(kind, table)
    if name in found:
        return found[name] if table == "methods" else True
    for base in kind.bases:
        target = registry.get(base) or (kind.outer.nested.get(base) if kind.outer else None)
        result = lookup(target, name, registry, table, (*seen, kind)) if target else None
        if result:
            return result
    return None


def resolve_type(name, scope, registry):
    while scope is not None:
        if name == scope.name:
            return scope
        if name in scope.nested:
            return scope.nested[name]
        scope = scope.outer
    return registry.get(name)


def inspect(node, scope, registry, path, problems):
    if node.type in TYPE_NODES:
        name = text(node.child_by_field_name("name"))
        if scope is None:
            scope = registry[name]
        elif name in scope.nested:
            scope = scope.nested[name]
        else:
            return  # Local type: visible only inside its method.
    where = f"{path.relative_to(ROOT)}:{node.start_point[0] + 1}"
    if node.type == "method_invocation":
        target = node.child_by_field_name("object")
        name = text(node.child_by_field_name("name"))
        count = len([c for c in node.child_by_field_name("arguments").named_children if "comment" not in c.type])
        if target is None:
            walk, options, opaque = scope, None, False
            while walk is not None and options is None:
                options = lookup(walk, name, registry)
                opaque = opaque or not closed(walk, registry)
                walk = walk.outer
            if options is None:
                if name not in IMPLICIT and not (opaque and name in INHERITED) and not anonymous(node):
                    problems.append(f"{where}: {name}() no está declarado")
            elif not accepts(options, count) and not (opaque and name in INHERITED):
                problems.append(f"{where}: {name}() recibe {count} argumentos, admite {sorted(map(str, options))}")
        elif target.type in ("identifier", "field_access") and text(target)[:1].isupper():
            kind = None
            for part in text(target).split("."):
                kind = resolve_type(part, scope, registry) if kind is None else kind.nested.get(part)
                if kind is None:
                    break
            if kind is not None and name not in IMPLICIT:
                options = lookup(kind, name, registry)
                if options is None:
                    if closed(kind, registry):
                        problems.append(f"{where}: {text(target)}.{name}() no existe")
                elif not accepts(options, count):
                    problems.append(f"{where}: {text(target)}.{name}() recibe {count} argumentos, admite "
                                    f"{sorted(map(str, options))}")
    elif node.type == "object_creation_expression":
        kind = None
        for part in text(node.child_by_field_name("type")).split("<")[0].split("."):
            kind = resolve_type(part, scope, registry) if kind is None else kind.nested.get(part)
            if kind is None:
                break
        count = len([c for c in node.child_by_field_name("arguments").named_children if "comment" not in c.type])
        if kind is not None and kind.kind in ("class_declaration", "record_declaration") \
                and not accepts(kind.constructors or {0}, count):
            problems.append(f"{where}: new {kind.name} recibe {count} argumentos, admite "
                            f"{sorted(map(str, kind.constructors or {0}))}")
    elif node.type == "field_access":
        target, field = node.child_by_field_name("object"), node.child_by_field_name("field")
        if target.type in ("identifier", "field_access") and text(target)[:1].isupper():
            kind = None
            for part in text(target).split("."):
                kind = resolve_type(part, scope, registry) if kind is None else kind.nested.get(part)
                if kind is None:
                    break
            name = text(field)
            if kind is not None and name not in ("class", "this", "length") and name not in kind.nested \
                    and closed(kind, registry) and not lookup(kind, name, registry, "fields"):
                problems.append(f"{where}: {text(target)}.{name} no existe")
    for child in node.named_children:
        inspect(child, scope, registry, path, problems)


def anonymous(node) -> bool:
    """Inside ``new Base() { ... }`` the base may supply the method."""
    current = node.parent
    while current is not None and current.type not in TYPE_NODES:
        if current.type == "class_body" and current.parent.type == "object_creation_expression":
            return True
        current = current.parent
    return False


def duplicate_fields(node, path, problems, outer=""):
    """Un campo declarado dos veces en el mismo tipo no compila.

    Los nombres se guardaban en un conjunto, asi que el segundo quedaba tragado
    sin ruido: paso con ``opened`` en el diagnostico, una hora y una lista con
    el mismo nombre. La compilacion de Forge lo atajo, no esta comprobacion.
    """
    if node.type not in TYPE_NODES:
        return
    name = text(node.child_by_field_name("name"))
    where = f"{outer}.{name}" if outer else name
    body = node.child_by_field_name("body")
    members = list(body.named_children) if body else []
    seen: dict[str, int] = {}
    for member in members:
        if member.type not in ("field_declaration", "constant_declaration"):
            continue
        for child in member.named_children:
            if child.type != "variable_declarator":
                continue
            line = child.start_point[0] + 1
            field = text(child.child_by_field_name("name"))
            if field in seen:
                problems.append(f"{path.name}:{line} campo repetido {field} en {where} (ya estaba en la linea {seen[field]})")
            else:
                seen[field] = line
    for member in members:
        if member.type in TYPE_NODES:
            duplicate_fields(member, path, problems, where)


def main() -> int:
    registry: dict[str, Type] = {}
    trees = []
    for path in SOURCES:
        tree = PARSER.parse(path.read_bytes())
        trees.append((path, tree))
        for node in tree.root_node.named_children:
            if node.type in TYPE_NODES:
                collect(node, None, registry)
    problems: list[str] = []
    for path, tree in trees:
        for node in tree.root_node.named_children:
            if node.type in TYPE_NODES:
                inspect(node, None, registry, path, problems)
        check_names(tree.root_node, registry, path, problems)
        for node in tree.root_node.named_children:
            duplicate_fields(node, path, problems)
    for problem in dict.fromkeys(problems):
        print(problem)
    if not problems:
        print(f"símbolos propios resueltos en {len(trees)} archivos y {len(registry)} tipos")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
