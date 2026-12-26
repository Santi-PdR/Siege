"""Traduce el codigo de cliente de SIEGE a JavaScript para poder dibujar sus pantallas.

No compila Java ni usa un JDK: lee las fuentes con tree-sitter y emite clases JS
que runtime.js ejecuta contra dobles de Minecraft. Sirve para revisar disposicion,
textos y logica de interfaz; NO demuestra que el mod compile ni que funcione en Forge.
"""
import glob, json, re, sys
import tree_sitter, tree_sitter_java

P = tree_sitter.Parser(tree_sitter.Language(tree_sitter_java.language()))
T = lambda n: n.text.decode('utf8')
F = lambda n, f: n.child_by_field_name(f)
KIDS = lambda n: [c for c in n.named_children if 'comment' not in c.type]
KIND = {'class_declaration': 'class', 'interface_declaration': 'interface', 'enum_declaration': 'enum',
        'record_declaration': 'record', 'annotation_type_declaration': 'annotation'}
BOX = {'Integer': 'int', 'Long': 'long', 'Float': 'float', 'Double': 'double', 'Character': 'char',
       'Boolean': 'boolean', 'Byte': 'byte', 'Short': 'short'}
INTS = {'int', 'short', 'byte', 'char'}
NUM = INTS | {'long', 'float', 'double'}
RES = {'in', 'function', 'let', 'var', 'arguments', 'eval', 'delete', 'typeof', 'with', 'yield', 'await', 'export',
       'debugger', 'undefined', 'of', 'async'}
CLS = {}
TOP = {}
STR_RET = dict(length='int', indexOf='int', lastIndexOf='int', charAt='char', compareTo='int', compareToIgnoreCase='int',
               codePointAt='int', hashCode='int', isEmpty='boolean', isBlank='boolean', equals='boolean', contains='boolean',
               startsWith='boolean', endsWith='boolean', equalsIgnoreCase='boolean', matches='boolean', substring='String',
               trim='String', strip='String', toLowerCase='String', toUpperCase='String', replace='String', replaceAll='String',
               replaceFirst='String', concat='String', repeat='String', formatted='String', toString='String',
               stripTrailing='String', stripLeading='String', split='String[]', toCharArray='char[]', getBytes='byte[]', lines='Stream')
ANY_RET = dict(size='int', getX='int', getY='int', getWidth='int', getHeight='int', isEmpty='boolean', getString='String',
               toString='String', name='String', ordinal='int', getName='String', getSimpleName='String', hashCode='int',
               getMessage=None, lineHeight='int', width='int', nanoTime='long', currentTimeMillis='long', length=None,
               intValue='int', longValue='long', toMillis='long', nextInt='int', getScrollAmount='double', getProperty='String')
LIB_FIELD = dict(width='int', height='int', lineHeight='int', MAX_VALUE='int', MIN_VALUE='int')


class Cls:
    def __init__(s, simple, node, outer, kind, local=False):
        s.simple, s.node, s.outer, s.kind, s.local = simple, node, outer, kind, local
        s.id = (outer.id + '$' + simple) if outer else simple
        s.nested, s.fields, s.methods, s.sup, s.ifs = {}, {}, {}, None, []
        s.comps, s.consts, s.static, s.depth = [], [], True, (outer.depth + 1 if outer else 0)


def mods(n):
    m = next((c for c in n.children if c.type == 'modifiers'), None)
    return set(T(m).split()) if m else set()


def clean(t):
    return re.sub(r'\s+', '', re.sub(r'@\w+', '', t)) if t else t


def raw(t):
    if not t: return t
    t = re.sub(r'<.*>', '', t)
    return t


def params(n):
    out = []
    if n is None: return out
    for p in KIDS(n):
        if p.type == 'spread_parameter':
            vd = next(c for c in p.named_children if c.type == 'variable_declarator')
            ty = next(c for c in p.named_children if c.type not in ('modifiers', 'variable_declarator'))
            out.append((T(F(vd, 'name')), clean(T(ty)) + '[]', True))
        elif p.type == 'formal_parameter':
            d = F(p, 'dimensions')
            out.append((T(F(p, 'name')), clean(T(F(p, 'type'))) + (T(d) if d else ''), False))
    return out


def members(body):
    for c in KIDS(body):
        if c.type == 'enum_body_declarations': yield from KIDS(c)
        else: yield c


def collect(c):
    n = c.node
    sup = F(n, 'superclass')
    if sup: c.sup = clean(T(KIDS(sup)[0]))
    for f in ('interfaces',):
        i = F(n, f)
        if i: c.ifs = [clean(T(x)) for x in KIDS(KIDS(i)[0])]
    e = next((x for x in n.children if x.type == 'extends_interfaces'), None)
    if e: c.ifs = [clean(T(x)) for x in KIDS(KIDS(e)[0])]
    if c.kind == 'record':
        c.comps = params(F(n, 'parameters'))
        for nm, ty, _ in c.comps:
            c.fields[nm] = (ty, False); c.methods.setdefault(nm, []).append(([], ty, False, False))
    body = F(n, 'body') if n.type != 'class_body' else n
    for m in members(body):
        ms = mods(m)
        if m.type in KIND:
            k = Cls(T(F(m, 'name')), m, c, KIND[m.type])
            k.static = k.kind != 'class' or 'static' in ms or c.kind == 'interface'
            c.nested[k.simple] = k; CLS[k.id] = k; collect(k)
        elif m.type in ('field_declaration', 'constant_declaration'):
            ty = clean(T(F(m, 'type')))
            for d in m.children_by_field_name('declarator'):
                dim = F(d, 'dimensions')
                c.fields[T(F(d, 'name'))] = (ty + (T(dim) if dim else ''), 'static' in ms or c.kind == 'interface')
        elif m.type == 'method_declaration':
            ps = params(F(m, 'parameters'))
            c.methods.setdefault(T(F(m, 'name')), []).append(
                ([p[1] for p in ps], clean(T(F(m, 'type'))), any(p[2] for p in ps), 'static' in ms))
        elif m.type == 'enum_constant':
            c.consts.append(T(F(m, 'name'))); c.fields[T(F(m, 'name'))] = (c.simple, True)


