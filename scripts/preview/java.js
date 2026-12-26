'use strict';
// Dobles de la biblioteca de Java para el codigo traducido por transpile.py.
// Solo cubre lo que SIEGE usa; lo que falte se anota en `missing` y no se finge.
const fs = require('fs'), np = require('path');
const PROPS = { 'os.name': 'Windows 11', 'java.version': '17.0.9', 'user.home': '/home/usuario', 'java.io.tmpdir': '/tmp', 'os.arch': 'amd64' };
const D = {}, missing = new Set(), errors = [], idle = [];
const clock = { ms: 1766500000000 };
const cfg = { resources: '', config: '', scale: 2, lang: 'es_ar', log: false };
const $J_ = {};

// ---- base
class JObject {
  $c() {} $fi() {}
  toString() { return this.constructor.$simple + '@1'; }
  equals(o) { return this === o; }
  hashCode() { return this.$h ||= ++JObject.n; }
  getClass() { return $class(this.constructor); }
}
JObject.n = 1000; JObject.$simple = 'Object';
const obj = o => Object.assign(new JObject(), o);
const make = (C, ...a) => { const o = new C(); o.$c(...a); return o; };
class JEnum extends JObject {
  name() { return this.$name; } ordinal() { return this.$ord; } toString() { return this.$name; } compareTo(o) { return this.$ord - o.$ord; }
}
class JRecord extends JObject {
  comps() { return this.constructor.$comps.map(c => this['_' + c]); }
  equals(o) { return o != null && o.constructor === this.constructor && this.comps().every((v, i) => eq(v, o.comps()[i])); }
  hashCode() { return hash(key(this)); }
  toString() { return this.constructor.$simple + '[' + this.constructor.$comps.map(c => c + '=' + $str(this['_' + c])).join(', ') + ']'; }
}
class Throwable extends JObject {
  $c(m, c) { if (m instanceof Throwable) { c = m; m = String(m); } this.m = m ?? null; this.cause = c ?? null; this.js = new Error(m); }
  getMessage() { return this.m; } getCause() { return this.cause; } printStackTrace() {} addSuppressed() {} getStackTrace() { return []; }
  toString() { return this.constructor.$simple + (this.m ? ': ' + this.m : ''); }
}
const EX = { Throwable };
('Exception<Throwable Error<Throwable RuntimeException<Exception IOException<Exception IllegalArgumentException<RuntimeException IllegalStateException<RuntimeException '
  + 'NullPointerException<RuntimeException UnsupportedOperationException<RuntimeException InterruptedException<Exception NumberFormatException<IllegalArgumentException '
  + 'IndexOutOfBoundsException<RuntimeException ArithmeticException<RuntimeException LinkageError<Error EOFException<IOException FileAlreadyExistsException<IOException '
  + 'NoSuchFileException<IOException AtomicMoveNotSupportedException<IOException UncheckedIOException<RuntimeException SecurityException<RuntimeException '
  + 'InvalidPathException<IllegalArgumentException URISyntaxException<Exception GeneralSecurityException<Exception NoSuchAlgorithmException<Exception '
  + 'ExecutionException<Exception TimeoutException<Exception ReflectiveOperationException<Exception NoSuchElementException<RuntimeException '
  + 'AssertionError<Error OutOfMemoryError<Error UnsupportedAudioFileException<Exception RejectedExecutionException<RuntimeException DateTimeException<RuntimeException')
  .split(' ').forEach(s => { const [n, p] = s.split('<'); EX[n] = class extends EX[p] {}; EX[n].$simple = n; });
Throwable.$simple = 'Throwable';
const boom = (n, m) => { throw make(EX[n], m); };
const $wrap = e => {
  if (e instanceof Throwable) return e;
  if (e.code === 'ENOENT') return make(EX.NoSuchFileException, e.message);
  if (e.syscall) return make(EX.IOException, e.message);
  errors.push(e.stack.split('\n').slice(0, 5).join('\n'));
  const x = make(EX.NullPointerException, e.message); x.js = e; return x;
};
const eq = (a, b) => a === b || (a == null && b == null) || (a != null && b != null && typeof a === 'object' && !!a.equals && a.equals(b));
const hash = s => { let h = 0; for (let i = 0; i < s.length; i++) h = Math.imul(31, h) + s.charCodeAt(i) | 0; return h; };
const key = o => o == null ? 'null' : typeof o !== 'object' ? typeof o + ':' + o
  : o instanceof JRecord ? 'r' + o.constructor.$name + o.comps().map(key).join('|') : o instanceof List ? 'l' + o.a.map(key).join('|')
  : o instanceof JSet ? 's' + [...o.m.keys()].sort().join('|') : o instanceof Path ? 'p' + o.p : (o.$k ||= 'o' + (++JObject.n));

