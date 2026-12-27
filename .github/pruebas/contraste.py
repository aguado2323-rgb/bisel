"""Contraste de cada línea de texto con lo que de verdad tiene justo detrás.

Se compara la misma pantalla con las letras normales y con las letras en magenta: lo magenta dice dónde hay letra. El
fondo se mide en los píxeles de alrededor que ninguna letra toca, así que cuenta el arte, el velo, las placas y el cerco."""
import glob, os, sys
import cv2, numpy as np

def luz(a):
    a = a[..., ::-1].astype(np.float64) / 255
    a = np.where(a <= .04045, a / 12.92, ((a + .055) / 1.055) ** 2.4)
    return a @ np.array([.2126, .7152, .0722])

def lineas(normal, magenta):
    dif = np.abs(normal.astype(int) - magenta.astype(int)).max(2) > 10
    b, g, r = [magenta[..., i].astype(int) for i in range(3)]
    letra = (r > 215) & (b > 215) & (g < 60) & dif
    l = luz(normal)
    cerca = cv2.dilate(letra.astype(np.uint8), np.ones((9, 9))).astype(bool) & ~cv2.dilate(dif.astype(np.uint8), np.ones((3, 3))).astype(bool)
    n, etiquetas, datos, _ = cv2.connectedComponentsWithStats(cv2.dilate(letra.astype(np.uint8), np.ones((3, 25))))
    for i in range(1, n):
        x, y, w, h, _ = datos[i]
        if w < 40 or h < 12: continue
        zona = etiquetas[y:y + h, x:x + w] == i
        t, f = l[y:y + h, x:x + w][zona & letra[y:y + h, x:x + w]], l[y:y + h, x:x + w][zona & cerca[y:y + h, x:x + w]]
        if t.size < 30 or f.size < 30: continue
        t = np.median(t); f = np.percentile(f, 90 if t > np.median(f) else 10)
        yield (max(t, f) + .05) / (min(t, f) + .05), h, (int(x), int(y), int(w), int(h))

de, mascara = sys.argv[1], sys.argv[2]
todas = []
for m in sorted(glob.glob(f'{mascara}/*.png')):
    a = cv2.imread(f'{de}/{os.path.basename(m)}'); b = cv2.imread(m)
    if a is None or b is None or a.shape != b.shape: print(os.path.basename(m), 'sin pareja'); continue
    ls = sorted(lineas(a, b))
    # En la captura hay dos píxeles por punto: 34 puntos son los títulos.
    mal = [(round(c, 2), z) for c, h, z in ls if c < (3 if h >= 50 else 4.5)]
    todas += [c for c, _, _ in ls]
    if ls: print(f'{os.path.basename(m)[:-4]:28} líneas {len(ls):3}  peor {ls[0][0]:5.2f}  por debajo {len(mal):2}', mal[:3])
print(f'TOTAL {de}: {len(todas)} líneas, peor {min(todas, default=0):.2f}, por debajo de 4,5: {sum(c < 4.5 for c in todas)}')
