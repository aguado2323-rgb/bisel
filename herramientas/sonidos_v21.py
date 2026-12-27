"""Sonidos V2.1: Signature con seis efectos rehechos. Lo demás sale de la V2 sin cambiar un bit. Solo necesita numpy.

  python3 herramientas/sonidos_v21.py CARPETA   crea CARPETA/Bisel_Sound_Design_V2.1_Signature y su .zip, y lo comprueba todo
  python3 herramientas/sonidos_v21.py --app     deja los 17 en app/src/main/res/raw/ui_*.wav
  python3 herramientas/sonidos_v21.py --comprobar   mira los que hay ahí y que los once conservados son los de la V2

La V2 sigue entera en sonidos_v2.py y la V1, en sonidos.py: ninguna de las dos se toca desde aquí.
"""
import hashlib,os,sys,wave
import numpy as np
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import sonidos_v2 as v2
from sonidos_v2 import LA,JUNTAS,ABIERTAS,SUELO,abre,aire,cristal,cuerpo,desliza,golpe,madera,modo,oleada,ruido,sala,voz

def rapido(t):
    # Un contacto seco. En la V2 el tono caía mientras sonaba, y eso es lo que hace una burbuja.
    return modo(t,430,1,0,4,4)+modo(t,1010,.24,0,3,1.8)+.08*ruido(len(t),2200,11)*golpe(t,0,1.5,2)
def seccion(t):
    p=((0,1000),(70,2100),(160,1000)); a=aire(t,p,21); b=aire(t,p,22); e=oleada(t,0,46,158)
    return abre(.44*a*e+.45*voz(desliza(t,LA*.765,LA*.78,0,110),(1,.18,.04),t)*oleada(t,0,36,146)+.17*cristal(t,LA*1.5,4,14,30)+.12*cuerpo(t,SUELO,0,5,12),.19*b*e)
def abrir_menu(t):
    p=((0,800),(105,2500)); a=aire(t,p,31); b=aire(t,p,32); e=oleada(t,0,68,128)
    return abre(.42*a*e+.58*cuerpo(t,SUELO,0,3.5,9)+.27*voz(desliza(t,LA*.76,LA*.80,6,100),(1,.15,.03),t)*oleada(t,2,58,125),.17*b*e)
def cerrar_menu(t):
    p=((0,1900),(75,750)); a=aire(t,p,31); b=aire(t,p,32); e=oleada(t,0,20,90)
    return abre(.36*a*e+.24*voz(desliza(t,LA*.72,LA*.67,0,64),(1,.14,.03),t)*oleada(t,0,24,88)+.40*cuerpo(t,LA*.45,50,9,13),.13*b*e)
def lanzar(t):
    # 0 a 30 ms: el mismo contacto de la V2, que vale por sí solo si Android corta el resto.
    m=.82*cuerpo(t,SUELO,0,2.5,16)+.45*madera(t,LA,0,2,12)+.36*cristal(t,JUNTAS[0],20,9,40)+.26*cristal(t,JUNTAS[1],30,10,34)
    # Cuerpo que se apaga solo. Las voces que crecían aquí eran las que sonaban a trompeta.
    m=m+.62*madera(t,SUELO,22,14,70)+.66*madera(t,ABIERTAS[0],38,18,60)+.30*madera(t,JUNTAS[0],34,18,48)
    # Y descansa como completado: las dos notas abiertas y un poco de luz.
    m=m+.34*cristal(t,ABIERTAS[0],150,40,78)+.42*cristal(t,ABIERTAS[1],160,40,88)+.08*cristal(t,LA*2.5,190,34,52)
    p=((40,800),(150,2300),(300,900)); e=oleada(t,40,135,275)
    return sala(abre(m+.15*aire(t,p,91)*e,.13*aire(t,p,92)*e+.07*cristal(t,ABIERTAS[1]*1.0015,160,40,88)),.15)