def resolve(name, ctx):
    """Clase del proyecto para un nombre simple o calificado."""
    if not name: return None
    name = raw(name).replace('[]', '')
    parts = name.split('.')
    while len(parts) > 1 and parts[0][:1].islower(): parts = parts[1:]
    c = ctx; hit = None
    while c is not None and hit is None:
        k = c
        while k is not None and hit is None:
            hit = k.nested.get(parts[0]) or (k if k.simple == parts[0] and not k.local else None)
            k = resolve(k.sup, k.outer) if k.sup and raw(k.sup) != k.simple else None
        c = c.outer
    hit = hit or TOP.get(parts[0])
    for p in parts[1:]:
        if hit is None: return None
        hit = hit.nested.get(p)
    return hit


def supers(c):
    seen = []
    while c is not None and c not in seen:
        seen.append(c); c = resolve(c.sup, c.outer or c) if c.sup else None
    return seen


def allsup(c):
    out = []
    todo = [c]
    while todo:
        x = todo.pop(0)
        if x is None or x in out: continue
        out.append(x)
        for s in [x.sup] + x.ifs:
            if s: todo.append(resolve(s, x.outer or x))
    return out


def find_method(c, name, argc=None):
    for k in allsup(c):
        if name in k.methods:
            ms = k.methods[name]
            m = next((m for m in ms if argc is None or len(m[0]) == argc or m[2]), ms[0])
            return k, m
    return None, None


def find_field(c, name):
    for k in allsup(c):
        if name in k.fields: return k, k.fields[name]
    return None, None


def elem(t, i=0):
    m = re.match(r'[\w.]+<(.*)>$', t or '')
    if not m: return None
    d = 0; parts = ['']
    for ch in m[1]:
        d += (ch == '<') - (ch == '>')
        if ch == ',' and d == 0: parts.append('')
        else: parts[-1] += ch
    return re.sub(r'^\?(extends|super)?', '', parts[min(i, len(parts) - 1)]) or None


def prim(t): return BOX.get(t, t)


