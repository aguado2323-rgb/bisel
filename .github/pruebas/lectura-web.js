// Prueba en un navegador lo que Bisel añade a la página donde se busca una guía. Uso: node lectura-web.js carpeta-con-paginas
const { chromium } = require('playwright'), fs = require('fs'), path = require('path');
const guion = fs.readFileSync(path.join(__dirname, '../../app/src/main/resources/guias.js'), 'utf8').trim().replace(/;$/, '');
let mal = 0;
const mira = (que, bien) => { console.log((bien ? 'BIEN ' : 'MAL ') + que); if (!bien) mal++; };
(async () => {
  const b = await chromium.launch(), p = await b.newPage({ viewport: { width: 592, height: 400 } });
  const haz = o => p.evaluate(guion + ';' + o), abre = n => p.goto('file://' + path.resolve(process.argv[2], n));
  await abre('lista.html');
  mira('una lista de enlaces no es una guía', await haz('bisel.hay()') === false && await haz('bisel.texto()') === null);
  const elegido = () => p.evaluate(() => { const e = [...document.querySelectorAll('*')].find(x => x.style.outline); return e ? e.textContent : ''; });
  mira('A sin nada elegido no hace nada', await haz('bisel.pulsar()') === false);
  let vistos = []; for (let i = 0; i < 8; i++) { await haz("bisel.mover('ABAJO')"); vistos.push(await elegido()); }
  mira('abajo va de enlace en enlace', new Set(vistos).size === 8);
  await haz("bisel.mover('ARRIBA')"); mira('arriba vuelve al de antes', await elegido() === vistos[6]);
  for (let i = 0; i < 60; i++) await haz("bisel.mover('ABAJO')");
  mira('se llega al final', /39/.test(await elegido()) && await haz("bisel.mover('ABAJO')") === false);
  await Promise.all([p.waitForURL(/guia/).catch(() => {}), (async () => { for (let i = 0; i < 3 && !/Guide/.test(await elegido()); i++) await haz("bisel.mover('IZQUIERDA')"); await haz('bisel.pulsar()'); })()]);
  mira('A abre el enlace', /guia.html/.test(p.url()));
  const t = await haz('bisel.texto()');
  mira('la guía sale sin el menú', await haz('bisel.hay()') && t.startsWith('CASE 1') && !/Menu|BOOKMARK|footer/.test(t) && t.includes('|  Lobby   |  Court   |'));
  for (let i = 0; i < 12; i++) await haz("bisel.mover('ABAJO')");
  mira('en la guía, abajo avanza', await p.evaluate(() => scrollY) > 800);
  const y = await p.evaluate(() => scrollY); await haz('bisel.saltar(1)'); mira('una pantalla más', await p.evaluate(() => scrollY) - y > 300);
  await abre('html.html'); const h = await haz('bisel.texto()');
  mira('una guía hecha para la web', /Chapter 1\n+Go north/.test(h) && /\u2022 Sword\n/.test(h) && !/var a/.test(h) && !/menu/.test(h));
  // Las hechas para la web: otra caja, un índice que sobra, capítulos cortos y listas.
  await p.setContent('<main><div id="faqwrap" class="ffaq ffaqbody"><div class="ftoc"><a href="#1">Indice uno</a></div><h2>Chapter 2</h2><p>' + 'Go north and talk. '.repeat(20) + '</p><ul><li>Sword</li><li>Shield</li></ul><ul class="paginate"><li>Next Page</li></ul></div></main>');
  const antes = await p.content(), w = await haz('bisel.texto()');
  mira('un capítulo corto de una guía web', await haz('bisel.hay()') && /Chapter 2\n+Go north/.test(w) && /\u2022 Sword\n/.test(w) && !/Indice|Next Page/.test(w));
  mira('la página queda como estaba', (await p.content()).replace(/ style=""/g, '') === antes);
  await p.setContent('<div id="faqwrap"><div class="ftoc">' + '<a href="#1">Indice uno</a> '.repeat(60) + '</div></div>');
  mira('una portada que solo trae el índice no es para leer', await haz('bisel.hay()') === false);
  // En una pantalla ancha, los enlaces quedan a la izquierda y con mucho hueco alrededor.
  await p.setViewportSize({ width: 1204, height: 590 }); await p.setContent('<h1>Guides</h1><p><a href="#a">Uno</a></p><p><a href="#b">Dos</a></p>');
  await haz("bisel.mover('ABAJO')"); const uno = await elegido(); await haz("bisel.mover('ABAJO')");
  mira('en una pantalla ancha, abajo elige el primero y luego el segundo', uno === 'Uno' && await elegido() === 'Dos');
  const seVe = async h => { await p.setContent(h); return haz('bisel.seVe()'); };
  mira('una página con texto se ve', await seVe('<p>Hola</p>'));
  mira('vacía, escondida, transparente o solo con guiones, no', !await seVe('<div></div>') && !await seVe('<div style="visibility:hidden"><p>Hola</p></div>') && !await seVe('<div style="opacity:0"><p>Hola</p></div>') && !await seVe('<style>a{}</style><script>var a</script>'));
  mira('lo que queda más abajo no se ve, pero está', !await seVe('<div style="height:3000px"></div><p>Hola</p>') && await haz('bisel.trae()'));
  mira('un marco ajeno cuenta', await seVe('<iframe style="width:300px;height:60px"></iframe>'));
  await b.close(); process.exit(mal ? 1 : 0);
})();