def bienvenida(t):
    m=.44*cristal(t,JUNTAS[0],0,16,120)+.30*cuerpo(t,SUELO,0,14,60)                                     # aparece
    m=m+.62*madera(t,JUNTAS[0],150,6,80)+.58*cristal(t,JUNTAS[1],176,9,125)                              # se reconoce
    m=m+.26*cuerpo(t,SUELO,392,12,80)+.22*madera(t,SUELO,388,16,170)+.20*madera(t,ABIERTAS[0],394,14,150) # se abre, con más sitio
    m=m+.38*cristal(t,ABIERTAS[0],394,16,180)+.58*cristal(t,ABIERTAS[1],428,16,205)
    m=m+.18*cristal(t,LA*2.5,690,24,140)+.13*cristal(t,LA*1.5,704,28,150)+.035*cristal(t,LA*3.75,700,28,100) # y descansa con luz
    p=((260,800),(520,2000),(1000,900)); e=oleada(t,280,520,960)
    return sala(abre(m+.030*aire(t,p,101)*e,.05*cristal(t,ABIERTAS[1]*1.0015,428,16,205)+.05*cristal(t,LA*2.504,690,24,140)+.026*aire(t,p,102)*e),.15)

# acción: (nivel respecto a aceptar, ms, síntesis, duración que se pide)
SEIS={'bienvenida':(1,1180,bienvenida,(1000,1200)),'seccion':(-4,160,seccion,(150,170)),'rapido':(-13.2,20,rapido,(16,24)),
 'abrir_menu':(-3,128,abrir_menu,(110,145)),'cerrar_menu':(-4,102,cerrar_menu,(85,105)),'lanzar':(1,410,lanzar,(360,430))}
def todo():
    """Los 17 de la V2.1 y los 17 de Signature V2"""
    s2=v2.todo()[0]; return {**s2,**{n:v2.crear(f,ms,rel) for n,(rel,ms,f,_) in SEIS.items()}},s2

# --- los que lleva la app ---
AQUI=os.path.dirname(os.path.abspath(__file__)); RAW=v2.v1.RAW
HUELLAS=os.path.join(os.path.dirname(AQUI),'nucleo','src','test','resources','signature-v2.sha256')
def pcm(x): return np.round(v2.canales(x)*32768).clip(-32768,32767).astype('<i2').tobytes()
def lee(ruta):
    with wave.open(ruta,'rb') as w: return (w.getnchannels(),w.getsampwidth(),w.getframerate()),w.readframes(w.getnframes())
def huella(b): return hashlib.sha256(b).hexdigest()
def huellas():
    """Las de las muestras de los once, sin la cabecera del WAV. Se sacaron del ZIP de la V2 que escuchó Aldo"""
    with open(HUELLAS) as a: return {n:h for h,n in (l.split() for l in a)}
def comprobar():
    s,_=todo(); mal=0; h=huellas()
    for n,x in s.items():
        forma,b=lee(os.path.join(RAW,f'ui_{n}.wav')); r=[]
        if forma!=(v2.canales(x).shape[1],2,48000): r.append('formato')
        if n in h and huella(b)!=h[n]: r.append('ya no es el de la V2')
        # Otra versión de numpy puede redondear distinto la última cifra de los que se sintetizan.
        if len(b)!=len(pcm(x)) or np.abs(np.frombuffer(b,'<i2').astype(int)-np.frombuffer(pcm(x),'<i2')).max()>2: r.append('no es el que hace este programa')
        for t in r: print('  FALLO',n,t); mal+=1
    if set(h)|set(SEIS)!=set(s): print('  FALLO no son once y seis'); mal+=1
    print('Fallos: %d'%mal if mal else 'Todo bien: 6 nuevos y %d iguales a los de la V2'%len(h)); return mal

if __name__=='__main__':
    if sys.argv[1:]==['--app']:
        for n,x in todo()[0].items(): v2.guarda(os.path.join(RAW,f'ui_{n}.wav'),x,16)
    if sys.argv[1:] in (['--app'],['--comprobar']): sys.exit(1 if comprobar() else 0)
    sys.exit(__doc__)