class Emit:
    def __init__(s, cls):
        s.c = cls; s.scopes = [{}]; s.pat = []; s.ret = None; s.static = False; s.n = 0

    # ---- ambito
    def push(s): s.scopes.append({})
    def pop(s): s.scopes.pop()
    def decl(s, n, t): s.scopes[-1][n] = t; return s.v(n)
    def local(s, n):
        for x in reversed(s.scopes):
            if n in x: return x[n] or '?'
        return None
    @staticmethod
    def v(n): return n + '$' if n in RES else n
    def tmp(s): s.n += 1; return f'$v{s.n}'
    def this(s, c=None): return f'$t{(c or s.c).depth}'

    # ---- conversiones
    def coerce(s, code, frm, to):
        to = prim(to); frm = prim(frm)
        if to in ('int', 'short', 'byte', 'long') and frm in ('float', 'double'): return f'$i({code})'
        if to == 'int' and frm == 'long': return f'$l2i({code})'
        return code

    def s_(s, code, t):
        t = prim(t)
        if t == 'String' and code[:1] in '"`': return code
        if t == 'char': return f'$chr({code})'
        if t in ('float', 'double'): return f'$fs({code})'
        return f'$str({code})'

    def lib(s, code, t): return f'$chr({code})' if prim(t) == 'char' else code

    def binop(s, op, a, at, b, bt):
        at, bt = prim(at), prim(bt)
        if op == '+' and (at == 'String' or bt == 'String'): return f'({s.s_(a, at)}+{s.s_(b, bt)})', 'String'
        if op in ('&&', '||'): return f'({a}{op}{b})', 'boolean'
        if op in ('==', '!='):
            if a == 'null' or b == 'null': return f'({a}{op}{b})', 'boolean'
            return f'({a}{op}={b})', 'boolean'
        if op in ('<', '>', '<=', '>='): return f'({a}{op}{b})', 'boolean'
        known = at in NUM and bt in NUM
        big = 'double' if 'double' in (at, bt) else 'float' if 'float' in (at, bt) else 'long' if 'long' in (at, bt) else 'int'
        if op in ('&', '|', '^'):
            if at == 'boolean' or bt == 'boolean': return f'!!({a}{op}{b})', 'boolean'
            if known and big == 'long': return f"$lop('{op}',{a},{b})", 'long'
            return f'({a}{op}{b})', 'int' if known else None
        if op in ('<<', '>>', '>>>'):
            if at == 'long': return f"$lop('{op}',{a},{b})", 'long'
            return (f'(({a}>>>{b})|0)' if op == '>>>' else f'({a}{op}{b})'), 'int'
        if not known:
            if op == '+': return f'$add({a},{b})', None
            if op == '/':
                if big in ('float', 'double'): return f'({a}/{b})', big
                return f'$div({a},{b})', None
            return f'({a}{op}{b})', big if big != 'int' else None
        if big in ('float', 'double'): return f'({a}{op}{b})', big
        if op == '/': return f'$idiv({a},{b})', big
        if op == '%': return f'$imod({a},{b})', big
        if big == 'long': return f"({a}{op}{b})" if op != '*' else f"$lmul({a},{b})", 'long'
        if op == '*': return f'Math.imul({a},{b})', 'int'
        return f'({a}{op}{b}|0)', 'int'

    # ---- expresiones
    def x(s, n): return s.e(n)[0]

    def e(s, n):
        f = getattr(s, 'e_' + n.type, None)
        if f is None: raise SystemExit(f'expresion sin traducir: {n.type} en {s.c.id}: {T(n)[:80]}')
        return f(n)

    def e_decimal_integer_literal(s, n):
        t = T(n).replace('_', ''); lg = t[-1] in 'lL'
        return t.rstrip('lL'), 'long' if lg else 'int'
    def e_hex_integer_literal(s, n):
        t = T(n).replace('_', '')
        if t[-1] in 'lL': return str(int(t[:-1], 16)), 'long'
        v = int(t, 16); return str(v - (1 << 32) if v >= 1 << 31 else v), 'int'
    e_octal_integer_literal = e_binary_integer_literal = lambda s, n: (str(int(T(n).replace('_', ''), 0)), 'int')
    def e_decimal_floating_point_literal(s, n):
        t = T(n).replace('_', ''); return t.rstrip('fFdD'), 'float' if t[-1] in 'fF' else 'double'
    def e_string_literal(s, n):
        t = T(n)
        if t.startswith('"""'):
            ls = t[3:-3].split('\n')[1:]; ind = min((len(l) - len(l.lstrip()) for l in ls if l.strip()), default=0)
            return json.dumps('\n'.join(l[ind:] for l in ls), ensure_ascii=False).replace('\\\\', '\\'), 'String'
        return re.sub(r'\\([0-7])(?![0-7])', lambda m: '\\x%02x' % int(m[1], 8), t), 'String'
    def e_character_literal(s, n):
        b = T(n)[1:-1]; esc = {'n': 10, 't': 9, 'r': 13, '0': 0, 'b': 8, 'f': 12, '\\': 92, "'": 39, '"': 34}
        if b[0] == '\\': return str(int(b[2:], 16) if b[1] == 'u' else esc[b[1]]), 'char'
        return str(ord(b)), 'char'
    def e_true(s, n): return 'true', 'boolean'
    def e_false(s, n): return 'false', 'boolean'
    def e_null_literal(s, n): return 'null', None
    def e_this(s, n): return s.this(), s.c.id if not s.c.local else None
    def e_parenthesized_expression(s, n): c, t = s.e(KIDS(n)[0]); return f'({c})', t
    def e_class_literal(s, n):
        k = resolve(T(KIDS(n)[0]), s.c); nm = T(KIDS(n)[0])
        return (f"$class(D['{k.id}'])" if k else f"$class($J.{nm.split('.')[-1]})"), 'Class'

    def e_identifier(s, n):
        nm = T(n)
        t = s.local(nm)
        if t: return s.v(nm), None if t == '?' else t
        c = s.c
        while c is not None:
            k, f = find_field(c, nm)
            if f: return (f"R['{k.id}']._{nm}" if f[1] else f'{s.this(c)}._{nm}'), s.fq(f[0], k)
            base = next((raw(x.sup) for x in supers(c) if x.sup and not resolve(x.sup, x.outer or x)), None)
            if base and nm in (SCREENF if base.endswith('Screen') else LIBF): return f'{s.this(c)}._{nm}', LIB_FIELD.get(nm)
            c = c.outer
        k = resolve(nm, s.c)
        if k: return f"R['{k.id}']", None
        return f'$J.{nm}', None

    def fq(s, t, ctx):
        k = resolve(t, ctx) if t and '<' not in t and '[' not in t else None
        return k.id if k else t

    def typeref(s, n):
        """Texto que nombra un tipo -> (codigo, clase del proyecto) o None."""
        t = T(n)
        if not re.fullmatch(r'[\w.\s]+', t): return None
        ps = re.sub(r'\s', '', t).split('.')
        if s.local(ps[0]): return None
        c = s.c
        while c is not None:
            if find_field(c, ps[0])[1]: return None
            c = c.outer
        while len(ps) > 1 and ps[0][:1].islower(): ps = ps[1:]
        if not ps[0][:1].isupper(): return None
        k = resolve(ps[0], s.c)
        for i, p in enumerate(ps[1:]):
            if k is None: break
            q = k.nested.get(p)
            if q is None: return None
            k = q
        if k: return f"R['{k.id}']", k
        if all(p[:1].isupper() and not p.isupper() for p in ps): return '$J.' + ps[-1], None
        return None

    def e_field_access(s, n):
        o, nm = F(n, 'object'), T(F(n, 'field'))
        if nm == 'this':
            k = resolve(T(o), s.c); return s.this(k), k.id
        r = s.typeref(o)
        if r:
            if r[1]:
                k, f = find_field(r[1], nm)
                if f: return f"R['{k.id}']._{nm}", s.fq(f[0], k)
            if nm == 'length' and not r[1]: pass
            t = 'long' if r[0] == '$J.Long' else 'String' if nm.startswith('NATIVE') else 'int' if r[0] in ('$J.Integer', '$J.GLFW') else None
            return f'{r[0]}._{nm}', t
        c, t = s.e(o)
        if nm == 'length' and (t is None or t.endswith('[]')): return f'{c}.length', 'int'
        k = resolve(t, s.c) if t and t in CLS or t and resolve(t, s.c) else None
        k = CLS.get(t) or k
        if k:
            q, f = find_field(k, nm)
            if f: return (f"R['{q.id}']._{nm}" if f[1] else f'{c}._{nm}'), s.fq(f[0], q)
        return f'{c}._{nm}', LIB_FIELD.get(nm)

    def args(s, n): return [s.e(a) for a in KIDS(n)]

    def e_method_invocation(s, n):
        nm = T(F(n, 'name')); o = F(n, 'object'); a = s.args(F(n, 'arguments')); j = ','.join
        mine = j(x[0] for x in a); libr = j(s.lib(*x) for x in a)
        if o is None:
            c = s.c
            while c is not None:
                k, m = find_method(c, nm, len(a))
                if m: return (f"R['{k.id}'].{nm}({mine})" if m[3] else f'{s.this(c)}.{nm}({mine})'), s.fq(m[1], k)
                c = c.outer
            c = s.c
            while c.outer is not None and not any(x.sup and not resolve(x.sup, x.outer or x) for x in supers(c)): c = c.outer
            if nm in ('getClass', 'hashCode', 'equals', 'toString'): c = s.c
            return f"$inv({s.this(c)},'{nm}',[{libr}])", ANY_RET.get(nm)
        if o.type == 'super': return f'super.{nm}({libr})', ANY_RET.get(nm)
        if o.type == 'field_access' and T(o).endswith('.super'): return f"D['{resolve(T(o)[:-6], s.c).id}'].prototype.{nm}.call({s.this()},{mine})", None
        r = s.typeref(o)
        if r:
            if r[1]:
                k, m = find_method(r[1], nm, len(a))
                if m: return f"R['{k.id}'].{nm}({mine})", s.fq(m[1], k)
                return f"{r[0]}.{nm}({mine})", (r[1].id if nm == 'valueOf' else r[1].id + '[]' if nm == 'values' else None)
            lib = r[0][3:]; t = None; ts = [prim(x[1]) for x in a]
            if lib == 'Math':
                if nm in ('max', 'min', 'abs'):
                    t = None if any(x not in NUM for x in ts) else 'double' if 'double' in ts else 'float' if 'float' in ts else 'long' if 'long' in ts else 'int'
                elif nm in ('floorMod', 'floorDiv', 'addExact', 'multiplyExact', 'subtractExact'): t = 'long' if 'long' in ts else 'int'
                elif nm == 'round': t = 'int' if ts == ['float'] else 'long'
                elif nm == 'toIntExact': t = 'int'
                else: t = 'double'
            elif lib == 'Character': t = 'boolean' if nm.startswith('is') else 'char' if nm.startswith('to') and nm != 'toString' else 'int' if nm != 'toString' else 'String'
            elif lib in ('Integer', 'Long', 'Double', 'Float') and nm in ('parseInt', 'parseLong', 'compare', 'bitCount', 'parseDouble', 'parseFloat', 'signum'):
                t = {'parseLong': 'long', 'parseDouble': 'double', 'parseFloat': 'float'}.get(nm, 'int')
            elif lib == 'String' or nm in ('toHexString', 'getProperty', 'toString', 'normalize', 'join'): t = 'String'
            elif lib == 'List' and nm in ('of', 'copyOf') and a: t = f'List<{a[0][1]}>' if a[0][1] and nm == 'of' else a[0][1]
            elif lib == 'System': t = ANY_RET.get(nm)
            elif lib == 'Files' and nm == 'size': t = 'long'
            elif lib == 'Arrays' and nm.startswith('copyOf'): t = a[0][1]
            elif lib == 'Component': t = 'Component'
            elif lib in ('Duration',): t = 'Duration'
            return f'{r[0]}.{nm}({libr})', t
        c, t = s.e(o); t0 = raw(t) if t else None
        if t0 == 'String': return f"$S.{nm}({j([c] + [s.lib(*x) for x in a])})", STR_RET.get(nm)
        k = CLS.get(t0) or (resolve(t0, s.c) if t0 and '[' not in t0 else None)
        if k:
            q, m = find_method(k, nm, len(a))
            if m and k.kind != 'interface': return f'{c}.{nm}({mine})', s.fq(m[1], q)
            if m: return f"$inv({c},'{nm}',[{mine}])", s.fq(m[1], q)
        rt = ANY_RET.get(nm)
        if t0 in ('List', 'ArrayList', 'Deque', 'ArrayDeque', 'Collection', 'CopyOnWriteArrayList', 'Iterator', 'Optional', 'Set'):
            if nm in ('get', 'remove', 'getFirst', 'getLast', 'removeFirst', 'removeLast', 'poll', 'peek', 'pollFirst', 'pollLast', 'peekFirst', 'peekLast', 'next', 'orElse', 'orElseThrow') and not (nm == 'remove' and t0 == 'Set'):
                rt = s.fq(elem(t), s.c) if elem(t) else None
            elif nm in ('indexOf', 'lastIndexOf'): rt = 'int'
            elif nm == 'subList': rt = t
        elif t0 and t0.endswith('Map') and nm in ('get', 'getOrDefault', 'remove', 'put', 'computeIfAbsent', 'putIfAbsent'):
            rt = s.fq(elem(t, 1), s.c) if elem(t, 1) else None
        elif t0 == 'Entry' or t and 'Entry<' in t:
            if nm in ('getKey', 'getValue'): rt = s.fq(elem(t, nm == 'getValue'), s.c) if elem(t) else None
        elif t0 == 'StringBuilder':
            rt = {'length': 'int', 'append': 'StringBuilder', 'charAt': 'char', 'toString': 'String', 'insert': 'StringBuilder', 'indexOf': 'int'}.get(nm)
            if nm == 'append' and a and prim(a[0][1]) in ('float', 'double'): libr = f'$fs({a[0][0]})'
        elif t0 in ('AtomicInteger', 'AtomicLong', 'AtomicBoolean') : rt = {'AtomicInteger': 'int', 'AtomicLong': 'long', 'AtomicBoolean': 'boolean'}[t0]
        elif t0 == 'Component' and nm in ('copy', 'append', 'withStyle'): rt = 'Component'
        elif t0 and t0.endswith('[]') and nm == 'clone': rt = t0
        return f"$inv({c},'{nm}',[{libr}])", rt

    def e_object_creation_expression(s, n):
        ty = clean(T(F(n, 'type'))); a = [s.e(x) for x in KIDS(F(n, 'arguments'))]
        body = next((c for c in n.children if c.type == 'class_body'), None)
        k = resolve(ty, s.c)
        mine = ','.join(x[0] for x in a); libr = ','.join(s.lib(*x) for x in a)
        if body is not None:
            c = Cls('anon' + str(n.start_byte), body, s.c, 'class', True)
            if k and k.kind == 'interface' or not k and raw(ty) in IFACES: c.ifs = [ty]
            else: c.sup = ty
            collect(c); CLS[c.id] = c
            sub = Emit(c); sub.scopes = [dict(x) for x in s.scopes]
            return f'$new({sub.cls_expr()},[{mine if k else libr}],null)', k.id if k else ty
        if k: return f"$new(R['{k.id}'],[{mine}],{s.outer_for(k)})", k.id
        return f"$new($J.{raw(ty).split('.')[-1]},[{libr}])", ty

    def outer_for(s, k):
        if k.static or not k.outer: return 'null'
        c = s.c
        while c is not None and k.outer not in allsup(c): c = c.outer
        return s.this(c) if c else 'null'

    def e_array_creation_expression(s, n):
        ty = clean(T(F(n, 'type'))); v = F(n, 'value')
        dims = [c for c in n.children if c.type == 'dimensions_expr']; more = F(n, 'dimensions')
        nd = len(dims) + sum(T(c).count('[') for c in n.children if c.type == 'dimensions')
        full = ty + '[]' * nd
        if v is not None: return s.arr(v, full[:-2]), full
        return f"$arr([{','.join(s.x(KIDS(d)[0]) for d in dims)}],{s.dflt(ty) if nd == len(dims) else 'null'})", full

    def arr(s, v, et):
        return '[' + ','.join(s.arr(c, et[:-2]) if c.type == 'array_initializer' else s.coerce(*s.e(c), et) for c in KIDS(v)) + ']'
    def e_array_initializer(s, n): return s.arr(n, 'Object'), None

    @staticmethod
    def dflt(t): return '0' if t in NUM else 'false' if t == 'boolean' else 'null'

    def e_array_access(s, n):
        a, t = s.e(F(n, 'array')); return f'{a}[$ix({a},{s.x(F(n, "index"))})]', t[:-2] if t and t.endswith('[]') else None

    def e_unary_expression(s, n):
        op = T(F(n, 'operator')); c, t = s.e(F(n, 'operand'))
        return f'({op}{c})', prim(t) if op != '!' else 'boolean'
    def e_update_expression(s, n):
        k = [c for c in n.children]; pre = T(k[0]) in ('++', '--')
        c, t = s.e(k[1] if pre else k[0]); op = T(k[0] if pre else k[1])
        return (op + c if pre else c + op), t

    def e_assignment_expression(s, n):
        l, lt = s.e(F(n, 'left')); r, rt = s.e(F(n, 'right')); op = T(F(n, 'operator'))
        if op == '=': return f'({l}={s.coerce(r, rt, lt) if lt else r})', lt or rt
        c, t = s.binop(op[:-1], l, lt, r, rt)
        if op == '+=' and prim(lt) == 'char': c = f'({c}&65535)'
        return f'({l}={s.coerce(c, t, lt) if lt else c})', lt

    def e_binary_expression(s, n):
        a = s.e(F(n, 'left')); b = s.e(F(n, 'right')); return s.binop(T(F(n, 'operator')), *a, *b)

    def e_ternary_expression(s, n):
        c = s.x(F(n, 'condition')); a, at = s.e(F(n, 'consequence')); b, bt = s.e(F(n, 'alternative'))
        pa, pb = prim(at), prim(bt)
        t = at if at == bt else (('double' if 'double' in (pa, pb) else 'float' if 'float' in (pa, pb) else 'long' if 'long' in (pa, pb) else 'int')
                                 if pa in NUM and pb in NUM else bt if at is None else at)
        return f'({c}?{a}:{b})', t

    def e_cast_expression(s, n):
        ty = clean(T(n.children_by_field_name('type')[0])); c, t = s.e(F(n, 'value')); p = prim(t)
        if ty in ('int', 'short', 'byte', 'char', 'long'):
            c = f'$i({c})' if p in ('float', 'double') or p not in NUM else c
            if ty == 'int': c = f'$l2i({c})' if p == 'long' or p not in NUM else f'({c}|0)' if p in ('float', 'double') else c
            if ty == 'char': c = f'({c}&65535)'
            if ty == 'byte': c = f'(({c})<<24>>24)'
            if ty == 'short': c = f'(({c})<<16>>16)'
            if ty == 'long' and p in ('float', 'double'): pass
            return c, ty
        if ty in ('float', 'double'): return (f'Math.fround({c})' if ty == 'float' else c), ty
        return c, s.fq(ty, s.c)

    def ist(s, v, ty):
        k = resolve(ty, s.c) if '[' not in ty else None
        return f"$ist({v},{'D[' + repr(k.id) + ']' if k else repr(raw(ty).split('.')[-1])})"

    def e_instanceof_expression(s, n):
        v = s.x(F(n, 'left')); ty = clean(T(F(n, 'right'))) if F(n, 'right') else None; nm = F(n, 'name')
        if nm is None: return s.ist(v, ty), 'boolean'
        name = T(nm); s.pat.append(name); s.scopes[-1][name] = s.fq(ty, s.c)
        return s.ist(f'({s.v(name)}={v})', ty), 'boolean'

    def e_lambda_expression(s, n):
        p = F(n, 'parameters'); s.push()
        if p.type == 'identifier': ps = [(T(p), None)]
        elif p.type == 'inferred_parameters': ps = [(T(c), None) for c in KIDS(p)]
        else: ps = [(a, b) for a, b, _ in params(p)]
        names = [s.decl(a, b or '?') for a, b in ps]; b = F(n, 'body')
        if b.type == 'block':
            old = s.ret; s.ret = None; code = '{' + s.block(b) + '}'; s.ret = old
        else: code = s.x(b); code = f'({code})'
        s.pop(); return f"(({','.join(names)})=>{code})", 'lambda'

    def e_method_reference(s, n):
        k = [c for c in n.children if c.type != '::' and 'comment' not in c.type]; nm = T(k[-1]); o = k[0]
        if nm == 'new':
            if T(o).endswith('[]'): return '((n)=>$arr([n],null))', 'lambda'
            q = resolve(T(o), s.c)
            return (f"((...a)=>$new(R['{q.id}'],a,{s.outer_for(q)}))" if q else f'((...a)=>$new($J.{raw(T(o))},a))'), 'lambda'
        r = None if o.type in ('this', 'super') else s.typeref(o)
        if r:
            if r[1]:
                q, m = find_method(r[1], nm)
                if m and m[3]: return f"((...a)=>R['{q.id}'].{nm}(...a))", 'lambda'
                return f"((o,...a)=>$inv(o,'{nm}',a))", 'lambda'
            return f"$ref({r[0]},'{nm}')", 'lambda'
        if o.type == 'super': return f'((...a)=>super.{nm}(...a))', 'lambda'
        c = s.x(o); return f"(($o)=>(...a)=>$inv($o,'{nm}',a))({c})", 'lambda'

    # ---- switch
    def case(s, lab, st):
        """Etiquetas de un caso; None es default."""
        out = []
        if T(lab).startswith('default'): return ['default:']
        for c in KIDS(lab):
            if c.type == 'identifier' and not s.local(T(c)):
                k = s.c; f = None
                while k is not None and not f: f = find_field(k, T(c))[1]; k = k.outer
                if f and prim(f[0]) in NUM | {'String'}: out.append(f'case {s.x(c)}:'); continue
                out.append(f"case '{T(c)}':")
            elif T(c) == 'default': out.append('default:')
            else: out.append(f'case {s.x(c)}:')
        return out

    def switch(s, n, val):
        out = [f"switch($sw({s.x(F(n, 'condition'))})){{"]
        ty = None
        for g in KIDS(F(n, 'body')):
            s.push(); ks = KIDS(g); labs = [c for c in ks if c.type == 'switch_label']; rest = [c for c in ks if c.type != 'switch_label']
            for l in labs: out += s.case(l, ty)
            if g.type == 'switch_rule':
                b = rest[0]
                if b.type == 'expression_statement' and val:
                    c, t = s.e(KIDS(b)[0]); ty = ty or t; out.append(f'return {c};')
                elif b.type == 'block': out.append('{' + s.block(b) + '}' + ('' if val else 'break;'))
                else: out.append(s.st(b) + ('' if val else 'break;'))
            else: out += [s.st(b) for b in rest]
            s.pop()
        out.append('}'); return ''.join(out), ty

    def e_switch_expression(s, n):
        old = getattr(s, 'val', False); s.val = True; c, t = s.switch(n, True); s.val = old
        return f'(()=>{{{c}}})()', t

    # ---- sentencias
    def block(s, n, kids=None):
        # Las variables de patron viven en su bloque: una lambda dentro de un
        # bucle debe capturar la de su vuelta, no la ultima.
        old = s.pat; s.pat = []; s.push()
        r = ''.join(s.st(c) for c in (KIDS(n) if kids is None else kids)); s.pop()
        r = s.hoist() + r; s.pat = old; return r

    def hoist(s): return f"let {','.join(map(s.v, dict.fromkeys(s.pat)))};" if s.pat else ''

    def st(s, n):
        f = getattr(s, 's_' + n.type, None)
        if f is None: raise SystemExit(f'sentencia sin traducir: {n.type} en {s.c.id}: {T(n)[:80]}')
        return f(n) + '\n'

    def s_block(s, n): return '{' + s.block(n) + '}'
    def s_local_variable_declaration(s, n):
        ty = clean(T(F(n, 'type'))); out = []
        for d in n.children_by_field_name('declarator'):
            nm = T(F(d, 'name')); v = F(d, 'value'); dim = F(d, 'dimensions'); t = ty + (T(dim) if dim else '')
            if v is None: out.append(f"let {s.decl(nm, s.fq(t, s.c))};"); continue
            if v.type == 'array_initializer': c, vt = s.arr(v, t[:-2]), t
            else: c, vt = s.e(v)
            if ty == 'var': t = vt
            else: t = s.fq(t, s.c); c = s.coerce(c, vt, t)
            out.append(f'let {s.decl(nm, t or "?")}={c};')
        return ''.join(out)
    def s_expression_statement(s, n):
        k = KIDS(n)[0]
        if k.type == 'switch_expression':
            old = getattr(s, 'val', False); s.val = False; c = s.switch(k, False)[0]; s.val = old; return c
        return s.x(k) + ';'
    def s_switch_expression(s, n):
        old = getattr(s, 'val', False); s.val = False; c = s.switch(n, False)[0]; s.val = old; return c
    def s_if_statement(s, n):
        c = s.x(F(n, 'condition')); a = F(n, 'alternative')
        s.push(); r = f"if{c}{{{s.st(F(n, 'consequence'))}}}"; s.pop()
        return r + (f'else {{{s.st(a)}}}' if a else '')
    def s_while_statement(s, n): return f"while{s.x(F(n, 'condition'))}{{{s.st(F(n, 'body'))}}}"
    def s_do_statement(s, n): return f"do{{{s.st(F(n, 'body'))}}}while{s.x(F(n, 'condition'))};"
    def s_for_statement(s, n):
        s.push(); i = n.children_by_field_name('init'); u = n.children_by_field_name('update'); c = F(n, 'condition')
        if i and i[0].type == 'local_variable_declaration': ini = s.st(i[0]).strip().rstrip(';').replace(';let ', ',')
        else: ini = ','.join(s.x(z) for z in i)
        r = f"for({ini};{s.x(c) if c else ''};{','.join(s.x(z) for z in u)}){{{s.st(F(n, 'body'))}}}"; s.pop(); return r
    def s_enhanced_for_statement(s, n):
        v, vt = s.e(F(n, 'value')); ty = clean(T(F(n, 'type'))); s.push()
        t = s.fq(ty, s.c) if ty != 'var' else (vt[:-2] if vt and vt.endswith('[]') else s.fq(elem(vt), s.c) if elem(vt) else None)
        r = f"for(let {s.decl(T(F(n, 'name')), t or '?')} of $it({v})){{{s.st(F(n, 'body'))}}}"; s.pop(); return r
    def s_return_statement(s, n):
        k = KIDS(n)
        if not k: return 'return;'
        c, t = s.e(k[0]); return f'return {s.coerce(c, t, s.ret) if s.ret else c};'
    def s_yield_statement(s, n): return f'return {s.x(KIDS(n)[0])};'
    def s_throw_statement(s, n): return f'throw {s.x(KIDS(n)[0])};'
    def s_break_statement(s, n): k = KIDS(n); return f"break{' ' + T(k[0]) if k else ''};"
    def s_continue_statement(s, n): k = KIDS(n); return f"continue{' ' + T(k[0]) if k else ''};"
    def s_labeled_statement(s, n): k = KIDS(n); return f'{T(k[0])}: {s.st(k[1])}'
    def s_synchronized_statement(s, n): return '{' + s.block(F(n, 'body')) + '}'
    def s_assert_statement(s, n): return ''
    def s_line_comment(s, n): return ''
    s_block_comment = s_line_comment
    def s_empty_statement(s, n): return ';'
    def s_explicit_constructor_invocation(s, n): return ''
    def s_class_declaration(s, n):
        k = Cls(T(F(n, 'name')), n, s.c, KIND[n.type], False); k.static = True; collect(k); s.c.nested[k.simple] = k; CLS[k.id] = k
        sub = Emit(k); sub.scopes = [dict(x) for x in s.scopes]
        return f"D['{k.id}']={sub.cls_expr()};"
    s_record_declaration = s_enum_declaration = s_interface_declaration = s_class_declaration
    def s_try_with_resources_statement(s, n): return s.s_try_statement(n)
    def s_try_statement(s, n):
        s.push(); pre = ''; clo = ''
        r = F(n, 'resources')
        if r is not None:
            for q in KIDS(r):
                if F(q, 'name') is None: continue
                v, vt = s.e(F(q, 'value')); nm = T(F(q, 'name')); ty = clean(T(F(q, 'type')))
                pre += f"let {s.decl(nm, vt if ty == 'var' else s.fq(ty, s.c)) }={v};"; clo = f"if({s.v(nm)}!=null)$inv({s.v(nm)},'close',[]);" + clo
        body = s.block(F(n, 'body')); 
        if r is not None: body = f'{pre}try{{{body}}}finally{{{clo}}}'
        s.pop(); out = f'try{{{body}}}'; cat = [c for c in KIDS(n) if c.type == 'catch_clause']; fin = next((c for c in KIDS(n) if c.type == 'finally_clause'), None)
        if cat:
            e = s.tmp(); out += f'catch({e}){{{e}=$wrap({e});'
            for i, c in enumerate(cat):
                p = next(x for x in KIDS(c) if x.type == 'catch_formal_parameter'); ty = next(x for x in KIDS(p) if x.type == 'catch_type')
                s.push(); nm = s.decl(T(F(p, 'name')), 'Throwable')
                cond = '||'.join(s.ist(e, clean(T(x))) for x in KIDS(ty))
                out += ('else ' if i else '') + f"if({cond}){{let {nm}={e};{s.block(F(c, 'body'))}}}"; s.pop()
            out += f'else throw {e};}}'
        if fin: out += f"finally{{{s.block(KIDS(fin)[0])}}}"
        if not cat and not fin: out = '{' + body + '}'
        return out

    # ---- clases
    def head(s):
        c = s.c; o = [f'const $t{c.depth}=this;']; k = c; e = f'$t{c.depth}'
        while k.outer is not None and not k.static and not k.local:
            e += '.$o'; k = k.outer; o.append(f'const $t{k.depth}={e};')
        return ''.join(o)

    def func(s, ps, body, ret, static, extra=''):
        s.push(); s.push(); s.pat = []; s.ret = ret if ret not in ('void', None) else None; s.static = static
        names = [('...' if v else '') + s.decl(p, s.fq(t, s.c)) for p, t, v in ps]
        b = s.block(body) if not isinstance(body, list) else s.block(None, body)
        s.pop(); s.pop()
        return f"({','.join(names)}){{{'' if static else s.head()}{extra}{b}}}"

    def cls_expr(s):
        c, n = s.c, s.c.node; body = F(n, 'body') if n.type != 'class_body' else n
        k = resolve(c.sup, c.outer or c) if c.sup else None
        base = f"D['{k.id}']" if k else f"$J.{raw(c.sup).split('.')[-1]}" if c.sup else '$J.Enum' if c.kind == 'enum' else '$J.Record' if c.kind == 'record' else '$J.Object'
        out = []; fi = []; si = []; ctors = []; meth = {}; cs = c.id; u = re.sub(r'\W', '_', cs)
        for m in members(body):
            ms = mods(m); st = 'static' in ms or c.kind == 'interface'
            if m.type == 'enum_constant':
                a = F(m, 'arguments'); av = ','.join(x[0] for x in s.args(a)) if a else ''; b = F(m, 'body'); q = f"D['{cs}']"
                if b:
                    z = Cls('E' + T(F(m, 'name')), b, c, 'class', True); z.sup = c.simple; collect(z); CLS[z.id] = z; q = Emit(z).cls_expr()
                nm = T(F(m, 'name')); si.append(f"C._{nm}=$enum({q},'{nm}',{c.consts.index(nm)},[{av}]);")
            elif m.type in ('field_declaration', 'constant_declaration'):
                for d in m.children_by_field_name('declarator'):
                    nm = T(F(d, 'name')); t, _ = c.fields[nm]; v = F(d, 'value')
                    s.push(); s.pat = []
                    if v is None: x = s.dflt(t)
                    elif v.type == 'array_initializer': x = s.arr(v, t[:-2])
                    else: x = s.coerce(*s.e(v), t)
                    s.pop()
                    (si if st else fi).append(f"{'C' if st else s.this()}._{nm}={x};")
                    if st: out.append(f'static _{nm}={s.dflt(t)};')
            elif m.type == 'static_initializer':
                si.append('{' + s.block(KIDS(m)[0]) + '}')
            elif m.type == 'block': fi.append('{' + s.block(m) + '}')
            elif m.type == 'method_declaration':
                b = F(m, 'body')
                if b is None: continue
                st = 'static' in ms; meth.setdefault((T(F(m, 'name')), st), []).append((params(F(m, 'parameters')), b, clean(T(F(m, 'type')))))
            elif m.type in ('constructor_declaration', 'compact_constructor_declaration'):
                ps = params(F(m, 'parameters')) if m.type[0:3] == 'con' else c.comps
                b = KIDS(F(m, 'body')); ex = next((x for x in b if x.type == 'explicit_constructor_invocation'), None); pre = ''
                s.push(); [s.decl(p, s.fq(t, c)) for p, t, _ in ps]
                if ex is not None:
                    av = ','.join(x[0] for x in s.args(F(ex, 'arguments')))
                    pre = f'{s.this()}.$c({av});' if T(F(ex, 'constructor')) == 'this' else f'super.$c({av});D_.prototype.$fi.call({s.this()});'
                else: pre = f'super.$c();D_.prototype.$fi.call({s.this()});'
                s.pop(); post = ''
                if m.type[0:3] != 'con': post = ''.join(f'{s.this()}._{p}={s.v(p)};' for p, _, _ in ps)
                f = s.func(ps, b, None, False, pre); ctors.append((ps, f[:-1] + post + '}'))
        if c.kind == 'record':
            if not any(len(p) == len(c.comps) for p, _ in ctors):
                ctors.append((c.comps, f"({','.join(s.v(p) for p, _, _ in c.comps)}){{{s.head()}" + ''.join(f'{s.this()}._{p}={s.v(p)};' for p, _, _ in c.comps) + '}'))
            for p, _, _ in c.comps:
                if (p, False) not in meth: out.append(f'{p}(){{return this._{p};}}')
            out.append(f"static $comps={json.dumps([p for p, _, _ in c.comps])};")
        sig = lambda ps: [[s.sig(t) for _, t, _ in ps], any(v for _, _, v in ps)]
        for (nm, st), v in meth.items():
            pre = 'static ' if st else ''
            sup = next((q for q in supers(c)[1:] if nm in q.methods and any(len(a[0]) != len(v[0][0]) for a in q.methods[nm])), None)
            if len(v) == 1 and not sup: out.append(f'{pre}{nm}{s.func(v[0][0], v[0][1], v[0][2], st)}')
            else:
                for i, (ps, b, r) in enumerate(v): out.append(f'{pre}{nm}${u}${i}{s.func(ps, b, r, st)}')
                out.append(f"{pre}{nm}(...a){{const i=$ov({json.dumps([sig(x[0]) for x in v])},a);return i<0?super.{nm}(...a):this['{nm}${u}$'+i](...a);}}")
        if ctors:
            for i, (ps, f) in enumerate(ctors): out.append(f'$c${u}${i}{f}')
            out.append(f"$c(...a){{this['$c${u}$'+Math.max(0,$ov({json.dumps([sig(x[0]) for x in ctors])},a))](...a);}}")
        else: out.append(f'$c(...a){{super.$c(...a);D_.prototype.$fi.call(this);}}')
        out.append(f"$fi(){{{s.head()}{''.join(fi)}}}")
        out.append(f"static $si(){{const C=this;{''.join(si)}}}")
        ifs = [f"D['{q.id}']" for q in (resolve(i, c.outer or c) for i in c.ifs) if q]
        libs = [raw(i).split('.')[-1] for i in c.ifs if not resolve(i, c.outer or c)]
        name = 'uy.santipdr.siege.client.' + cs
        return (f"(()=>{{const D_=class extends {base}{{{''.join(chr(10) + x for x in out)}\n}};"
                f"return $def(D_,{json.dumps(name)},{json.dumps(c.kind)},[{','.join(ifs)}],{json.dumps(libs)},{json.dumps(c.consts)});}})()")

    def sig(s, t):
        k = resolve(t, s.c) if '[' not in t else None
        return ('@' + k.id) if k else raw(t) if not t.endswith('[]') else 'Array'


