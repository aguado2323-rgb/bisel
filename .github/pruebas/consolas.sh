# La consola en grande, su modelo 3D y las imágenes a mano de juegos, consolas y apps.
pip install -q --break-system-packages trimesh >/dev/null 2>&1
python3 - <<'PY'
import trimesh, numpy as np
from trimesh.visual.material import PBRMaterial
# Una caja con mandos cualquiera: no imita ninguna consola.
def pieza(m,c,metal,rug): m.visual=trimesh.visual.TextureVisuals(material=PBRMaterial(baseColorFactor=c,metallicFactor=metal,roughnessFactor=rug)); return m
e=trimesh.Scene()
e.add_geometry(pieza(trimesh.creation.box((3,.5,2)),[40,42,60,255],.1,.35))
for x,c in ((-.9,[255,112,51,255]),(.9,[230,230,225,255])):
    b=trimesh.creation.cylinder(.35,.3,sections=48); b.apply_transform(trimesh.transformations.rotation_matrix(np.pi/2,[1,0,0])); b.apply_translation((x,.35,0)); e.add_geometry(pieza(b,c,.9,.2))
open('/tmp/m.glb','wb').write(e.export(file_type='glb'))
PY
adb shell mkdir -p /sdcard/Bisel/media/consolas/ps2/3d; adb push /tmp/m.glb /sdcard/Bisel/media/consolas/ps2/3d/modelo.glb
python3 - <<'PY'
from PIL import Image,ImageDraw
import zipfile
l=[]
for i in range(12):
    im=Image.new('RGBA',(960,540),(0,0,0,0)); ImageDraw.Draw(im).ellipse((430+i*12,150,630+i*12,350),fill=(98,168,255,255)); l.append(im)
l[0].save('/tmp/gba pal.gif',save_all=True,append_images=l[1:],duration=70,loop=0,disposal=2)
zipfile.ZipFile('/tmp/heros.zip','w').write('/tmp/gba pal.gif','heroes/gba pal.gif')
PY
adb shell mkdir -p /sdcard/Download; adb push /tmp/heros.zip /sdcard/Download/heros.zip
adb shell settings put global animator_duration_scale 1
sin_asistente; foto k01-switch 6
# Paquete de heros animados
abre_ajuste 0; tecla $B; abre_ajuste 0; veces 6 $ABAJO; tecla $A; sleep 1; veces 8 $ABAJO; foto k01b-imagenes 1; tecla $A; foto k01c-paquete 1; tecla $A; sleep 1; tecla $ABAJO; tecla $A; sleep 1; tecla $A; foto k01d-puesto 4; anota "Paquete: $(adb shell find /sdcard/Bisel/media/consolas -name 'elegida*' | tr '\n' ' ')"
inicio; veces 8 $DER; foto k01e-gba 3; inicio
tecla $DER $DER; foto k02-ps2 8; foto k03-ps2-girada 5; anota "3D: $(adb logcat -d -s Bisel | grep -iE '3D|studio|estudio' | cut -c1-200 | tail -3)"
tecla $Y; foto k04-opciones 1.5; tecla $ABAJO; tecla $A; foto k05-modelo 1.5; tecla $B; tecla $ARRIBA; tecla $A; foto k06-imagenes-consola 6; tecla $R2; foto k07-un-sitio 2
inicio; tecla $DER; tecla $A; sleep 1; tecla $B; inicio; tecla $R1 $R1; sleep 1; tecla $DER; foto k08-apps 1; tecla $Y; tecla $ABAJO; tecla $A; foto k09-imagenes-app 5
abre_ajuste 0; tecla $B; inicio; foto k10-inicio 3
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3; inicio; tecla $DER $DER; foto k11-doble 9
adb shell settings put global overlay_display_devices none; fallos 1
