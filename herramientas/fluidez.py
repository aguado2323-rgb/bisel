"""Compara la fluidez de dos versiones a partir de lo que da Android con «dumpsys gfxinfo PAQUETE framestats».

Uso: fluidez.py ANTES AHORA [--hz 60]
ANTES y AHORA son carpetas con un .txt por repetición del mismo recorrido. Android solo guarda los últimos 120 fotogramas,
así que cada .txt puede llevar varias lecturas seguidas: los repetidos se cuentan una vez.
Da un 1 si algo empeora más de lo que varían las repeticiones entre sí."""
import argparse, pathlib, sys


def fotogramas(texto):
    """Lo que tarda cada fotograma, en milisegundos, desde que tocaba empezarlo hasta que está acabado."""
    columnas, vistos = None, {}
    for linea in texto.splitlines():
        celdas = linea.strip().rstrip(',').split(',')
        if 'IntendedVsync' in celdas: columnas = celdas; continue
        if not columnas or len(celdas) != len(columnas): continue
        try: f = dict(zip(columnas, map(int, celdas)))
        except ValueError: continue
        # Con otra marca, el fotograma no es normal: el primero de una ventana, por ejemplo.
        if f['Flags'] != 0 or f['FrameCompleted'] <= f['IntendedVsync']: continue
        # Cada ventana, y con dos pantallas hay dos, tiene los suyos.
        vistos[f['IntendedVsync'], f.get('FrameTimelineVsyncId'), f['FrameCompleted']] = (f['FrameCompleted'] - f['IntendedVsync']) / 1e6
    return sorted(vistos.values())


def percentil(v, p):
    """El valor más pequeño que no supera al menos un [p] por ciento de los demás."""
    return v[max(0, -(-len(v) * p // 100) - 1)]


def resumen(v, hz):
    tope = 1000 / hz
    return {'p50': percentil(v, 50), 'p95': percentil(v, 95), 'p99': percentil(v, 99), 'tarde %': 100 * sum(x > tope for x in v) / len(v)}


def lee(carpeta, hz):
    r = [(a.name, fotogramas(a.read_text(errors='replace'))) for a in sorted(pathlib.Path(carpeta).glob('*.txt'))]
    for nombre, v in r:
        if not v: sys.exit(f'{carpeta}/{nombre}: no hay fotogramas')
    if not r: sys.exit(f'{carpeta}: no hay ningún .txt')
    if len(r) < 3: print(f'Aviso: {carpeta} solo tiene {len(r)} repeticiones; hacen falta tres')
    return [(n, len(v), resumen(v, hz)) for n, v in r]


def principal():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument('antes'); p.add_argument('ahora'); p.add_argument('--hz', type=int, default=60, choices=(60, 90, 120))
    o = p.parse_args()
    antes, ahora = lee(o.antes, o.hz), lee(o.ahora, o.hz)
    for quien, r in (('antes', antes), ('ahora', ahora)):
        for n, c, m in r: print(f'{quien} | {n} | {c} fotogramas | ' + ' | '.join(f'{k} {x:.2f}' for k, x in m.items()))
    peor = False
    for k in antes[0][2]:
        a, b = sorted(m[k] for *_, m in antes), sorted(m[k] for *_, m in ahora)
        # Empeora si hasta la mejor repetición de ahora es peor que la peor de antes.
        mal = b[0] > a[-1]
        peor = peor or mal
        print(f'{k}: {a[len(a) // 2]:.2f} antes, {b[len(b) // 2]:.2f} ahora{" · EMPEORA" if mal else ""}')
    print(f'A {o.hz} Hz cada fotograma tiene {1000 / o.hz:.2f} ms. La espera entre pulsar y ver el cambio, la memoria y el gasto en reposo se miden aparte.')
    return 1 if peor else 0


if __name__ == '__main__': sys.exit(principal())