// ---- operaciones
const $i = v => { if (typeof v === 'string') throw new Error('$i sobre texto'); return v !== v ? 0 : Math.trunc(v); };
const $l2i = v => v !== v ? 0 : Number(BigInt.asIntN(32, BigInt(Math.trunc(v))));
const $lop = (op, a, b) => {
  a = BigInt(Math.trunc(a)); b = BigInt(Math.trunc(b));
  const r = op === '&' ? a & b : op === '|' ? a | b : op === '^' ? a ^ b : op === '<<' ? a << (b & 63n) : op === '>>' ? a >> (b & 63n) : BigInt.asUintN(64, a) >> (b & 63n);
  return Number(BigInt.asIntN(64, r));
};
const $lmul = (a, b) => { const r = a * b; return Number.isSafeInteger(r) ? r : Number(BigInt.asIntN(64, BigInt(Math.trunc(a)) * BigInt(Math.trunc(b)))); };
const $add = (a, b) => typeof a === 'string' || typeof b === 'string' ? $str(a) + $str(b) : a + b;
const $idiv = (a, b) => b === 0 ? boom('ArithmeticException', '/ by zero') : Math.trunc(a / b) + 0;
const $imod = (a, b) => b === 0 ? boom('ArithmeticException', '/ by zero') : a % b + 0;
const $div = (a, b) => Number.isInteger(a) && Number.isInteger(b) ? $idiv(a, b) : a / b;
const $chr = c => typeof c === 'number' ? String.fromCharCode(c) : c;
const $chrs = a => a.map($chr).join('');
const $fs = v => v == null ? 'null' : Number.isInteger(v) ? v + '.0' : String(v);
const $str = v => v == null ? 'null' : typeof v === 'string' ? v : typeof v === 'object' ? v.toString() : String(v);
const $sw = v => v == null ? boom('NullPointerException', 'switch') : v instanceof JEnum ? v.$name : v;
const $ix = (a, i) => i < 0 || i >= a.length ? boom('IndexOutOfBoundsException', `Index ${i} out of bounds for length ${a.length}`) : i;
const $arr = (d, v) => d.length === 1 ? new Array(d[0]).fill(v) : Array.from({ length: d[0] }, () => $arr(d.slice(1), v));
const $it = v => v == null ? boom('NullPointerException', 'for') : Array.isArray(v) ? v.slice() : v instanceof JMap ? v.entrySet().a : v.list().slice();
const cmp = (a, b) => typeof a === 'string' ? $S.compareTo(a, b) : typeof a === 'object' ? a.compareTo(b) : a < b ? -1 : a > b ? 1 : 0;
const FI = ['apply', 'accept', 'test', 'get', 'run', 'compare', 'applyAsInt', 'call'];
const call = (f, ...a) => { if (typeof f === 'function') return f(...a); const n = FI.find(n => typeof f[n] === 'function'); return f[n](...a); };
const FN = {
  thenComparing: (f, g, h) => { const k = h ? (a, b) => call(h, g(a), g(b)) : g.length >= 2 ? g : (a, b) => cmp(g(a), g(b)); return (a, b) => f(a, b) || k(a, b); },
  thenComparingInt: (f, g) => (a, b) => f(a, b) || g(a) - g(b), thenComparingLong: (f, g) => (a, b) => f(a, b) || g(a) - g(b), reversed: f => (a, b) => f(b, a),
  negate: f => (...a) => !f(...a), and: (f, g) => a => f(a) && g(a), getClass: () => $class(JObject), equals: (f, g) => f === g, hashCode: () => 1, toString: () => 'lambda'
};
const NUMM = { toString: String, equals: (a, b) => a === b, compareTo: cmp, intValue: Math.trunc, longValue: Math.trunc, doubleValue: v => v, floatValue: v => v, booleanValue: v => v, hashCode: v => v | 0 };
const $inv = (o, m, a) => {
  if (o == null) boom('NullPointerException', `.${m}() sobre null`);
  const t = typeof o;
  if (t === 'string') return $S[m](o, ...a);
  if (t === 'function') return Object.hasOwn(FN, m) ? FN[m](o, ...a) : o(...a);
  if (t === 'number' || t === 'boolean') return NUMM[m](o, ...a);
  if (Array.isArray(o)) return m === 'clone' ? o.slice() : $class(JObject);
  if (typeof o[m] === 'function') return o[m](...a);
  missing.add(`${o.constructor.$simple || o.constructor.name}.${m}`); return null;
};