SCREENF = {'width', 'height', 'font', 'minecraft', 'title', 'serverSelectionList', 'children', 'renderables'}
LIBF = {'width', 'height', 'active', 'visible', 'value', 'message', 'alpha',
        'isHovered', 'looping', 'volume', 'pitch', 'x', 'y', 'z', 'delay', 'relative', 'attenuation', 'sound', 'random'}
IFACES = {'Runnable', 'Comparator', 'GuiEventListener', 'Renderable', 'Consumer', 'Supplier', 'FormattedCharSequence', 'AudioStream', 'Closeable'}


def main(src, out):
    for f in sorted(glob.glob(src + '/**/*.java', recursive=True)):
        t = P.parse(open(f, 'rb').read()).root_node
        for n in KIDS(t):
            if n.type in KIND:
                c = Cls(T(F(n, 'name')), n, None, KIND[n.type]); TOP[c.simple] = c; CLS[c.id] = c; collect(c)
    done = []; res = []
    def emit(c):
        if c.id in done: return
        done.append(c.id)
        for i in [c.sup] + c.ifs:
            k = resolve(i, c.outer or c) if i else None
            if k: emit(k)
        res.append(f"D['{c.id}']={Emit(c).cls_expr()};")
    for c in list(CLS.values()):
        if not c.local: emit(c)
    open(out, 'w').write('module.exports=(rt)=>{const {' + 'D,R,$J,$S,$inv,$new,$def,$enum,$class,$ref,$ov,$ist,$wrap,$it,$ix,$arr,$sw,$str,$chr,$fs,$i,$l2i,$lop,$lmul,$add,$div,$idiv,$imod' + '}=rt;\n' + '\n'.join(res) + '\n};\n')
    print(len(done), 'clases')


if __name__ == '__main__': main(sys.argv[1], sys.argv[2])
