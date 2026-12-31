// Lo que Bisel añade a la página donde se busca una guía: moverse con el mando y sacar solo el texto.
if (!window.bisel) window.bisel = (function () {
  var aqui = null, antes = '';
  function marcar(e) {
    if (aqui) aqui.style.outline = antes;
    aqui = e;
    if (e) { antes = e.style.outline; e.style.outline = '3px solid #1a73e8'; e.style.outlineOffset = '2px'; }
  }
  function caja(e) {
    var r = e.getBoundingClientRect();
    if (r.width < 6 || r.height < 6 || r.bottom <= 0 || r.top >= innerHeight || r.right <= 0 || r.left >= innerWidth) return null;
    var s = getComputedStyle(e);
    return s.visibility === 'hidden' || s.opacity === '0' ? null : r;
  }
  function sitios() {
    return [].slice.call(document.querySelectorAll('a[href], button, input:not([type=hidden]), select, textarea, summary, [role=button]'))
      .map(function (e) { return { e: e, r: caja(e) }; }).filter(function (x) { return x.r; });
  }
  function bajar(y) {
    var antes = window.scrollY;
    window.scrollBy(0, y);
    return Math.abs(window.scrollY - antes) > 1;
  }
  function mover(d) {
    var l = sitios(), r = aqui && document.contains(aqui) ? caja(aqui) : null;
    var v = d === 'ARRIBA' || d === 'ABAJO', s = d === 'ABAJO' || d === 'DERECHA' ? 1 : -1;
    // Sin nada elegido, se entra por el borde de donde se viene.
    if (!r) r = v ? { left: 0, right: innerWidth, top: s > 0 ? 0 : innerHeight, bottom: s > 0 ? 0 : innerHeight }
      : { left: s > 0 ? 0 : innerWidth, right: s > 0 ? 0 : innerWidth, top: 0, bottom: innerHeight };
    var mejor = null, menos = Infinity, hueco = 0;
    l.forEach(function (x) {
      if (x.e === aqui) return;
      var q = x.r;
      var lejos = v ? (s > 0 ? q.top - r.bottom : r.top - q.bottom) : (s > 0 ? q.left - r.right : r.left - q.right);
      if (lejos < -4) return;
      var aparte = v ? Math.max(0, q.left - r.right, r.left - q.right) : Math.max(0, q.top - r.bottom, r.top - q.bottom);
      if (!v && aparte > 0) return;
      var n = Math.max(0, lejos) + aparte * 2;
      if (n < menos) { menos = n; mejor = x.e; hueco = lejos; }
    });
    if (v) {
      var salto = innerHeight * .4;
      // Un enlace que está lejos no se salta lo que hay que leer en medio.
      if (mejor && hueco < innerHeight * .5) { marcar(mejor); var c = mejor.getBoundingClientRect(); if (s > 0 && c.bottom > innerHeight * .85 || s < 0 && c.top < innerHeight * .15) bajar(s * salto); return true; }
      return bajar(s * salto);
    }
    if (!mejor) return false;
    marcar(mejor);
    return true;
  }
  function saltar(paso) { return bajar(paso * innerHeight * .85); }
  function pulsar() {
    if (!aqui || !document.contains(aqui) || !caja(aqui)) return false;
    aqui.focus();
    aqui.click();
    return true;
  }
  function largo(e) { return e ? e.textContent.length : 0; }
  // Entre los enlaces de un índice y el texto de una guía, lo que cambia es cuánto de lo escrito son enlaces.
  function deLeer(e) {
    if (largo(e) < 2500) return false;
    var enlaces = [].reduce.call(e.querySelectorAll('a'), function (n, a) { return n + largo(a); }, 0);
    return enlaces < largo(e) * .4;
  }
  function mayor(l) { return [].slice.call(l).sort(function (a, b) { return largo(b) - largo(a); })[0]; }
  // Lo que acompaña a cada capítulo de una guía hecha para la web: el índice y los enlaces a las otras páginas.
  var APARTE = '.ftoc, .paginate';
  function cuerpo() {
    var g = document.querySelector('#faqtext');
    if (g && largo(g) > 200) return g;
    // GameFAQs tiene dos clases de guía: las de texto, que van en faqtext, y las hechas para la web, que van en faqwrap.
    var w = document.querySelector('#faqwrap');
    if (w && largo(w) - [].reduce.call(w.querySelectorAll(APARTE), function (n, e) { return n + largo(e); }, 0) > 200) return w;
    var p = mayor(document.querySelectorAll('pre'));
    if (deLeer(p)) return p;
    var a = mayor(document.querySelectorAll('article, #mw-content-text, main, [role=main]'));
    return deLeer(a) ? a : null;
  }
  function texto() {
    var c = cuerpo();
    if (!c) return null;
    var l = c.tagName === 'PRE' ? [c] : [].slice.call(c.querySelectorAll('pre'));
    var enPre = l.map(function (p) { return p.textContent; }).join('\n');
    if (enPre.length > largo(c) * .6) return enPre;
    // Se quita lo que no es la guía y se marca cada punto de las listas. Al acabar, la página queda como estaba.
    var quitados = [].slice.call(c.querySelectorAll(APARTE)).map(function (e) { var d = e.style.display; e.style.display = 'none'; return function () { e.style.display = d; }; });
    var puntos = [].slice.call(c.querySelectorAll('li')).map(function (e) { var p = document.createTextNode('\u2022 '); e.insertBefore(p, e.firstChild); return p; });
    var t = c.innerText;
    puntos.forEach(function (p) { p.remove(); });
    quitados.forEach(function (f) { f(); });
    return t;
  }
  // Hay algo pintado en lo que se ve. Una página puede tener ya su título y seguir vacía.
  function seVe() {
    return [].slice.call(document.body ? document.body.querySelectorAll('*') : []).some(function (e) {
      var propio = /^(IMG|SVG|CANVAS|VIDEO|IFRAME|INPUT|BUTTON)$/i.test(e.tagName) || [].slice.call(e.childNodes).some(function (n) { return n.nodeType === 3 && n.data.trim(); });
      return propio && !/^(SCRIPT|STYLE|NOSCRIPT|TEMPLATE)$/.test(e.tagName) && caja(e) && (!e.checkVisibility || e.checkVisibility({ checkOpacity: true, checkVisibilityCSS: true }));
    });
  }
  return { seVe: seVe, trae: function () { return !!document.body && document.body.innerText.trim() !== ''; }, mover: mover, saltar: saltar, pulsar: pulsar, texto: texto, hay: function () { return !!cuerpo(); } };
})();
