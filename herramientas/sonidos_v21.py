"""Sonidos V2.1: Signature con seis efectos rehechos. Lo demás sale de la V2 sin cambiar un bit. Solo necesita numpy.

  python3 herramientas/sonidos_v21.py CARPETA   crea CARPETA/Bisel_Sound_Design_V2.1_Signature y su .zip, y lo comprueba todo
  python3 herramientas/sonidos_v21.py --app     deja los 17 en app/src/main/res/raw/ui_*.wav
  python3 herramientas/sonidos_v21.py --comprobar   mira los que hay ahí y que los once conservados son los de la V2

La V2 sigue entera en sonidos_v2.py y la V1, en sonidos.py: ninguna de las dos se toca desde aquí.
"""
import csv,hashlib,os,random,shutil,sys,wave
import numpy as np
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import sonidos_v2 as v2
from sonidos_v2 import HZ,db,canales,nivel,reloj,LA,JUNTAS,ABIERTAS,SUELO,abre,aire,cristal,cuerpo,desliza,golpe,madera,modo,oleada,ruido,sala,voz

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

# --- lo que decide la app, igual que Mezclador.kt ---
class Apunta(v2.Mezcla):
    """La V2 tal cual, apuntando qué variante y qué azar le tocó a cada pulsación"""
    def __init__(s,s2,semilla=1):
        super().__init__(s2,semilla); s.guion={}; de=s.r.uniform
        def uniforme(a,b): s.azar=de(a,b); return s.azar
        s.r.uniform=uniforme
    def mueve(s,ms,mantenida):
        x=super().mueve(ms,mantenida)
        if x is not None: s.guion[round(ms,3)]=(s.cual,s.azar)
        return x
class Mezcla21(v2.Mezcla):
    """Sin huecos al correr, y la pulsación que sigue a una carrera vuelve a su nivel. Con `guion`, las mismas variantes que la V2"""
    guion={}
    def __init__(s,s2,semilla=1): super().__init__(s2,semilla); s.corria=False
    def mueve(s,ms,mantenida):
        if s.corria and not mantenida: s.seguidos=0; s.baja=0.; s.ultimo=None
        s.corria=mantenida
        hueco=1e9 if s.ultimo is None else ms-s.ultimo; s.ultimo=ms
        s.seguidos=s.seguidos+1 if hueco<=400 else 1
        s.baja=max(0,s.baja-max(0,hueco-150)*.006)
        meta=0 if s.seguidos<=3 else 1.5 if s.seguidos<=7 else 3 if s.seguidos<=15 else 4.5
        s.baja=min(meta,s.baja+.5) if meta>s.baja else s.baja
        if s.toca is not None and ms-s.toca<95 or ms-s.confirmo<60: return None
        s.toca=ms; cual,azar=s.guion.get(round(ms,3),(None,None))
        if azar is None: azar=s.r.uniform(-.6,.6)
        g=10**((azar-s.baja)/20)
        if mantenida: return s.s['rapido']*g
        s.cual=cual if cual else s.r.choice([i for i in (1,2,3) if i!=s.cual]); return s.s[f'mover_{s.cual}']*g
def pista(clase,s): p=v2.Pista(s); p.m=clase(s); return p
def sesion(p,r):
    """El guion de Full_Session de la V2. `r` da los tiempos entre pulsaciones"""
    p.hace('bienvenida',2000).pulsa(7,400,r).calla(400).hace('seccion',800).pulsa(4,380,r).hace('seccion',900).mantiene(4200,600).pulsa(3,300,r).calla(400)
    p.hace('abrir_menu',650).pulsa(3,340,r).hace('aceptar',700).pulsa(2,340,r).hace('activar',650).hace('desactivar',650).hace('activar',700).hace('volver',600).hace('cerrar_menu',900)
    p.pulsa(5,360,r).calla(200).hace('favorito',900).mantiene(2600,300).hace('tope',800).pulsa(4,380,r).calla(300).hace('completado',1200).pulsa(3,400,r).calla(400)
    return p.hace('lanzar',1500)
def sesiones(s2,s):
    pedido=[]; de=v2.Pista.pulsa
    def pulsa(p,veces,cada,r): pedido.append(p) if not pedido or pedido[-1] is not p else None; p.estados=getattr(p,'estados',[])+[r.getstate()]; return de(p,veces,cada,r)
    v2.Pista.pulsa=pulsa; cl=v2.Mezcla; v2.Mezcla=Apunta
    try: original=v2.usos(s2)['Full_Session']
    finally: v2.Pista.pulsa=de; v2.Mezcla=cl
    r=random.Random(); r.setstate(pedido[-1].estados[0]); a=pedido[-1]
    b=v2.Pista(s); b.m=Mezcla21(s); b.m.guion=a.m.guion; sesion(b,r)
    return original,a,b