// ---- texto
const POSIX = { Alnum: 'a-zA-Z0-9', Punct: '!-\\/:-@\\[-`{-~', IsAlphabetic: '\\p{L}', Cntrl: '\\x00-\\x1f\\x7f', Alpha: 'a-zA-Z', Digit: '0-9', IsDigit: '\\p{Nd}', InCombiningDiacriticalMarks: '\\u0300-\\u036f' };
const jre = r => {
  let f = 'gu';
  r = r.replace(/^\(\?([a-zA-Z]+)\)/, (_, k) => { if (k.includes('i')) f += 'i'; if (k.includes('s')) f += 's'; return ''; });
  // Clases POSIX dentro y fuera de corchetes, cuantificadores posesivos y escapes que JS no admite con /u.
  let inside = false, out = '';
  for (let i = 0; i < r.length; i++) {
    const p = /^\\p\{(\w+)\}/.exec(r.slice(i));
    if (p && POSIX[p[1]]) { out += inside ? POSIX[p[1]] : `[${POSIX[p[1]]}]`; i += p[0].length - 1; continue; }
    if (r[i] === '\\') { const c = r[++i]; out += /[a-zA-Z0-9^$\\.*+?()[\]{}|\/]/.test(c) || inside && c === '-' ? '\\' + c : c; continue; }
    if (r[i] === '[') inside = true; if (r[i] === ']') inside = false;
    if (r[i] === '+' && /[*+?}]/.test(r[i - 1] || '') && r[i - 2] !== '\\' && !inside) continue;
    out += r[i];
  }
  try { return new RegExp(out, f); } catch (e) { missing.add('regex ' + r); return /$^/g; }
};
const REC = {}; const re = r => { const x = REC[r] ||= jre(r); x.lastIndex = 0; return x; };
const once = (r, wrap) => new RegExp(wrap ? `^(?:${re(r).source})$` : re(r).source, re(r).flags.replace('g', ''));
const fmt = (f, a) => { let n = 0; return f.replace(/%(\d+\$)?([-0,+ #]*)(\d+)?(?:\.(\d+))?([a-zA-Z%])/g, (_, ix, fl, w, p, c) => {
  if (c === '%') return '%'; if (c === 'n') return '\n';
  const v = a[ix ? parseInt(ix) - 1 : n++];
  let s = c === 'd' ? (fl.includes(',') ? Number(v).toLocaleString('en-US') : String(v)) : c === 'f' ? Number(v).toFixed(p ?? 6) : c === 'x' || c === 'X' ? (v < 0 ? v >>> 0 : v).toString(16) : $str(v);
  if (c === 'X') s = s.toUpperCase();
  return !w ? s : fl.includes('-') ? s.padEnd(w) : s.padStart(w, fl.includes('0') ? '0' : ' ');
}); };
const $S = {
  length: s => s.length, isEmpty: s => !s.length, isBlank: s => !s.trim(), charAt: (s, i) => i < 0 || i >= s.length ? boom('IndexOutOfBoundsException', 'index ' + i) : s.charCodeAt(i),
  codePointAt: (s, i) => s.codePointAt(i), equals: (s, o) => s === o, equalsIgnoreCase: (s, o) => o != null && s.toLowerCase() === o.toLowerCase(), contains: (s, o) => s.includes($str(o)),
  indexOf: (s, x, f) => s.indexOf($chr(x), f), lastIndexOf: (s, x, f) => f === undefined ? s.lastIndexOf($chr(x)) : s.lastIndexOf($chr(x), f), startsWith: (s, x, f) => s.startsWith(x, f), endsWith: (s, x) => s.endsWith(x),
  substring: (s, a, b = s.length) => a < 0 || b > s.length || a > b ? boom('IndexOutOfBoundsException', `begin ${a}, end ${b}, length ${s.length}`) : s.slice(a, b),
  subSequence: (s, a, b) => s.slice(a, b), trim: s => s.trim(), strip: s => s.trim(), stripTrailing: s => s.trimEnd(), stripLeading: s => s.trimStart(), toLowerCase: s => s.toLowerCase(), toUpperCase: s => s.toUpperCase(),
  replace: (s, a, b) => s.split($chr(a)).join($chr(b)), replaceAll: (s, r, x) => s.replace(re(r), x), replaceFirst: (s, r, x) => s.replace(once(r), x), matches: (s, r) => once(r, true).test(s),
  split: (s, r, l = 0) => { const x = re(r), o = []; let p = 0, m; while ((l <= 0 || o.length < l - 1) && (m = x.exec(s))) { if (!m[0]) { x.lastIndex++; if (m.index > p) { o.push(s.slice(p, m.index)); p = m.index; } continue; } o.push(s.slice(p, m.index)); p = m.index + m[0].length; } o.push(s.slice(p)); if (l === 0) while (o.length > 1 && o.at(-1) === '') o.pop(); return o; },
  concat: (s, x) => s + x, repeat: (s, n) => n < 0 ? boom('IllegalArgumentException', 'count is negative') : s.repeat(n), formatted: (s, ...a) => fmt(s, a), hashCode: hash, toString: s => s, intern: s => s,
  compareTo: (s, o) => { const n = Math.min(s.length, o.length); for (let i = 0; i < n; i++) if (s[i] !== o[i]) return s.charCodeAt(i) - o.charCodeAt(i); return s.length - o.length; },
  compareToIgnoreCase: (s, o) => $S.compareTo(s.toLowerCase(), o.toLowerCase()), toCharArray: s => Array.from({ length: s.length }, (_, i) => s.charCodeAt(i)), getBytes: s => [...Buffer.from(s)].map(b => b << 24 >> 24),
  lines: s => new Stream(s.split(/\r?\n/)), chars: s => new Stream($S.toCharArray(s)), codePoints: s => new Stream([...s].map(c => c.codePointAt(0))), getClass: () => $class(JString)
};

// ---- colecciones
class Coll extends JObject {
  size() { return this.list().length; } isEmpty() { return !this.size(); } contains(x) { return this.list().some(y => eq(x, y)); } containsAll(c) { return $it(c).every(x => this.contains(x)); }
  stream() { return new Stream(this.list().slice()); } forEach(f) { this.list().slice().forEach(x => call(f, x)); } toArray() { return this.list().slice(); }
  iterator() { const l = this.list().slice(), me = this; let i = 0; return obj({ hasNext: () => i < l.length, next: () => l[i++], remove: () => { const n = me.list().indexOf(l[i - 1]); me instanceof List ? me.a.splice(n, 1) : me.remove(l[i - 1]); } }); }
  addAll(c, d) { if (d) { this.a.splice(c, 0, ...$it(d)); return true; } let r = false; for (const x of $it(c)) r = this.add(x) !== false || r; return r; }
  removeIf(f) { const n = this.size(); this.put_(this.list().filter(x => !call(f, x))); return n !== this.size(); } retainAll(c) { return this.removeIf(x => !c.contains(x)); } removeAll(c) { return this.removeIf(x => c.contains(x)); }
  toString() { return '[' + this.list().map($str).join(', ') + ']'; } equals(o) { return o instanceof Coll && key(this) === key(o); } hashCode() { return hash(key(this)); }
}
class List extends Coll {
  $c(x) { this.a = x != null && typeof x === 'object' ? $it(x) : []; } list() { return this.a; } put_(l) { this.a.splice(0, this.a.length, ...l); }
  static w(a, im) { const l = new List(); l.a = a; l.im = im; return l; } static of(...x) { return List.w(x.length === 1 && Array.isArray(x[0]) ? x[0].slice() : x, true); } static copyOf(c) { return List.w($it(c), true); }
  mut() { if (this.im) boom('UnsupportedOperationException', 'lista inmutable'); }
  get(i) { return this.a[$ix(this.a, i)]; } set(i, x) { this.mut(); const o = this.get(i); this.a[i] = x; return o; }
  add(i, x) { this.mut(); if (arguments.length === 2) this.a.splice(i, 0, x); else this.a.push(i); return true; }
  remove(x) { this.mut(); if (x === undefined) return this.removeFirst(); if (typeof x === 'number') return this.a.splice($ix(this.a, x), 1)[0]; const i = this.indexOf(x); if (i >= 0) this.a.splice(i, 1); return i >= 0; }
  clear() { this.mut(); this.a.length = 0; } indexOf(x) { return this.a.findIndex(y => eq(x, y)); } lastIndexOf(x) { return this.a.findLastIndex(y => eq(x, y)); }
  subList(a, b) { return a < 0 || b > this.a.length || a > b ? boom('IndexOutOfBoundsException', `subList ${a} ${b} de ${this.a.length}`) : List.w(this.a.slice(a, b)); } sort(c) { this.mut(); this.a.sort(c ? (x, y) => call(c, x, y) : cmp); }
  removeFirst() { return this.a.length ? this.a.shift() : boom('NoSuchElementException', ''); } removeLast() { return this.a.length ? this.a.pop() : boom('NoSuchElementException', ''); } getFirst() { return this.get(0); } getLast() { return this.get(this.a.length - 1); }
  addFirst(x) { this.a.unshift(x); } addLast(x) { this.a.push(x); } push(x) { this.a.unshift(x); } pop() { return this.removeFirst(); } offer(x) { this.a.push(x); return true; }
  poll() { return this.a.shift() ?? null; } pollFirst() { return this.poll(); } pollLast() { return this.a.pop() ?? null; } peek() { return this.a[0] ?? null; } peekFirst() { return this.peek(); } peekLast() { return this.a.at(-1) ?? null; }
}
class JSet extends Coll {
  $c(x) { this.m = new Map(); if (x instanceof Coll) $it(x).forEach(y => this.add(y)); } list() { return [...this.m.values()]; } put_(l) { this.m.clear(); l.forEach(x => this.add(x)); }
  static w(l, im) { const s = make(JSet); l.forEach(x => s.add(x)); s.im = im; return s; } static of(...a) { return JSet.w(a, true); } static copyOf(c) { return JSet.w($it(c), true); } static noneOf() { return make(JSet); } static allOf(c) { return JSet.w(c.k.values()); }
  add(x) { if (this.im) boom('UnsupportedOperationException', 'conjunto inmutable'); const k = key(x); if (this.m.has(k)) return false; this.m.set(k, x); return true; } remove(x) { return this.m.delete(key(x)); } contains(x) { return this.m.has(key(x)); } clear() { this.m.clear(); }
}
class TreeSet extends JSet { $c(x) { if (typeof x === 'function') { this.c = x; x = null; } super.$c(x); } list() { return super.list().sort(this.c || cmp); } }
class Entry extends JObject { $c(k, v) { this.k = k; this.v = v; } getKey() { return this.k; } getValue() { return this.v; } toString() { return $str(this.k) + '=' + $str(this.v); } static comparingByKey() { return (a, b) => cmp(a.k, b.k); } static comparingByValue() { return (a, b) => cmp(a.v, b.v); } }
class JMap extends JObject {
  $c(x) { this.m = new Map(); if (x instanceof JMap) this.putAll(x); }
  put(k, v) { if (this.im) boom('UnsupportedOperationException', 'mapa inmutable'); const q = key(k), o = this.m.get(q); this.m.set(q, make(Entry, k, v)); return o ? o.v : null; }
  static of(...a) { const m = make(this); for (let i = 0; i < a.length; i += 2) m.put(a[i], a[i + 1]); m.im = true; return m; } static entry(k, v) { return make(Entry, k, v); } static ofEntries(...e) { return JMap.of(...e.flatMap(x => [x.k, x.v])); } static copyOf(x) { const m = make(JMap, x); m.im = true; return m; }
  get(k) { return this.m.get(key(k))?.v ?? null; } getOrDefault(k, d) { const e = this.m.get(key(k)); return e ? e.v : d; } containsKey(k) { return this.m.has(key(k)); } remove(k) { const v = this.get(k); this.m.delete(key(k)); return v; }
  putIfAbsent(k, v) { const o = this.get(k); if (o == null) this.put(k, v); return o; } computeIfAbsent(k, f) { let v = this.get(k); if (v == null) { v = call(f, k); if (v != null) this.put(k, v); } return v; } merge(k, v, f) { const o = this.get(k), r = o == null ? v : call(f, o, v); this.put(k, r); return r; }
  clone() { const m = make(this.constructor); m.putAll(this); return m; } size() { return this.m.size; } isEmpty() { return !this.m.size; } clear() { this.m.clear(); } putAll(x) { x.m.forEach(e => this.put(e.k, e.v)); } all() { const l = [...this.m.values()]; return this.constructor.$sorted ? l.sort((a, b) => cmp(a.k, b.k)) : l; }
  entrySet() { return List.w(this.all()); } keySet() { return JSet.w(this.all().map(e => e.k)); } values() { return List.w(this.all().map(e => e.v)); } forEach(f) { this.all().forEach(e => call(f, e.k, e.v)); } toString() { return '{' + this.all().map($str).join(', ') + '}'; }
}
class SortedMap extends JMap { $c(x) { super.$c(x); } } SortedMap.$sorted = true;
class Stream extends JObject {
  constructor(a = []) { super(); this.a = a; } list() { return this.a; } static of(...a) { return new Stream(a); } static concat(a, b) { return new Stream([...a.a, ...b.a]); } static range(a, b) { return new Stream(Array.from({ length: Math.max(0, b - a) }, (_, i) => a + i)); }
  filter(f) { return new Stream(this.a.filter(x => call(f, x))); } map(f) { return new Stream(this.a.map(x => call(f, x))); } mapToObj(f) { return this.map(f); } mapToInt(f) { return this.map(f); } mapToLong(f) { return this.map(f); } mapToDouble(f) { return this.map(f); } boxed() { return this; } flatMap(f) { return new Stream(this.a.flatMap(x => call(f, x).a)); }
  sorted(c) { return new Stream(this.a.slice().sort(c ? (x, y) => call(c, x, y) : cmp)); } limit(n) { return new Stream(this.a.slice(0, n)); } skip(n) { return new Stream(this.a.slice(n)); } distinct() { return new Stream(JSet.w(this.a).list()); } forEach(f) { this.a.forEach(x => call(f, x)); }
  toList() { return List.w(this.a.slice(), true); } toArray() { return this.a.slice(); } collect(c) { return c(this.a); } count() { return this.a.length; } sum() { return this.a.reduce((x, y) => x + y, 0); } anyMatch(f) { return this.a.some(x => call(f, x)); } allMatch(f) { return this.a.every(x => call(f, x)); } noneMatch(f) { return !this.anyMatch(f); }
  findFirst() { return Optional.of(this.a[0]); } findAny() { return Optional.of(this.a[0]); } max(c) { return Optional.of(this.a.slice().sort(c || cmp).at(-1)); } min(c) { return Optional.of(this.a.slice().sort(c || cmp)[0]); } reduce(i, f) { return this.a.reduce((x, y) => call(f, x, y), i); } close() {}
}
class Optional extends JObject {
  static of(v) { const o = new Optional(); o.v = v ?? null; return o; } static ofNullable(v) { return Optional.of(v); } static empty() { return Optional.of(null); } isPresent() { return this.v != null; } isEmpty() { return this.v == null; } get() { return this.v; } getAsInt() { return this.v; } getAsLong() { return this.v; }
  orElse(d) { return this.v ?? d; } orElseGet(f) { return this.v ?? call(f); } orElseThrow(f) { if (this.v == null) throw f ? call(f) : make(EX.NoSuchElementException, ''); return this.v; } map(f) { return Optional.of(this.v == null ? null : call(f, this.v)); } flatMap(f) { return this.v == null ? this : call(f, this.v); } filter(f) { return this.v != null && call(f, this.v) ? this : Optional.empty(); } ifPresent(f) { if (this.v != null) call(f, this.v); }
}
const Collectors = {
  toList: () => a => List.w(a.slice()), toSet: () => a => JSet.w(a), joining: (s = '', p = '', q = '') => a => p + a.map($str).join(s) + q, collectingAndThen: (c, f) => a => call(f, c(a)), counting: () => a => a.length,
  toMap: (k, v) => a => { const r = make(JMap); a.forEach(x => r.put(call(k, x), call(v, x))); return r; },
  groupingBy: (k, m, c) => a => { c ||= m || Collectors.toList(); const g = new Map(); a.forEach(x => { const q = call(k, x), h = key(q); if (!g.has(h)) g.set(h, [q, []]); g.get(h)[1].push(x); }); const r = make(JMap); g.forEach(([q, l]) => r.put(q, c(l))); return r; }
};
class StringBuilder extends JObject {
  $c(s) { this.s = typeof s === 'string' ? s : ''; } append(x, a, b) { this.s += b !== undefined ? $str(x).slice(a, b) : Array.isArray(x) ? $chrs(x) : $str(x); return this; } toString() { return this.s; } length() { return this.s.length; } isEmpty() { return !this.s; } charAt(i) { return this.s.charCodeAt(i); }
  setLength(n) { this.s = this.s.slice(0, n); } insert(i, x) { this.s = this.s.slice(0, i) + $str(x) + this.s.slice(i); return this; } deleteCharAt(i) { this.s = this.s.slice(0, i) + this.s.slice(i + 1); return this; } appendCodePoint(c) { this.s += String.fromCodePoint(c); return this; } indexOf(x) { return this.s.indexOf(x); }
}

// ---- archivos: sobre el disco real, dentro de cfg.config
class Path extends JObject {
  static at(p) { const o = new Path(); o.p = p; return o; } static of(a, ...b) { return Path.at(np.join(a, ...b)); } toString() { return this.p; } resolve(x) { x = $str(x); return Path.at(np.isAbsolute(x) ? x : np.join(this.p, x)); } resolveSibling(x) { return Path.at(np.join(np.dirname(this.p), $str(x))); }
  getFileName() { return Path.at(np.basename(this.p)); } getParent() { const d = np.dirname(this.p); return d === this.p || d === '.' ? null : Path.at(d); } toAbsolutePath() { return Path.at(np.resolve(this.p)); } normalize() { return Path.at(np.normalize(this.p)); } toRealPath() { return Path.at(fs.realpathSync(this.p)); }
  equals(o) { return o instanceof Path && o.p === this.p; } startsWith(x) { return (this.p + '/').startsWith($str(x) + '/'); } toFile() { return this; } relativize(o) { return Path.at(np.relative(this.p, o.p)); } isAbsolute() { return np.isAbsolute(this.p); } compareTo(o) { return cmp(this.p, o.p); } hashCode() { return hash(this.p); }
}
class FileTime extends JObject { static fromMillis(n) { const t = new FileTime(); t.n = Math.trunc(n); return t; } toMillis() { return this.n; } equals(o) { return !!o && o.n === this.n; } compareTo(o) { return this.n - o.n; } }
const bytes = a => Buffer.from(a.map(b => b & 255)), signed = b => [...b].map(x => x << 24 >> 24);
const input = b => obj({ p: 0, text: () => b.toString(), available: () => b.length, close() {}, read(a, o = 0, n = a?.length) { if (!a) return this.p < b.length ? b[this.p++] : -1; if (this.p >= b.length) return -1; let i = 0; for (; i < n && this.p < b.length; i++) a[o + i] = b[this.p++] << 24 >> 24; return i; },
  readNBytes(a, o, n) { if (typeof a === 'number') { const r = signed(b.subarray(this.p, this.p + a)); this.p += r.length; return r; } return Math.max(0, this.read(a, o, n)); }, readAllBytes() { const r = signed(b.subarray(this.p)); this.p = b.length; return r; }, skipNBytes(n) { this.p += n; } });
const stat = p => fs.existsSync(p.p) ? fs.statSync(p.p) : null;
const Files = {
  exists: p => !!stat(p), notExists: p => !stat(p), isRegularFile: p => !!stat(p)?.isFile(), isDirectory: p => !!stat(p)?.isDirectory(), isSymbolicLink: () => false, isReadable: p => !!stat(p), isExecutable: p => !!stat(p), size: p => fs.statSync(p.p).size, getLastModifiedTime: p => FileTime.fromMillis(fs.statSync(p.p).mtimeMs),
  readString: p => fs.readFileSync(p.p, 'utf8'), readAllBytes: p => signed(fs.readFileSync(p.p)), writeString: (p, s) => { fs.writeFileSync(p.p, s); return p; }, write: (p, b) => { fs.writeFileSync(p.p, bytes(b)); return p; }, createDirectories: p => { fs.mkdirSync(p.p, { recursive: true }); return p; }, createFile: p => { fs.writeFileSync(p.p, ''); return p; },
  delete: p => (fs.statSync(p.p).isDirectory() ? fs.rmdirSync(p.p) : fs.unlinkSync(p.p)), deleteIfExists: p => { const e = !!stat(p); fs.rmSync(p.p, { force: true, recursive: true }); return e; }, copy: (a, b) => { if (a instanceof Path) fs.copyFileSync(a.p, b.p); return b; }, move: (a, b) => { fs.renameSync(a.p, b.p); return b; }, createLink: (l, e) => { fs.linkSync(e.p, l.p); return l; },
  createTempFile: (d, a, b) => { if (!(d instanceof Path)) { b = a; a = d; d = Path.at(require('os').tmpdir()); }  const p = Path.at(np.join(d.p, a + (++JObject.n) + (b || '.tmp'))); fs.writeFileSync(p.p, ''); return p; }, createDirectory: p => { fs.mkdirSync(p.p); return p; }, createTempDirectory: (d, a) => { if (a === undefined || Array.isArray(a)) return Path.at(fs.mkdtempSync(np.join(require('os').tmpdir(), String(d))));  const p = Path.at(np.join(d.p, a + (++JObject.n))); fs.mkdirSync(p.p); return p; }, isSameFile: (a, b) => fs.statSync(a.p).ino === fs.statSync(b.p).ino, list: p => new Stream(fs.readdirSync(p.p).sort().map(n => p.resolve(n))), walk: p => new Stream([p]), setPosixFilePermissions: p => p,
  readAttributes: p => { const s = fs.statSync(p.p); return obj({ size: () => s.size, lastModifiedTime: () => FileTime.fromMillis(s.mtimeMs), creationTime: () => FileTime.fromMillis(s.birthtimeMs), isRegularFile: () => s.isFile(), isDirectory: () => s.isDirectory(), isSymbolicLink: () => false, isOther: () => false, fileKey: () => 'k' + s.ino }); },
  newInputStream: p => input(fs.readFileSync(p.p)), newOutputStream: p => { fs.writeFileSync(p.p, ''); return obj({ write(b, o = 0, n = b.length) { fs.appendFileSync(p.p, typeof b === 'string' ? b : typeof b === 'number' ? Buffer.from([b & 255]) : bytes(b.slice(o, o + n))); }, flush() {}, close() {} }); }
};
class Properties extends JMap {
  $c() { super.$c(); } getProperty(k, d) { return this.get(k) ?? d ?? null; } setProperty(k, v) { return this.put(k, v); } stringPropertyNames() { return this.keySet(); }
  load(i) { const un = s => s.replace(/\\u([0-9a-fA-F]{4})/g, (_, h) => String.fromCharCode(parseInt(h, 16))).replace(/\\(.)/g, '$1'); for (const l of i.text().split(/\r?\n/)) { const m = /^\s*([^#!=:\s](?:\\.|[^=:\\])*?)\s*[=:]\s*(.*)$/.exec(l); if (m) this.put(un(m[1]), un(m[2])); } }
  store(o) { o.write([...this.m.values()].map(e => `${e.k}=${String(e.v).replace(/\\/g, '\\\\')}`).join('\n') + '\n'); }
}
class URI_ extends JObject {
  $c(s) { this.s = s; try { this.u = /^[a-z][\w+.-]*:/i.test(s) ? new URL(s) : null; } catch { boom('IllegalArgumentException', s); } } static create(s) { return make(URI_, s); } toString() { return this.s; } normalize() { return this; } getScheme() { return this.u ? this.u.protocol.slice(0, -1) : null; } getHost() { return this.u?.hostname || null; } getPath() { return this.u ? this.u.pathname : this.s; } getRawPath() { return this.getPath(); }
  getRawQuery() { return this.u?.search ? this.u.search.slice(1) : null; } getRawFragment() { return this.u?.hash ? this.u.hash.slice(1) : null; } getRawUserInfo() { return this.u?.username || null; } getPort() { return this.u?.port ? +this.u.port : -1; }
}

// ---- concurrencia: nada corre en segundo plano, se anota en `idle`
class Thread_ extends JObject { $c(r, n) { this.r = typeof r === 'string' ? null : r; this.n = typeof r === 'string' ? r : n; } start() { idle.push(this); } setDaemon() {} interrupt() {} isAlive() { return false; } join() {} setName(n) { this.n = n; } getName() { return this.n || 'main'; } isInterrupted() { return false; } setUncaughtExceptionHandler() {} run() { if (this.r) call(this.r); } static currentThread() { return Thread_.cur ||= make(Thread_, null, 'Render thread'); } static sleep() {} static interrupted() { return false; } }
class Future extends JObject { isDone() { return false; } get() { return null; } cancel() { return true; } thenAccept() { return this; } whenComplete() { return this; } }
const atom = z => class extends JObject { $c(v = z) { this.v = v; } get() { return this.v; } set(v) { this.v = v; } getAndSet(v) { const o = this.v; this.v = v; return o; } compareAndSet(a, b) { if (this.v !== a) return false; this.v = b; return true; } incrementAndGet() { return ++this.v; } getAndIncrement() { return this.v++; } addAndGet(n) { return this.v += n; } };
const pool = () => obj({ submit: r => { idle.push(r); return new Future(); }, execute: r => { idle.push(r); }, shutdown() {}, shutdownNow: () => List.of(), isShutdown: () => false, awaitTermination: () => true });

// ---- clases y despacho
const CL = new Map();
const $class = C => { if (!CL.has(C)) { const n = () => C.$name || C.$java || C.$simple || C.name; const k = obj({ k: C, getName: n, getSimpleName: () => C.$simple || C.name, isInstance: o => $ist(o, C), getClassLoader: () => k, getResource: () => null, toString: () => 'class ' + n(), getResourceAsStream: p => { const f = np.join(cfg.resources, p.replace(/^\//, '')); return fs.existsSync(f) ? input(fs.readFileSync(f)) : null; } }); CL.set(C, k); } return CL.get(C); };
const $def = (C, name, kind, ifs, libs, consts) => {
  Object.assign(C, { $name: name, $simple: name.split(/[.$]/).pop(), $kind: kind, $ifs: ifs, $libs: new Set(libs) });
  for (const i of ifs) for (let k = i; k && k !== JObject && k.prototype; k = Object.getPrototypeOf(k)) for (const m of Object.getOwnPropertyNames(k.prototype)) if (!m.startsWith('$') && m !== 'constructor' && !(m in C.prototype)) C.prototype[m] = k.prototype[m];
  if (kind === 'enum') { C.values = () => consts.map(n => C['_' + n]); C.valueOf = n => consts.includes(n) ? C['_' + n] : boom('IllegalArgumentException', `No enum constant ${name}.${n}`); }
  return C;
};
const done = new Set();
const boot = C => { if (!C || done.has(C) || !Object.hasOwn(C, '$si')) return C; done.add(C); boot(Object.getPrototypeOf(C)); C.$si(); return C; };
const R = new Proxy({}, { get: (_, n) => D[n] ? boot(D[n]) : (() => { throw new Error('sin clase ' + String(n)); })() });
const $new = (C, a, o) => { if (C === $J_.String) return typeof a[0] === 'string' ? a[0] : !a.length ? '' : typeof a[1] === 'number' ? bytes(a[0].slice(a[1], a[1] + a[2])).toString() : bytes(a[0]).toString(); boot(C); const x = new C(); if (o) x.$o = o; x.$c(...a); return x; };
const $enum = (C, n, i, a) => { const x = new C(); x.$name = n; x.$ord = i; x.$c(...a); return x; };
const $ref = (C, m) => (...a) => typeof C[m] === 'function' && (C !== JString || m === 'valueOf' || m === 'format') ? C[m](...a) : $inv(a[0], m, a.slice(1));
const TAGS = { Comparable: o => o instanceof Path || o instanceof JEnum, CharSequence: () => false };
const PRIM = { string: ['String', 'CharSequence', 'Object', 'Comparable'], number: ['Integer', 'Number', 'Object', 'Long', 'Double', 'Float'], boolean: ['Boolean', 'Object'] };
const isT = (o, t) => {
  if (o == null) return false; if (PRIM[typeof o]) return PRIM[typeof o].includes(t); if (t === 'Object') return true;
  for (let k = o.constructor; k; k = Object.getPrototypeOf(k)) if (Object.hasOwn(k, '$libs') && k.$libs.has(t)) return true;
  if (TAGS[t]?.(o)) return true; const c = $J_[t]; return typeof c === 'function' && !!c.prototype && o instanceof c;
};
const $ist = (o, C) => { if (typeof C === 'string') return isT(o, C); if (o == null || typeof o !== 'object') return false; if (o instanceof C) return true; const has = i => i === C || (i.$ifs || []).some(has); for (let k = o.constructor; k; k = Object.getPrototypeOf(k)) if (Object.hasOwn(k, '$ifs') && k.$ifs.some(has)) return true; return false; };
const NUMT = ['int', 'long', 'float', 'double', 'char', 'short', 'byte'], NOTREF = [...NUMT, 'boolean', 'String', 'Array'];
const score = (x, y) => {
  if (x == null) return NUMT.includes(y) || y === 'boolean' ? -1 : 1;
  if (typeof x === 'number') return NUMT.includes(y) ? (Number.isInteger(x) === ['int', 'long', 'char'].includes(y) ? 3 : 2) : PRIM.number.includes(y) || y === 'T' ? 1 : -1;
  if (typeof x === 'boolean') return y === 'boolean' || y === 'Boolean' ? 3 : -1; if (typeof x === 'string') return y === 'String' ? 3 : ['CharSequence', 'Object', 'T'].includes(y) ? 1 : -1;
  if (Array.isArray(x)) return y === 'Array' ? 3 : -1; if (NOTREF.includes(y)) return -1; if (typeof x === 'function') return 2; if (y[0] === '@') return $ist(x, D[y.slice(1)]) ? 3 : -1; return isT(x, y) ? 3 : 0;
};
const $ov = (sigs, a) => { let best = -1, bs = -1; sigs.forEach(([t, va], i) => { if (va ? a.length < t.length - 1 : a.length !== t.length) return; let s = va ? 0 : 1; for (let j = 0; j < (va ? t.length - 1 : t.length); j++) { const v = score(a[j], t[j]); if (v < 0) return; s += v; } if (s > bs) { bs = s; best = i; } }); return best; };

// ---- tabla de nombres
class JString {} Object.assign(JString, { valueOf: x => Array.isArray(x) ? $chrs(x) : $str(x), format: (f, ...a) => typeof f === 'string' ? fmt(f, a) : fmt(a[0], a.slice(1)), join: (s, ...a) => (a.length === 1 && typeof a[0] !== 'string' ? $it(a[0]) : a).map($str).join(s), _CASE_INSENSITIVE_ORDER: (a, b) => $S.compareToIgnoreCase(a, b) });
const parseI = s => s == null || !/^[-+]?\d+$/.test(s) ? boom('NumberFormatException', `For input string: "${s}"`) : parseInt(s, 10);
const parseD = s => s == null || !String(s).trim() || Number.isNaN(Number(s)) ? boom('NumberFormatException', s) : Number(s);
const Numc = (max, min) => ({ _MAX_VALUE: max, _MIN_VALUE: min, parseInt: (s, r) => r ? parseInt(s, r) : parseI(s), parseLong: parseI, valueOf: v => typeof v === 'string' ? parseI(v) : v, compare: (a, b) => cmp(a, b), toString: String, toHexString: v => (v >>> 0).toString(16), signum: Math.sign, sum: (a, b) => a + b, max: Math.max, min: Math.min, hashCode: v => v | 0, isFinite: Number.isFinite, isNaN: Number.isNaN, parseDouble: parseD, parseFloat: parseD });
class Matcher extends JObject { constructor(r, s) { super(); this.r = new RegExp(r.source, r.flags); this.s = s; } find() { return (this.g = this.r.exec(this.s)) != null; } matches() { this.g = new RegExp(`^(?:${this.r.source})$`, this.r.flags.replace('g', '')).exec(this.s); return !!this.g; } group(n = 0) { return this.g[n] ?? null; } start() { return this.g.index; } end() { return this.g.index + this.g[0].length; } replaceAll(x) { return this.s.replace(this.r, x); } }
const Pat = r => obj({ matcher: s => new Matcher(r, s), split: s => $S.split(s, r.source), pattern: () => r.source });
const enumish = new Proxy({}, { get: (t, k) => t[k] ||= Object.assign(new JEnum(), { $name: String(k).replace(/^_/, ''), $ord: 0 }) });
const JMath = { _PI: Math.PI, signum: Math.sign, max: (a, b) => a > b ? a : b, min: (a, b) => a < b ? a : b, round: v => v !== v ? 0 : Math.floor(v + .5) + 0, floorMod: (a, b) => ($imod(a, b) + b) % b + 0, floorDiv: (a, b) => b ? Math.floor(a / b) : $idiv(a, b), multiplyExact: (a, b) => a * b, addExact: (a, b) => a + b, toIntExact: v => v, random: () => .5 };
for (const k of ['abs', 'ceil', 'floor', 'sin', 'cos', 'exp', 'log', 'log10', 'pow', 'sqrt', 'atan2', 'hypot']) JMath[k] = Math[k];
const comparing = (f, c) => (a, b) => c ? call(c, call(f, a), call(f, b)) : cmp(call(f, a), call(f, b));
const is = r => c => r.test(typeof c === 'number' ? String.fromCodePoint(c) : c), cp = c => $chr(c).codePointAt(0);
class Reader extends JObject { $c(i) { this.i = i; } text() { return this.i.text(); } readLine() { this.l ||= this.text().replace(/\r?\n$/, '').split(/\r?\n/); return this.l.shift() ?? null; } lines() { return new Stream(this.text().split(/\r?\n/)); } close() {} }
class Big extends JObject { $c(s) { this.b = BigInt(s); } static valueOf(n) { return Big.w(BigInt(n)); } static w(b) { const x = new Big(); x.b = b; return x; } signum() { return this.b > 0n ? 1 : this.b < 0n ? -1 : 0; } compareTo(o) { return this.b < o.b ? -1 : this.b > o.b ? 1 : 0; } divideAndRemainder(o) { return [Big.w(this.b / o.b), Big.w(this.b % o.b)]; } divide(o) { return Big.w(this.b / o.b); } multiply(o) { return Big.w(this.b * o.b); } add(o) { return Big.w(this.b + o.b); } mod(o) { return Big.w(this.b % o.b); } pow(n) { return Big.w(this.b ** BigInt(n)); } intValue() { return Number(this.b); } longValue() { return Number(this.b); } toString() { return String(this.b); } equals(o) { return o instanceof Big && o.b === this.b; } } Big._ZERO = Big.w(0n); Big._ONE = Big.w(1n); Big._TEN = Big.w(10n);
class Text extends JObject { $c(b) { Object.assign(this, input(typeof b === 'string' ? Buffer.from(b) : bytes(b))); } }
const LOG = obj({ info() {}, debug() {}, warn(...a) { if (cfg.log) console.error('WARN', ...a.map($str)); }, error(...a) { console.error('ERROR', ...a.map($str)); } });
Object.assign($J_, EX, {
  Object: JObject, Enum: JEnum, Record: JRecord, Math: JMath, List, ArrayList: List, CopyOnWriteArrayList: List, ArrayDeque: List, LinkedList: List, Collection: Coll, Set: JSet, HashSet: JSet, LinkedHashSet: JSet, EnumSet: JSet, TreeSet, Map: JMap, HashMap: JMap, LinkedHashMap: JMap, ConcurrentHashMap: JMap, WeakHashMap: JMap, EnumMap: SortedMap, TreeMap: SortedMap, Entry, Stream, IntStream: Stream, Optional, Collectors, StringBuilder, BigInteger: Big,
  Path, Files, Properties, URI: URI_, FileTime, Thread: Thread_, AtomicBoolean: atom(false), AtomicInteger: atom(0), AtomicLong: atom(0), AtomicReference: atom(null), Executors: { newSingleThreadExecutor: pool, newFixedThreadPool: pool, newCachedThreadPool: pool }, TimeUnit: enumish, Duration: { ofSeconds: n => n * 1000, ofMinutes: n => n * 60000, ofMillis: n => n },
  Objects: { equals: eq, hash: (...a) => hash(a.map(key).join('|')), hashCode: v => v == null ? 0 : $inv(v, 'hashCode', []), nonNull: v => v != null, isNull: v => v == null, requireNonNull: v => v ?? boom('NullPointerException', ''), toString: (v, d) => v == null ? d ?? 'null' : $str(v) },
  Collections: { shuffle() {}, swap: (l, a, b) => { [l.a[a], l.a[b]] = [l.a[b], l.a[a]]; }, unmodifiableMap: m => m, unmodifiableList: l => l, unmodifiableSet: l => l, emptyList: () => List.of(), reverse: l => { l.a.reverse(); }, newSetFromMap: () => make(JSet) },
  Arrays: { asList: (...a) => List.w(a.length === 1 && Array.isArray(a[0]) ? a[0] : a), stream: (a, x, y) => new Stream(a.slice(x, y)), copyOf: (a, n) => Array.from({ length: n }, (_, i) => i < a.length ? a[i] : typeof a[0] === 'number' ? 0 : null), copyOfRange: (a, x, y) => a.slice(x, y), fill: (a, b, c, d) => { d === undefined ? a.fill(b) : a.fill(d, b, c); }, equals: (a, b) => a.length === b.length && a.every((x, i) => eq(x, b[i])), sort: (a, c) => { a.sort(c || cmp); }, hashCode: a => hash(a.map(key).join()) },
  System: { _out: { println: v => console.log(String(v ?? '')), print() {} }, _err: { println: v => console.error(String(v ?? '')), print() {} }, currentTimeMillis: () => Math.trunc(clock.ms), nanoTime: () => Math.trunc((clock.ms - 1766400000000) * 1e6), getProperty: (k, d) => PROPS[k] ?? d ?? null, setProperty: (k, v) => { const o = PROPS[k] ?? null; PROPS[k] = String(v); if (k === 'siege.test.config') cfg.config = PROPS[k]; return o; }, clearProperty: k => { delete PROPS[k]; return null; }, getenv: () => null, arraycopy: (a, i, b, j, n) => { const t = a.slice(i, i + n); for (let k = 0; k < n; k++) b[j + k] = t[k]; } },
  String: JString, Integer: Numc(2147483647, -2147483648), Long: Numc(Number.MAX_SAFE_INTEGER, Number.MIN_SAFE_INTEGER), Double: Numc(Number.MAX_VALUE, Number.MIN_VALUE), Float: Numc(3.4e38, 1.4e-45), Short: Numc(32767, -32768), Boolean: { toString: String, parseBoolean: s => s != null && s.toLowerCase() === 'true', valueOf: v => v === true || v === 'true', compare: (a, b) => a - b, _TRUE: true, _FALSE: false },
  Character: { isDigit: is(/\p{Nd}/u), isLetter: is(/\p{L}/u), isLetterOrDigit: is(/[\p{L}\p{Nd}]/u), isWhitespace: is(/\s/u), isSpaceChar: is(/\p{Z}/u), isUpperCase: is(/\p{Lu}/u), isLowerCase: is(/\p{Ll}/u), isISOControl: is(/[\x00-\x1f\x7f-\x9f]/), isHighSurrogate: c => ($chr(c).charCodeAt(0) & 0xfc00) === 0xd800, isLowSurrogate: c => ($chr(c).charCodeAt(0) & 0xfc00) === 0xdc00, toLowerCase: c => cp($chr(c).toLowerCase()), toUpperCase: c => cp($chr(c).toUpperCase()), charCount: c => c > 65535 ? 2 : 1, getType: c => is(/\p{Mn}/u)(c) ? 6 : 1, _NON_SPACING_MARK: 6, _COMBINING_SPACING_MARK: 8, _ENCLOSING_MARK: 7, toString: $chr },
  Comparator: { comparing, comparingInt: comparing, comparingLong: comparing, comparingDouble: comparing, naturalOrder: () => cmp, reverseOrder: () => (a, b) => cmp(b, a) }, Function: { identity: () => x => x }, Pattern: { compile: (r, f = 0) => { const x = jre(r); return Pat(new RegExp(x.source, x.flags + (f & 32 && !x.flags.includes('s') ? 's' : '') + (f & 2 && !x.flags.includes('i') ? 'i' : ''))); }, _DOTALL: 32, _CASE_INSENSITIVE: 2 },
  Locale: { _ROOT: 0, _ENGLISH: 0, _US: 0 }, StandardCharsets: enumish, StandardCopyOption: enumish, StandardOpenOption: enumish, LinkOption: enumish, PosixFilePermission: enumish, Redirect: enumish, Form: { _NFD: 'NFD', _NFC: 'NFC', _NFKC: 'NFKC', _NFKD: 'NFKD' }, Normalizer: { normalize: (s, f) => s.normalize(f), isNormalized: (s, f) => s.normalize(f) === s }, URLDecoder: { decode: s => { try { return decodeURIComponent(s.replace(/\+/g, ' ')); } catch { return boom('IllegalArgumentException', s); } } }, URLEncoder: { encode: s => encodeURIComponent(s) },
  RandomAccessFile: class extends JObject { // solo lectura: basta para leer cabeceras y muestras WAV
    $c(p) { this.d = fs.openSync($str(p), 'r'); this.p = 0; } length() { return fs.fstatSync(this.d).size; } seek(p) { this.p = p; } getFilePointer() { return this.p; } close() { fs.closeSync(this.d); }
    readFully(b) { const t = Buffer.alloc(b.length), n = fs.readSync(this.d, t, 0, b.length, this.p); if (n < b.length) throw new Error('EOF'); this.p += n; for (let i = 0; i < n; i++) b[i] = t.readInt8(i); }
  },
  FileChannel: { open: () => obj({ force() {}, close() {} }) },
  UUID: { randomUUID: () => 'ab12cd34-0000-4000-8000-00000000' + (++JObject.n) }, BufferedReader: Reader, InputStreamReader: Reader, StringReader: Text, ByteArrayInputStream: Text, LogUtils: { getLogger: () => LOG }, LoggerFactory: { getLogger: () => LOG }, ThreadLocalRandom: { current: () => obj({ nextInt: () => 0, nextLong: () => 0, nextDouble: () => .5 }) }, ProcessBuilder: class extends JObject { redirectErrorStream() { return this; } redirectOutput() { return this; } redirectError() { return this; } directory() { return this; } start() { boom('IOException', 'sin procesos en la vista previa'); } }
});
for (const [k, C] of Object.entries($J_)) if (typeof C === 'function' && C.prototype && !Object.hasOwn(C, '$simple')) C.$simple = k;
// Lo que no existe aqui no falla en silencio: queda anotado.
const noop = n => { const C = class extends JObject { $c() { missing.add('new ' + n); } }; C.$simple = n; return new Proxy(C, { get: (t, k) => typeof k === 'symbol' || k in t ? t[k] : k[0] === '$' ? undefined : k[0] === '_' ? (missing.add(n + '.' + k), null) : (...a) => { missing.add(`${n}.${k}()`); return null; } }); };
const $J = new Proxy($J_, { get: (t, k) => k in t ? t[k] : t[k] = noop(k) });

module.exports = { D, R, $J, $J_, $S, $inv, $new, $def, $enum, $class, $ref, $ov, $ist, $wrap, $it, $ix, $arr, $sw, $str, $chr, $fs, $i, $l2i, $lop, $lmul, $add, $div, $idiv, $imod, JObject, Coll, List, Optional, Path, TAGS, enumish, obj, make, call, boom, fmt, input, missing, errors, idle, clock, cfg };
