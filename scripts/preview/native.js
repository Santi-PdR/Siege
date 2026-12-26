'use strict';
// Dobles de pantallas nativas de 1.20.1, para ver el membrete y la lamina de SIEGE
// alrededor de ellas. Medidas y textos escritos de memoria: orientan, no demuestran.
// `asks: false` = la pantalla no llama a renderBackground(), su fondo era la tierra de la lista.
module.exports = ({ mc, Component, make, Screen, AbstractSelectionList, EditBox, Button, Slider, VAN }) => {
  const S = 'net.minecraft.client.gui.screens.', out = {};
  Object.assign(VAN, { 'selectWorld.select': 'Jugar en el mundo seleccionado', 'selectWorld.create': 'Crear un mundo nuevo', 'selectWorld.edit': 'Editar', 'selectWorld.delete': 'Eliminar', 'selectWorld.recreate': 'Volver a crear', 'selectWorld.enterName': 'Nombre del mundo', 'controls.resetAll': 'Restablecer teclas', 'options.language.unicode': 'Fuente Unicode: NO', 'pack.openFolder': 'Abrir carpeta de paquetes', 'selectWorld.edit.resetIcon': 'Restablecer icono', 'selectWorld.edit.openFolder': 'Abrir carpeta del mundo', 'selectWorld.edit.backup': 'Hacer una copia', 'selectWorld.edit.backupFolder': 'Abrir carpeta de copias', 'selectWorld.edit.optimize': 'Optimizar mundo', 'selectWorld.edit.save': 'Guardar', 'addServer.add': 'Hecho', 'addServer.resourcePack': 'Paquete del servidor: Preguntar', 'gui.toMenu': 'Volver a la lista de servidores' });
  class Rows extends AbstractSelectionList {
    constructor(o) { super(); Object.assign(this, { x: 0, n: 5, scroll: 0, first: 4 }, o); }
    getTop() { return this.t; } getBottom() { return this.b; } getLeft() { return this.x; } getRight() { return this.x + this.w; }
    isMouseOver() { return false; } mouseClicked() { return false; } keyPressed() { return false; } setFocused() {} isFocused() { return false; }
    setRenderBackground(b) { this.dirt = b; } setRenderTopAndBottom(b) { this.bands = b; }
    render(g) {
      if (this.dirt !== false) g.fill(this.x, this.t, this.x + this.w, this.b, 0xff2a1e14);
      g.enableScissor(this.x, this.t, this.x + this.w, this.b);
      for (let i = 0; i < this.n; i++) this.row(g, i, this.t + this.first + i * this.h - (mc.nativeScroll || 0));
      g.disableScissor();
      const all = this.n * this.h + this.first, room = this.b - this.t;
      if (all > room) { const x = this.bar ?? this.x + this.w - 6; g.fill(x, this.t, x + 6, this.b, 0xff000000); g.fill(x, this.t, x + 6, this.t + Math.trunc(room * room / all), 0xffc0c0c0); }
    }
  }
  const text = (g, s, x, y, c = 0xffffff) => g.drawString(mc._font, s, x, y, c, true);
  const mid = (g, s, x, y, c = 0xffffff) => g.drawCenteredString(mc._font, s, x, y, c);
  const def = (name, pkg, title, ty, o) => {
    const C = class extends Screen {
      $c(p) { super.$c(Component.literal(title)); this.par = p; } onClose() { mc.setScreen(this.par); }
      init() { o.init(this, this._width >> 1, this._height); }
      btn(x, y, w, k) { return this.addRenderableWidget(make(Button, x, y, w, 20, Component.translatable(k), () => {})); }
      field(x, y, w, v) { const f = make(EditBox, mc._font, x, y, w, 20, Component.literal('')); f.max = 128; f.setValue(v || ''); return this.addRenderableWidget(f); }
      rows(r) { return this.addWidget(new Rows(r)); }
      render(g, x, y, p) { if (o.asks !== false) this.renderBackground(g); for (const k of this.kids.a) if (k instanceof Rows) k.render(g); mid(g, title, this._width >> 1, ty); o.draw?.(g, this._width >> 1, this._height, this); super.render(g, x, y, p); }
    };
    C.$simple = name; C.$java = S + pkg + name; out[name] = C;
  };
  const world = (g, i, y, x) => { g.fill(x, y, x + 32, y + 32, 0xff444444); text(g, i ? 'Mundo de prueba ' + (i + 1) : 'Puesto norte, registro largo de la tercera temporada', x + 35, y + 1); text(g, 'mundo-' + (i + 1) + ' (24/12/26 10:15)', x + 35, y + 12, 0x808080); text(g, 'Modo supervivencia, trucos, versión: 1.20.1', x + 35, y + 21, 0x808080); };
  def('SelectWorldScreen', 'worldselection.', 'Seleccionar mundo', 8, { asks: false, init(s, c, h) {
    s.field(c - 100, 22, 200); s.rows({ w: s._width, t: 48, b: h - 64, h: 36, n: mc.worlds ?? 6, bar: c + 144, row(g, i, y) { world(g, i, y, c - 133); } });
    s.btn(c - 154, h - 52, 150, 'selectWorld.select'); s.btn(c + 4, h - 52, 150, 'selectWorld.create'); ['selectWorld.edit', 'selectWorld.delete', 'selectWorld.recreate', 'gui.cancel'].forEach((k, i) => s.btn(c - 154 + i * 79, h - 28, 72, k)); if (!(mc.worlds ?? 6)) s.kids.a.filter(b => b instanceof Button).forEach((b, i) => { b._active = i === 1 || i === 5; });
  } });
  def('LanguageSelectScreen', '', 'Idioma', 16, { asks: false, init(s, c, h) { s.rows({ w: s._width, t: 32, b: h - 61, h: 18, n: 14, bar: c + 134, row(g, i, y) { mid(g, 'Idioma de prueba ' + (i + 1), c, y + 1); } }); s.btn(c - 155, h - 38, 150, 'options.language.unicode'); s.btn(c + 5, h - 38, 150, 'gui.done'); }, draw(g, c, h) { mid(g, '(Es posible que las traducciones no sean exactas)', c, h - 56, 0x808080); } });
  def('KeyBindsScreen', 'controls.', 'Asignación de teclas', 8, { init(s, c, h) { s.rows({ w: s._width + 45, t: 20, b: h - 32, h: 20, n: 14, bar: c + 159, row(g, i, y) { if (i % 6 === 0) mid(g, 'Movimiento', c, y + 6); else { text(g, 'Acción de prueba ' + i, c - 130, y + 4); g.fill(c + 15, y, c + 90, y + 18, 0xff555555); g.fill(c + 95, y, c + 145, y + 18, 0xff555555); } } }); s.btn(c - 155, h - 29, 150, 'controls.resetAll'); s.btn(c + 5, h - 29, 150, 'gui.done'); } });
  def('SoundOptionsScreen', '', 'Opciones de música y sonido', 20, { init(s, c, h) { s.rows({ w: s._width, t: 32, b: h - 32, h: 25, n: 9, bar: c + 124 + 32, row(g, i, y) { for (const x of [c - 155, c + 5]) { g.fill(x, y, x + 150, y + 20, 0xff555555); mid(g, 'Volumen: 100 %', x + 75, y + 6); } } }); s.btn(c - 100, h - 27, 200, 'gui.done'); } });
  // Video y Controles heredan de OptionsSubScreen: el juego escribe su titulo arriba y
  // pone una lista de mandos que empieza a 32. Video no lleva boton; Controles, si.
  def('VideoSettingsScreen', '', 'Ajustes gráficos', 8, { init(s, c, h) {
    s.rows({ w: s._width, t: 32, b: h - 32, h: 25, n: 13, bar: c + 124 + 32, row(g, i, y) {
      if (i === 12) { mid(g, 'Aviso: la distancia de dibujado puede afectar al rendimiento', c, y + 6, 0x808080); return; }
      for (const x of [c - 155, c + 5]) { g.fill(x, y + 2, x + 150, y + 22, 0xff2b2b2b); mid(g, i % 2 ? 'Calidad de gráficos: Fancy' : 'Distancia de dibujado: 12', x + 75, y + 8); }
    } });
  }, draw(g, c) { if (mc.videoWarning) mid(g, mc.videoWarning, c, 26, 0xff5555); } });
  def('ControlsScreen', 'controls.', 'Controles', 8, { init(s, c, h) {
    s.rows({ w: s._width, t: 32, b: h - 32, h: 25, n: 9, bar: c + 124 + 32, row(g, i, y) {
      for (const x of [c - 155, c + 5]) {
        if (i < 2) { mid(g, i ? 'Asignación de teclas…' : 'Ajustes del ratón…', x + 75, y + 6); continue; }
        g.fill(x, y + 2, x + 150, y + 22, 0xff2b2b2b); mid(g, 'Sensibilidad del ratón: 50 %', x + 75, y + 8);
      }
    } }); s.btn(c - 100, h - 27, 200, 'gui.done');
  } });
  def('PackSelectionScreen', 'packs.', 'Seleccionar paquetes de recursos', 8, { init(s, c, h) { for (const x of [c - 204, c + 4]) s.rows({ x, w: 200, t: 32, b: h - 51, h: 36, n: 3, first: 17, row(g, i, y) { if (!i) mid(g, x < c ? 'Disponibles' : 'Seleccionados', x + 100, this.t + 4); g.fill(x + 2, y, x + 34, y + 32, 0xff444444); text(g, 'Paquete ' + (i + 1), x + 38, y + 1); text(g, 'Descripción del paquete', x + 38, y + 12, 0x808080); } }); s.btn(c - 154, h - 48, 150, 'pack.openFolder'); s.btn(c + 4, h - 48, 150, 'gui.done'); }, draw(g, c) { mid(g, 'Arrastra archivos a esta ventana para añadir paquetes', c, 20, 0x808080); } });
  def('EditWorldScreen', 'worldselection.', 'Editar mundo', 15, { init(s, c, h) { const y = h >> 2; s.field(c - 100, 38, 200, 'Puesto norte'); ['resetIcon', 'openFolder', 'backup', 'backupFolder', 'optimize'].forEach((k, i) => s.btn(c - 100, y + 24 * i + 5, 200, 'selectWorld.edit.' + k)); s.btn(c - 100, y + 125, 98, 'selectWorld.edit.save'); s.btn(c + 2, y + 125, 98, 'gui.cancel'); }, draw(g, c) { text(g, 'Nombre del mundo', c - 100, 24, 0xa0a0a0); } });
  def('EditServerScreen', '', 'Editar información del servidor', 17, { init(s, c, h) { s.field(c - 100, 66, 200, 'Servidor de prueba'); s.field(c - 100, 106, 200, 'puesto.example.net'); const y = h >> 2; s.btn(c - 100, y + 72, 200, 'addServer.resourcePack'); s.btn(c - 100, y + 96 + 18, 200, 'addServer.add'); s.btn(c - 100, y + 120 + 18, 200, 'gui.cancel'); }, draw(g, c) { text(g, 'Nombre del servidor', c - 100, 53, 0xa0a0a0); text(g, 'Dirección del servidor', c - 100, 94, 0xa0a0a0); } });
  def('DisconnectedScreen', '', 'No se ha podido conectar con el servidor', -20, { init(s, c, h) { s.btn(c - 100, Math.min((h >> 1) + 27 + 9, h - 30), 200, 'gui.toMenu'); }, draw(g, c, h) { mid(g, 'No se ha podido conectar con el servidor', c, (h >> 1) - 27, 0xaaaaaa); mid(g, 'java.net.ConnectException: Connection refused', c, (h >> 1) - 9); mid(g, 'no further information', c, h >> 1); } });
  return out;
};