def carrera(clase,s,ms=4000): p=pista(clase,s); p.t=0.; p.mantiene(ms,0); return p
def sola(p): y=np.zeros((round((p.notas[-1][0]+150)*HZ/1000),2)); [y.__setitem__(slice(i:=round(m*HZ/1000),i+len(x)),y[i:i+len(x)]+canales(x)) for m,x in p.notas]; return y
def cadencia(clase,s,version):
    """Cuatro segundos corriendo, el tope y tres pulsaciones sueltas: qué se hace con cada paso del foco"""
    m=clase(s); o=[]; t=0.; k=False; antes=None
    def pon(cuando,accion,paso,x,motivo):
        nonlocal antes
        o.append({'version':version,'entrada_ms':0 if paso!='TOQUE' or not o else round(cuando),'cambio_de_foco_ms':round(cuando) if accion=='MOVER' else '','despacho_ms':round(cuando) if x is not None else '','accion':accion,'paso':paso,
          'decision':'suena' if x is not None else 'omite','motivo':motivo,'hueco_ms':round(cuando-antes) if x is not None and antes is not None else '','bajada_dB':round(-m.baja,1),'pico_dBFS':round(db(np.abs(x).max()),1) if x is not None else ''})
        if x is not None: antes=cuando
    while t<4000: x=m.mueve(t,k); pon(t,'MOVER','MANTENIDA' if k else 'TOQUE',x,'SUENA' if x is not None else 'MUY_JUNTO'); fin=t; t+=v2.espera(t); k=True
    m.confirmo=fin+45; pon(fin+45,'TOPE','TOQUE',s['tope'],'SUENA')
    for d in (500,900,1300): x=m.mueve(fin+d,False); pon(fin+d,'MOVER','TOQUE',x,'SUENA' if x is not None else 'MUY_JUNTO')
    return o
def huecos(filas): return [f['hueco_ms'] for f in filas if f['decision']=='suena' and f['paso']=='MANTENIDA'][1:]

# --- medidas ---
def resonancia(x):
    """Cuánto sobresale el pico más alto entre 600 y 3000 Hz de lo que hay alrededor. El aire queda bajo; un silbido o una nota, alto"""
    m=canales(x).mean(1); N=max(16384,len(m)); X=np.convolve(np.abs(np.fft.rfft(m,N))**2,np.ones(9)/9,'same'); f=np.fft.rfftfreq(N,1/HZ); b=(f>600)&(f<3000); return 10*np.log10(X[b].max()/np.median(X[b]))
def util(x):
    """Desde que supera -40 dB respecto a su pico hasta que ya no vuelve a hacerlo, en ms"""
    e=np.abs(canales(x)).max(1); i=np.flatnonzero(e>.01*e.max()); return (i[-1]-i[0])*1000/HZ
def mide(n,x):
    v2.MARGEN[n]=SEIS[n][3] if n in SEIS else v2.MARGEN[n]; r=v2.mide(n,x); c=canales(x)
    return {'util_ms':util(x),'archivo_ms':r['ms'],'pico_dBFS':r['pico_dBFS'],'energia_dB':10*np.log10((c**2).sum()/c.shape[1]/HZ),'nivel_dBA':r['nivel_dBA'],'canales':r['canales'],'centro_Hz':r['centro_Hz'],
      'resonancia_dB':resonancia(x),'perdida_en_mono_dB':r['perdida_en_mono_dB'],'correlacion':r['correlacion'],'altavoz_pequeno_dB':r['altavoz_pequeno_dB'],'empieza_ms':r['empieza_ms']},v2.fallos(n,r)

