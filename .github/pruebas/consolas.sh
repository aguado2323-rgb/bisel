# La consola en grande, su modelo 3D y las imágenes a mano de juegos, consolas y apps.
pip install -q --break-system-packages trimesh pillow >/dev/null 2>&1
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
import os,wave
def cuadro(r,c,t,f):
    os.makedirs(os.path.dirname(r),exist_ok=True); im=Image.new('RGBA',t,c); d=ImageDraw.Draw(im); w,h=t; d.rounded_rectangle((w*.25,h*.25,w*.75,h*.75),40,fill=f); im.save(r)
R='/tmp/iisu/iiSULauncher/assets/'
for i,c in enumerate(('switch','ps3','ps2','ps1','psp','n3ds','nds','gba')):
    cuadro(R+'platform_packs/mono/platforms/%s/dark_icon.png'%c,(20+i*20,30,60,255),(512,512),(240,240,235,255)); cuadro(R+'platform_packs/mono/platforms/%s/icon.png'%c,(240,240,235,255),(512,512),(20,20,20,255))
cuadro(R+'media/android/apps/com.android.chrome/icon.png',(200,60,60,255),(512,512),(255,255,255,255))
C='/tmp/Cocoon/themes/noche/'
cuadro(C+'wallpapers/main.png',(16,24,48,255),(1280,720),(26,40,80,255)); cuadro(C+'smart_folders/by_platform/psp/hero.png',(30,90,90,255),(1280,720),(220,240,240,255))
os.makedirs(C+'sounds'); w=wave.open(C+'sounds/navigate.wav','w'); w.setparams((1,2,22050,0,'NONE','')); w.writeframes(bytes(4000)); w.close()
open(C+'theme.json','w').write('{"name":"Noche","author":"Prueba","theme_mode":"OLED","color_scheme":{"accent":"#6CD66A"}}')
zipfile.ZipFile('/tmp/heros.zip','w').write('/tmp/gba pal.gif','heroes/gba pal.gif')
PY
adb shell mkdir -p /sdcard/Download; adb push /tmp/heros.zip /sdcard/Download/heros.zip; adb shell mkdir -p /sdcard/Android/media/com.iisulauncher /sdcard/Cocoon; adb push /tmp/iisu/. /sdcard/Android/media/com.iisulauncher/ >/dev/null; adb push /tmp/Cocoon/. /sdcard/Cocoon/ >/dev/null
adb shell settings put global animator_duration_scale 1
sin_asistente; foto k01-switch 6
# Paquete de heros animados
abre_ajuste 0; tecla $B; abre_ajuste 0; veces 6 $ABAJO; tecla $A; sleep 1; veces 7 $ABAJO; foto k01b-imagenes 1; tecla $A; foto k01c-paquete 1; tecla $A; sleep 1; tecla $ABAJO; tecla $A; sleep 1; tecla $A; foto k01d-puesto 4; anota "Paquete: $(adb shell find /sdcard/Bisel/media/consolas -name 'elegida*' | tr '\n' ' ')"
inicio; veces 7 $DER; foto k01e-gba 3; inicio
# Lo que ya hay en la consola de iiSU y de Cocoon
paquetes() { abre_ajuste 0; tecla $B; abre_ajuste 0; veces 6 $ABAJO; tecla $A; sleep 1; veces 7 $ABAJO; tecla $A; sleep 2; }
paquetes; foto k01f-cerca 1; tecla $ABAJO; tecla $A; foto k01g-iisu 4; inicio; foto k01h-iconos 3; tecla $DER $DER $DER $DER; foto k01i-psp 2
paquetes; tecla $ABAJO $ABAJO; tecla $A; foto k01j-cocoon 2; tecla $DER; tecla $A; foto k01k-tema 4; inicio; foto k01l-noche 3; anota "Tema: $(adb shell find /sdcard/Bisel/temas /sdcard/Bisel/sonidos -type f | tr '\n' ' ')"; inicio
tecla $DER $DER; foto k02-ps2 8; foto k03-ps2-girada 5; anota "3D: $(adb logcat -d -s Bisel | grep -iE '3D|studio|estudio' | cut -c1-200 | tail -3)"
tecla $Y; foto k04-opciones 1.5; tecla $ABAJO; tecla $A; foto k05-modelo 1.5; tecla $B; tecla $ARRIBA; tecla $A; foto k06-imagenes-consola 6; tecla $R2; foto k07-un-sitio 2
inicio; tecla $DER; tecla $A; sleep 1; tecla $B; inicio; tecla $R1 $R1 $R1 $R1; sleep 1; tecla $DER; foto k08-apps 1; tecla $Y; tecla $ABAJO; tecla $A; foto k09-imagenes-app 5
abre_ajuste 0; tecla $B; inicio; foto k10-inicio 3
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3; inicio; tecla $DER $DER; foto k11-doble 9
adb shell settings put global overlay_display_devices none; fallos 1
