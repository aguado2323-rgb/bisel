# Escribir y leer los ajustes de Bisel sin pasar por los menús.
F=/data/data/$P/shared_prefs/bisel.xml
# HISTORIAL: cuántos juegos jugados se inventan.
pon() {
  sleep 1; adb shell cat $F > /tmp/a.xml
  HISTORIAL=${2:-0} python3 - "$1" <<'PY'
import json, os, sys, xml.etree.ElementTree as E
t = E.parse('/tmp/a.xml'); r = t.getroot()
n = next((x for x in r if x.get('name') == 'ajustes'), None)
if n is None: n = E.SubElement(r, 'string', name='ajustes'); n.text = '{}'
# Siempre con el mismo formato y tamaño: si no, los renglones cambian de sitio y se acaba midiendo otra cosa.
a = {**json.loads(n.text), 'tema': 'ESCAPARATE', 'interfaz': 100, **json.loads(sys.argv[1])}
h = {k: v for k, v in a.get('historial', {}).items() if not k.startswith('ps2:Inventado')}
h.update({f'ps2:Inventado número {i}.iso': {'ultima': 1000 + i, 'minutos': i} for i in range(int(os.environ['HISTORIAL']))})
a['historial'] = h; n.text = json.dumps(a, ensure_ascii=False)
t.write('/tmp/a.xml', encoding='utf-8', xml_declaration=True)
PY
  adb push /tmp/a.xml /data/local/tmp/a.xml >/dev/null; adb shell "cat /data/local/tmp/a.xml > $F"; adb shell am force-stop $P; sleep 2; abrir; sleep 5; inicio; sleep 1
}
vale() { adb shell cat $F | python3 -c "
import html,json,re,sys
a=json.loads(html.unescape(re.search(r'name=\"ajustes\">(.*?)</string>', sys.stdin.read(), re.S).group(1)))
print($1)"; }
# Todos los ajustes distintos de los de fábrica y mil juegos jugados. Se quedan apuntados para compararlos después.
muestra() {
  pon "$(python3 -c "
import json
a = json.load(open('app/src/test/resources/ajustes-0.3.25.json'))
a.update(raices=['/storage/emulated/0/ROMs'], asistenteHecho=True, dosPantallas=True, botonesCambiados=False, avisarNovedades=True, tema='ESCAPARATE', interfaz=100, equipos=[], juegosPs5=[], fondoArriba='', fondoAbajo='', carpetaPartidas={'org.ppsspp.ppsspp': '/sdcard/PSP/SAVEDATA'})
print(json.dumps(a, ensure_ascii=False))")" 1000
  vale 'json.dumps(a)' > /tmp/m1.json
}
sigue_todo() { # cuándo
  vale 'json.dumps(a)' > /tmp/m2.json
  anota "$1: $(python3 -c "
import json
a, b = (json.load(open(f'/tmp/m{i}.json')) for i in (1, 2)); d = [k for k in sorted({*a, *b}) if a.get(k) != b.get(k)]
print(len(a), 'ajustes,', len(a['historial']), 'juegos jugados. Distintos:', d or 'ninguno', 'BIEN' if len(a) > 110 and not d else 'MAL')")"
}