ORDEN=('bienvenida','seccion','rapido','abrir_menu','cerrar_menu','lanzar'); TITULO={n:t for n,t,*_ in v2.V2}
def monta(filas):
    """Filas de (sonido, silencio después en ms). Devuelve la pista y a qué segundo empieza cada sonido"""
    y=[np.zeros((HZ//2,2))]; n=HZ//2; marcas=[]
    for x,ms in filas: marcas.append(n/HZ); x=canales(x)*np.ones((1,2)); z=np.zeros((round(ms*HZ/1000),2)); y+=[x,z]; n+=len(x)+len(z)
    return np.concatenate(y),marcas
def paquete(destino):
    raiz=os.path.join(destino,'Bisel_Sound_Design_V2.1_Signature'); assert not os.path.exists(raiz),raiz+' ya existe'
    D=lambda *p:os.path.join(raiz,*p); s,s2=todo(); mal=comprobar(); W={}
    # 01
    r2,r1=sola(carrera(v2.Mezcla,s2)),sola(carrera(Mezcla21,s))
    par=lambda n,g=1.:((r2,r1*g) if n=='rapido' else (s2[n],s[n]*g))
    comp={n:10**((nivel(s2[n])-nivel(s[n]))/20) for n in ORDEN}
    fila=lambda c:[(x,ms) for n in ORDEN for a,b in [par(n,comp[n] if c else 1.)] for x,ms in ((a,500),(a,1200),(b,500),(b,2200))]
    W['01_Comparativas/V2_vs_V2.1_Seis_Efectos'],m1=monta(fila(False)); W['01_Comparativas/V2_vs_V2.1_Compensada'],_=monta(fila(True))
    W['01_Comparativas/Coherencia_Signature'],m2=monta([(s[n],900) for n in ('bienvenida','completado','lanzar')]*2)
    # 03
    original,a,b=sesiones(s2,s); base=b.suma(); assert len(base)==len(original)
    W['03_Sesiones/Full_Session_Signature_V2']=original; W['03_Sesiones/Full_Session_Signature_V2.1']=base
    W['03_Sesiones/Full_Session_Signature_V2.1_Perfil_Natural']=base*.5; W['03_Sesiones/Full_Session_Signature_V2.1_Perfil_Expressive']=base*.75
    # 04
    r=random.Random(21); p=pista(Mezcla21,s); topes=[]
    for ms,tope,veces in ((4000,1,3),(1800,0,2),(6000,0,1),(3500,1,4),(900,0,2),(6000,1,3),(3500,0,2),(8000,0,3),(6000,1,4),(5000,0,3)):
        p.mantiene(ms,45 if tope else 350)
        if tope: topes.append(p.t/1000); p.hace('tope',500)
        p.pulsa(veces,320,r).calla(300)
    W['04_Pruebas/Navigation_Sustained_60s']=p.suma()
    p=pista(Mezcla21,s)
    for _ in range(5): p.hace('abrir_menu',750).hace('cerrar_menu',850)
    W['04_Pruebas/Menu_Open_Close_5x']=p.suma()
    W['04_Pruebas/Error_Control'],_=monta([(s['error'],800)]*3+[(s['aceptar'],500),(s['error'],900),(s['tope'],500),(s['error'],900)])
    for n,x in W.items():
        v2.guarda(D(n+'.wav'),x,16); pico=db(np.abs(x).max())
        if pico>-1: print('  FALLO se satura',n); mal+=1
    tabla=cadencia(v2.Mezcla,s2,'V2')+cadencia(Mezcla21,s,'V2.1')
    def escribe(ruta,filas):
        os.makedirs(os.path.dirname(ruta),exist_ok=True)
        with open(ruta,'w',newline='') as a: w=csv.DictWriter(a,filas[0]); w.writeheader(); w.writerows({k:round(v,2) if isinstance(v,float) else v for k,v in f.items()} for f in filas)
    escribe(D('04_Pruebas','rapido_tiempos.csv'),tabla)
    # 02 y 05
    h=huellas(); manif=[]; med=[]; res={}
    for n,_,*_ in v2.V2:
        nuevo=n in SEIS; ruta=('' if nuevo else 'conservados/')+f'ui_{n}.wav'; os.makedirs(os.path.dirname(D('02_Recursos',ruta)),exist_ok=True); shutil.copy(os.path.join(RAW,f'ui_{n}.wav'),D('02_Recursos',ruta))
        ahora=huella(lee(D('02_Recursos',ruta))[1])
        manif.append({'evento':n.upper(),'archivo':ruta,'recurso':f'R.raw.ui_{n}','origen':'V2.1, rehecho' if nuevo else 'V2, sin cambios','canales':canales(s[n]).shape[1],'sha256_muestras':ahora,'sha256_en_la_V2':huella(pcm(s2[n])),'igual_que_en_la_V2':'sí' if ahora==huella(pcm(s2[n])) else 'no'})
        if (manif[-1]['igual_que_en_la_V2']=='sí')==nuevo: print('  FALLO',n,'integridad'); mal+=1
        (x,f),(y,_)=mide(n,s[n]),mide(n,s2[n]); res[n]=(x,y)
        for t in f: print('  FALLO',n,t); mal+=1
        med.append({'evento':n,'version':'V2.1' if nuevo else 'V2 conservado',**x,'cambio_util_ms':x['util_ms']-y['util_ms'],'cambio_pico_dB':x['pico_dBFS']-y['pico_dBFS'],'cambio_nivel_dB':x['nivel_dBA']-y['nivel_dBA'],'metodo':'calculado sobre las muestras del WAV'})
        if nuevo: med.append({'evento':n,'version':'V2',**y,'cambio_util_ms':0,'cambio_pico_dB':0,'cambio_nivel_dB':0,'metodo':'calculado sobre las muestras del WAV'})
    escribe(D('02_Recursos','manifiesto.csv'),manif); escribe(D('05_QA','measurements.csv'),med)
    return raiz,s,s2,res,tabla,W,m1,m2,topes,comp,mal

if __name__=='__main__':
    if sys.argv[1:]==['--app']:
        for n,x in todo()[0].items(): v2.guarda(os.path.join(RAW,f'ui_{n}.wav'),x,16)
    if sys.argv[1:] in (['--app'],['--comprobar']): sys.exit(1 if comprobar() else 0)
    if len(sys.argv)!=2 or sys.argv[1].startswith('-'): sys.exit(__doc__)
    import informe_v21; datos=paquete(sys.argv[1]); mal=datos[-1]
    if not mal: informe_v21.escribe(*datos[:-1]); shutil.make_archive(datos[0],'zip',sys.argv[1],os.path.basename(datos[0]))
    print('Fallos:',mal); sys.exit(1 if mal else 0)
