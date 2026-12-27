"""Segunda versión de los sonidos, para escucharla antes de ponerla en la app. Solo necesita numpy.

  python3 herramientas/sonidos_v2.py CARPETA   crea CARPETA/Bisel_Sound_Design_V2 y su .zip, y lo comprueba todo

No toca app/src/main/res/raw. Los sonidos aprobados de la V1 se toman de ahí tal cual y solo cambian de nivel. Lo demás se
hace aquí: golpes de madera y cristal como sumas de modos que se apagan cada uno a su paso, y aire sin resonancias.
"""
import csv,os,random,shutil,sys,wave
import numpy as np
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import sonidos as v1
from sonidos import HZ,db,eje,subida,golpe,oleada,desliza,voz,ponderado,banda,pulsos

LA=620.0
# La firma: dos notas vecinas que se abren hacia fuera, una hacia abajo y otra hacia arriba.
JUNTAS=(LA,LA*9/8)                          # 620 y 697,5 Hz
ABIERTAS=(LA*3/4,LA*5/4)                    # 465 y 775 Hz
SUELO=LA/2                                  # 310 Hz

# --- materiales ---
def modo(t,f,g,ini,ataque,caida): return g*np.sin(2*np.pi*f*(t-ini/1000))*golpe(t,ini,ataque,caida)
def modos(t,f,ini,ataque,caida,tabla): return sum(modo(t,f*r,g,ini,ataque,max(caida*c,1.5)) for r,g,c in tabla if f*r<9000)
MADERA=((1,1,1),(2,.10,.6),(3.93,.13,.22),(9.2,.02,.08))
CRISTAL=((1,1,1),(2,.09,.7),(2.76,.10,.38),(5.4,.035,.16))
def madera(t,f,ini=0,ataque=2.5,caida=25): return modos(t,f,ini,ataque,caida,MADERA)
def cristal(t,f,ini=0,ataque=5,caida=60): return modos(t,f,ini,ataque,caida,CRISTAL)
def cuerpo(t,f,ini=0,ataque=3,caida=14):
    """Golpe blando con peso: baja un poco de tono y lleva armónicos, para que se note sin graves"""
    u=np.maximum(t-ini/1000,0); return voz(f*(1+.12*np.exp(-u/.007)),(1,.42,.16,.05),t)*golpe(t,ini,ataque,caida)
def velo(t,f,ini,cima,fin,sube=0.,brillo=.25):
    """Voz sostenida que crece y se va. Los armónicos están al principio y se apagan antes que la nota, como en algo que resuena. Si crecieran con ella sonaría a trompeta"""
    fr=desliza(t,f*(1-sube),f,ini,cima); return voz(fr,(1,),t)*oleada(t,ini,cima,fin)+sum(voz(fr*k,(1,),t)*brillo/k**1.5*golpe(t,ini,(cima-ini)*.45,(fin-ini)*.22) for k in (2,3))
def ruido(n,corte,semilla):
    """Ruido que cae suavemente a partir de `corte`: aire, sin una frecuencia que suene a vocal"""
    m=n+8192; f=np.fft.rfftfreq(m,1/HZ); g=(f/350)**2/(1+(f/350)**2)/(1+(f/corte)**4)
    s=np.fft.irfft(np.fft.rfft(np.random.Generator(np.random.PCG64(semilla)).normal(size=m))*g,m)[4096:4096+n]; return s/np.sqrt((s**2).mean())
def aire(t,puntos,semilla):
    """Aire que se abre o se cierra: `puntos` son (ms, corte en Hz)"""
    cortes=(700,1200,2000,3400); lg=np.log(cortes); c=np.interp(t*1000,[p[0] for p in puntos],np.log([p[1] for p in puntos]))
    s=0
    for i,k in enumerate(cortes):
        w=np.interp(c,lg,np.eye(len(cortes))[i]); s=s+ruido(len(t),k,semilla)*np.sqrt(w)
    return s
def abre(m,l):
    """Estéreo a partir de centro y lados: en mono los lados se anulan y queda el centro"""
    return np.stack([m+l,m-l],1)
def sala(x,cuanto,semilla=5,ms=(9,14,21,29,38)):
    """Unos pocos ecos muy cortos y apagados, distintos a cada lado. No es reverberación: a los 40 ms ya no hay nada"""
    m=x.mean(1); r=np.random.Generator(np.random.PCG64(semilla)); k=np.hanning(23); k/=k.sum(); m=np.convolve(m,k,'same'); y=x.copy()
    for i,d in enumerate(ms):
        for c in (0,1):
            n=round((d+r.uniform(-2,2))*HZ/1000); y[n:,c]+=cuanto*.72**i*m[:len(m)-n]
    return y

# --- los que cambian ---
def rapido(t): return cuerpo(t,400,0,4,4.5)
def seccion(t):
    a=aire(t,((0,800),(60,2000),(130,1000)),21); b=aire(t,((0,800),(60,2000),(130,1000)),22); e=oleada(t,0,42,130)
    return abre(.30*a*e+.75*voz(desliza(t,LA*.75,LA*.79,0,90),(1,.28,.09),t)*oleada(t,0,34,122)+.28*cristal(t,LA*1.5,6,12,24),.13*b*e)
def abrir_menu(t):
    a=aire(t,((0,700),(100,2600)),31); b=aire(t,((0,700),(100,2600)),32); e=oleada(t,0,62,125)
    return abre(.27*a*e+.55*cuerpo(t,LA/2,0,3,10)+.55*voz(desliza(t,LA*.75,LA*.84,8,95),(1,.24,.08),t)*oleada(t,4,56,122),.11*b*e)
def cerrar_menu(t):
    a=aire(t,((0,2000),(70,750)),41); b=aire(t,((0,2000),(70,750)),42); e=oleada(t,0,20,82)
    return abre(.22*a*e+.42*voz(desliza(t,LA*.80,LA*.69,0,60),(1,.22,.07),t)*oleada(t,0,22,85)+.75*cuerpo(t,LA*.46,44,5,12),.08*b*e)
def activar(t):
    c=ruido(len(t),2200,51)
    return .75*madera(t,LA,0,2,8)+.10*c*golpe(t,0,1.5,2.5)+.95*madera(t,LA*1.5,21,2.5,12)+.35*cuerpo(t,LA*.75,21,3,10)+.07*c*golpe(t,21,1.5,2.5)
def favorito(t):
    m=.9*cristal(t,LA*1.25,0,4,26)+.30*cuerpo(t,LA*.625,0,4,14)+.72*cristal(t,LA*1.875,74,5,30)+.20*cristal(t,LA*1.25,74,8,34)
    return sala(abre(m,.05*cristal(t,LA*1.878,74,5,30)),.10)
def completado(t):
    m=.40*cuerpo(t,SUELO,0,7,55)+.42*cristal(t,JUNTAS[0],0,8,34)+.30*cristal(t,JUNTAS[1],14,9,24)
    m=m+.55*cristal(t,ABIERTAS[0],58,14,52)+.66*cristal(t,ABIERTAS[1],66,14,58)+.12*cristal(t,LA*2.5,80,16,34)
    return sala(abre(m,.10*cristal(t,ABIERTAS[1]*1.0015,66,14,58)),.14)

def natural_lanzar(t):
    m=.95*cuerpo(t,SUELO,0,3,17)+.40*madera(t,LA,0,2.5,15)+.75*madera(t,LA*.75,24,9,72)+.55*madera(t,LA*1.25,66,16,82)+.22*velo(t,SUELO,20,110,340,0,.35)
    return sala(abre(m+.045*aire(t,((60,800),(220,1800)),61)*oleada(t,60,150,300),.06*madera(t,LA*1.252,66,16,82)),.13)
def natural_bienvenida(t):
    m=.40*madera(t,LA*.75,0,14,95)+.35*cuerpo(t,SUELO,0,14,60)+.70*madera(t,LA*1.125,175,8,120)+.34*madera(t,LA*.75,182,10,140)
    m=m+.72*madera(t,LA*1.25,430,14,185)+.45*madera(t,SUELO,424,18,170)+.10*cristal(t,LA*2.5,446,18,130)+.34*madera(t,LA*.75,440,20,190)
    return sala(abre(m,.07*madera(t,LA*1.252,430,14,230)),.14)
def natural_completado(t):
    m=.45*cuerpo(t,SUELO,0,6,30)+.62*madera(t,LA*.75,0,7,48)+.70*madera(t,LA*1.25,62,10,55)
    return sala(abre(m,.06*madera(t,LA*1.252,62,10,55)),.12)
def expressive_completado(t):
    m=.55*cuerpo(t,SUELO,0,7,34)+.50*velo(t,LA*.75,0,75,238,.02,.7)+.46*velo(t,LA*1.125,30,105,240,.02,.5)+.28*velo(t,LA*1.875,50,120,240,.01,.3)+.12*cristal(t,LA*3,70,14,40)
    p=((0,900),(110,2600),(240,1100)); e=oleada(t,15,105,225)
    return sala(abre(m+.07*aire(t,p,75)*e,.13*velo(t,LA*1.1275,30,105,240,.02,.5)+.05*aire(t,p,76)*e),.18)
def expressive_lanzar(t):
    m=1.15*cuerpo(t,SUELO,0,3,15)+.42*velo(t,SUELO,12,95,330,.02,.8)+.58*velo(t,LA*.75,20,130,370,.03,.7)+.46*velo(t,LA*1.125,55,165,375,.03,.5)+.28*velo(t,LA*1.875,80,195,375,.02,.3)+.12*cristal(t,LA*3,105,22,60)
    p=((60,900),(200,3000),(370,1200)); e=oleada(t,45,165,330)
    l=.16*velo(t,LA*1.1275,55,165,375,.07,.5)+.16*velo(t,LA*.7515,20,130,370,.06,.7)+.09*aire(t,p,72)*e
    return sala(abre(m+.11*aire(t,p,71)*e,l),.20)
def expressive_bienvenida(t):
    m=.26*velo(t,SUELO,0,170,760,0,.8)+.42*cristal(t,LA*1.125,0,22,130)+.50*cristal(t,LA*.75,150,16,200)
    m=m+.46*velo(t,LA*.75,170,430,1160,.02,.6)+.44*velo(t,LA*1.25,260,540,1170,.03,.5)+.28*velo(t,LA*1.875,330,640,1170,.02,.25)+.26*cristal(t,LA*2.5,560,26,170)+.12*cristal(t,LA*3.75,610,30,130)+.20*velo(t,SUELO,380,620,1100,0,.8)
    p=((0,800),(560,2600),(1180,900)); e=oleada(t,60,520,1080)
    l=.15*velo(t,LA*1.253,260,540,1170,.03,.5)+.14*velo(t,LA*.7512,170,430,1160,.02,.6)+.05*aire(t,p,82)*e
    return sala(abre(m+.055*aire(t,p,81)*e,l),.22)
def signature_lanzar(t):
    # Las dos notas juntas se abren: una puerta. La confirmación va delante, seca.
    m=1.35*cuerpo(t,SUELO,0,2.5,16)+.45*madera(t,LA,0,2,12)+.36*cristal(t,JUNTAS[0],20,9,40)+.26*cristal(t,JUNTAS[1],30,10,34)
    m=m+.44*velo(t,ABIERTAS[0],56,150,365,.02,.55)+.30*cristal(t,ABIERTAS[0],58,14,70)+.42*velo(t,ABIERTAS[1],66,165,368,-.02,.45)+.44*cristal(t,ABIERTAS[1],70,14,80)+.26*velo(t,SUELO,20,120,330,0,.8)+.18*cristal(t,LA*2.5,110,20,62)
    p=((50,800),(190,2600),(360,1000)); e=oleada(t,50,160,320)
    l=.15*velo(t,ABIERTAS[1]*1.002,66,165,368,-.02,.45)+.06*aire(t,p,92)*e
    return sala(abre(m+.075*aire(t,p,91)*e,l),.17)
def signature_bienvenida(t):
    m=.34*cristal(t,JUNTAS[0],0,16,120)+.24*cuerpo(t,SUELO,0,14,60)                                     # aparece
    m=m+.52*madera(t,JUNTAS[0],150,6,80)+.46*cristal(t,JUNTAS[1],176,9,125)                              # se reconoce
    m=m+.32*velo(t,ABIERTAS[0],300,520,1100,.01,.55)+.46*cristal(t,ABIERTAS[0],330,14,190)               # se abre
    m=m+.66*cristal(t,ABIERTAS[1],360,14,220)+.24*velo(t,ABIERTAS[1],320,560,1120,-.01,.35)+.24*velo(t,SUELO,260,500,1000,0,.8)+.30*cuerpo(t,SUELO,328,12,90)
    m=m+.24*cristal(t,LA*2.5,620,20,170)+.16*cristal(t,LA*1.5,640,26,170)+.07*cristal(t,LA*3.75,634,24,120)                               # y descansa con luz
    p=((200,800),(520,2300),(1100,900)); e=oleada(t,220,520,1040)
    l=.12*velo(t,ABIERTAS[1]*1.002,320,560,1120,-.01,.35)+.10*velo(t,ABIERTAS[0]*.9985,300,520,1100,.01,.55)+.07*cristal(t,LA*2.504,620,20,170)+.03*aire(t,p,102)*e
    return sala(abre(m+.04*aire(t,p,101)*e,l),.18)

# acción: (nombre, nivel respecto a aceptar, ms o nada si es el de la V1, síntesis)
V2=[
 ('mover_1','Mover 1',-7.2,None,None),('mover_2','Mover 2',-7.2,None,None),('mover_3','Mover 3',-7.2,None,None),
 ('rapido','Rápido',-11.2,21,rapido),('seccion','Sección',-2,130,seccion),('aceptar','Aceptar',0,None,None),('volver','Volver',-3,None,None),
 ('abrir_menu','Abrir menú',-3,125,abrir_menu),('cerrar_menu','Cerrar menú',-4,100,cerrar_menu),('activar','Activar',-3,70,activar),
 ('desactivar','Desactivar',-4,None,None),('favorito','Favorito',0,172,favorito),('tope','Tope',-5,None,None),('error','Error',-1,None,None),
 ('completado','Completado',0,240,completado),('lanzar','Lanzar',1,370,signature_lanzar),('bienvenida','Bienvenida',1,1140,signature_bienvenida)]
PROPUESTAS={'Natural':(natural_lanzar,350,natural_bienvenida,1080,natural_completado),'Expressive':(expressive_lanzar,380,expressive_bienvenida,1180,expressive_completado),'Signature':(signature_lanzar,370,signature_bienvenida,1140,completado)}
MARGEN={'rapido':(16,24),'seccion':(110,150),'aceptar':(75,95),'volver':(70,90),'abrir_menu':(100,145),'cerrar_menu':(75,105),'activar':(60,80),'desactivar':(50,70),
 'favorito':(140,190),'tope':(50,60),'error':(150,170),'completado':(180,260),'lanzar':(300,400),'bienvenida':(900,1200),'mover_1':(30,38),'mover_2':(30,38),'mover_3':(30,38)}

# --- nivel ---
def canales(x): return x if x.ndim==2 else x[:,None]
def nivel(x):
    """dBA de la ventana de 125 ms más fuerte: lo corto pesa menos que lo largo, como en el oído. En estéreo, media de los dos canales"""
    x=canales(x); n=HZ//8; e=sum(ponderado(x[:,c])**2 for c in range(x.shape[1]))/x.shape[1]
    s=np.cumsum(np.concatenate([np.zeros(n+1),e,np.zeros(n)])); return db(np.sqrt((s[n:]-s[:-n]).max()/n))
REF=nivel(v1.leer('ui_aceptar')/32768)
def crear(f,ms,rel):
    t=eje(ms); x=np.asarray(f(t),float); b=np.minimum(subida(t,.8),subida(t[::-1],min(ms*.3,max(30,ms*.14)))); b=b if x.ndim==1 else b[:,None]
    x=x*b; x=x-b*x.sum(0)/b.sum(0)
    return x*10**((REF+rel-nivel(x))/20)
def conservado(n,rel):
    x=v1.leer('ui_'+n)/32768; return x if rel==0 else x*10**((REF+rel-nivel(x))/20)
def guarda(ruta,x,bits):
    os.makedirs(os.path.dirname(ruta),exist_ok=True); x=canales(x)
    if bits==16: d=np.round(x*32768).clip(-32768,32767).astype('<i2').tobytes()
    else: d=np.round(x*2**23).clip(-2**23,2**23-1).astype('<i4').reshape(-1,1).view('u1').reshape(-1,4)[:,:3].tobytes()
    with wave.open(ruta,'wb') as w: w.setnchannels(x.shape[1]); w.setsampwidth(bits//8); w.setframerate(HZ); w.writeframes(d)

# --- medidas ---
def mide(n,x):
    c=canales(x); m=c.mean(1); p=np.abs(c).max(); e=np.abs(m)
    r={'archivo':n,'canales':c.shape[1],'ms':len(c)*1000/HZ,'pico_dBFS':db(p),'nivel_dBA':nivel(x),'respecto_a_aceptar_dB':nivel(x)-REF,'centro_Hz':v1.centro(m),
       'bajo_120_Hz_%':100*banda(m,0,120),'de_2_a_5_kHz_%':100*banda(m,2000,5000),'sobre_8_kHz_%':100*banda(m,8000,HZ/2),'altavoz_pequeno_dB':-v1.altavoz(m),
       'perdida_en_mono_dB':nivel(m)-nivel(x),'correlacion':float(np.corrcoef(c.T)[0,1]) if c.shape[1]==2 else 1.0,'empieza_ms':float((e>.1*e.max()).argmax()*1000/HZ),
       'continua':float(np.abs(c.mean(0)).max()/p),'salto_final':float(np.abs(c[-HZ//1000:]).max()/p)}
    r['pulsos']=pulsos(m); return r
def fallos(n,r):
    a,b=MARGEN[n.split('/')[-1]]; o=[]
    for bien,t in ((a<=r['ms']<=b,'duración'),(r['pico_dBFS']<=-3,'pico'),(r['bajo_120_Hz_%']<3,'graves'),(r['sobre_8_kHz_%']<1,'agudos'),(r['de_2_a_5_kHz_%']<15,'zona de 2 a 5 kHz'),
        (r['altavoz_pequeno_dB']>-6.5,'altavoz pequeño'),(r['perdida_en_mono_dB']>-1.5,'mono'),(r['correlacion']>.5,'fase'),(r['empieza_ms']<(30 if 'bienvenida' in n else 12),'arranque lento'),(r['continua']<.002,'continua'),(r['salto_final']<.05,'corte')):
        if not bien: o.append(t)
    if 'favorito' in n and r['pulsos']!=2: o.append('no son dos pulsos')
    return o

# --- lo que decide la app, igual que Mezclador.kt y Repeticion.kt ---
def espera(lleva): return 300 if lleva<250 else 110 if lleva<1200 else 70 if lleva<2500 else 45
class Mezcla:
    """Lleva la navegación: turnos, espacio mínimo y atenuación"""
    def __init__(s,s2,semilla=1): s.s=s2; s.r=random.Random(semilla); s.toca=None; s.ultimo=None; s.seguidos=0; s.baja=0.; s.cual=None; s.confirmo=-1e9
    def mueve(s,ms,mantenida):
        hueco=1e9 if s.ultimo is None else ms-s.ultimo; s.ultimo=ms
        s.seguidos=s.seguidos+1 if hueco<=400 else 1
        s.baja=max(0,s.baja-max(0,hueco-150)*.006)
        meta=0 if s.seguidos<=3 else 1.5 if s.seguidos<=7 else 3 if s.seguidos<=15 else 4.5
        s.baja=min(meta,s.baja+.5) if meta>s.baja else s.baja
        minimo=95+(45*min(1,s.baja/4.5) if mantenida else 0)
        if s.toca is not None and ms-s.toca<minimo or ms-s.confirmo<60: return None
        s.toca=ms; g=-s.baja+s.r.uniform(-.6,.6)
        if mantenida: return s.s['rapido']*10**(g/20)
        s.cual=s.r.choice([i for i in (1,2,3) if i!=s.cual]); return s.s[f'mover_{s.cual}']*10**(g/20)
class Pista:
    def __init__(s,s2): s.t=600.; s.notas=[]; s.s=s2; s.m=Mezcla(s2)
    def pon(s,x,ms=None):
        if x is not None: s.notas.append((s.t if ms is None else ms,x))
    def hace(s,n,luego): s.pon(s.s[n]); s.m.confirmo=s.t; s.t+=luego; return s
    def pulsa(s,veces,cada,r):
        for _ in range(veces): s.pon(s.m.mueve(s.t,False)); s.t+=cada*r.uniform(.8,1.25)
        return s
    def mantiene(s,ms,luego=350):
        a=s.t; k=False
        while s.t-a<ms: s.pon(s.m.mueve(s.t,k)); s.t+=espera(s.t-a); k=True
        s.t+=luego; return s
    def calla(s,ms): s.t+=ms; return s
    def suma(s,cola=700):
        y=np.zeros((round((s.t+cola)*HZ/1000)+HZ*2,2))
        for ms,x in s.notas: i=round(ms*HZ/1000); y[i:i+len(x)]+=canales(x)
        return y[:round((s.t+cola)*HZ/1000)]

def usos(s):
    r=random.Random(7); P=lambda:Pista(s); o={}
    o['Navigation_Normal']=P().pulsa(9,420,r).calla(500).hace('seccion',900).pulsa(6,380,r).hace('aceptar',800).hace('volver',900).pulsa(5,420,r).hace('tope',900)
    o['Navigation_Fast']=P().pulsa(14,150,r).calla(500).pulsa(10,125,r).calla(500).pulsa(18,110,r).hace('aceptar',900)
    # Más de un minuto seguido: tramos mantenidos de varias duraciones, con las pausas de quien busca un juego.
    p=P(); a=p.t
    while p.t-a<72_000: p.mantiene(r.choice((900,1800,3500,6000)),r.choice((250,500,900))); p.pulsa(r.choice((1,2,4)),r.choice((180,320)),r)
    o['Navigation_Sustained']=p
    p=P()
    for _ in range(4): p.hace('abrir_menu',650).pulsa(3,330,r).hace('cerrar_menu',750)
    o['Menu_Interaction']=p.hace('abrir_menu',650).pulsa(2,330,r).hace('aceptar',800)
    p=P().hace('abrir_menu',600).pulsa(3,340,r).hace('aceptar',600)
    for _ in range(4): p.hace('activar',430).hace('desactivar',480)
    for _ in range(3): p.pulsa(1,350,r).hace('activar',480)
    o['Settings_Interaction']=p.hace('error',800).hace('volver',600).hace('cerrar_menu',700)
    o['Launch_Experience']=P().pulsa(4,400,r).calla(300).hace('lanzar',2200).pulsa(3,380,r).hace('lanzar',1500)
    p=P().hace('bienvenida',2000).pulsa(7,400,r).calla(400).hace('seccion',800).pulsa(4,380,r).hace('seccion',900).mantiene(4200,600).pulsa(3,300,r).calla(400)
    p.hace('abrir_menu',650).pulsa(3,340,r).hace('aceptar',700).pulsa(2,340,r).hace('activar',650).hace('desactivar',650).hace('activar',700).hace('volver',600).hace('cerrar_menu',900)
    p.pulsa(5,360,r).calla(200).hace('favorito',900).mantiene(2600,300).hace('tope',800).pulsa(4,380,r).calla(300).hace('completado',1200).pulsa(3,400,r).calla(400)
    o['Full_Session']=p.hace('lanzar',1500)
    return {n:p.suma() for n,p in o.items()}
def hilera(filas,pausa=450,entre=1000):
    """Cada fila son sonidos seguidos. Devuelve la pista y a qué segundo empieza cada fila"""
    y=[np.zeros((HZ//2,2))]; marcas=[]; n=HZ//2
    def mete(a):
        nonlocal n; y.append(a); n+=len(a)
    for f in filas:
        marcas.append(n/HZ)
        for x in f: mete(canales(x)*np.ones((1,2))); mete(np.zeros((round(pausa*HZ/1000),2)))
        mete(np.zeros((round((entre-pausa)*HZ/1000),2)))
    return np.concatenate(y),marcas
def reloj(s): return '%d:%04.1f'%(s//60,s%60)

def todo():
    """Los sonidos finales y las tres propuestas"""
    s={n:conservado(n,rel) if f is None else crear(f,ms,rel) for n,_,rel,ms,f in V2}
    return s,{q:{'lanzar':crear(l,a,1),'bienvenida':crear(b,c,1),'completado':crear(f,240,0)} for q,(l,a,b,c,f) in PROPUESTAS.items()}
def paquete(destino):
    raiz=os.path.join(destino,'Bisel_Sound_Design_V2'); assert not os.path.exists(raiz),raiz+' ya existe'
    D=lambda *p:os.path.join(raiz,*p); s,prop=todo(); medidas=[]; mal=0
    for n,*_ in V2: os.makedirs(D('01_Original_V1'),exist_ok=True); shutil.copy(v1.ruta('ui_'+n),D('01_Original_V1'))
    shutil.copy(v1.__file__,D('01_Original_V1'))
    for i,(n,*_) in enumerate(V2,1):
        for b,c in ((24,'Master_24bit'),(16,'App_16bit')): guarda(D('02_Individual_V2',c,f'ui_{n}.wav'),s[n],b)
    for q,p in prop.items():
        for n,x in p.items(): guarda(D('03_Identity_Proposals',q,f'{q}_{n}.wav'),x,24)
    c=[s['completado'],prop['Signature']['lanzar'],prop['Signature']['bienvenida']]
    guarda(D('03_Identity_Proposals','Signature','Signature_tres_juntos.wav'),hilera([c],700)[0],24)
    originales={n:v1.leer('ui_'+n)/32768 for n,*_ in V2}
    pistas={}
    pistas['Bisel_V1_vs_V2'],mv=hilera([f for n,*_ in V2 for f in ([originales[n]]*2,[s[n]]*2)],400,1000)
    pistas['Bisel_V2_Full_Preview'],mp=hilera([[s[n]]*2 for n,*_ in V2])
    pistas['Bisel_Identity_ABC'],ma=hilera([[p[k]]*2 for k in ('lanzar','bienvenida') for p in prop.values()]+[c],500,1400)
    for n,x in pistas.items(): guarda(D('04_Comparisons',n+'.wav'),x,16)
    u=usos(s)
    # La misma sesión, con las mismas pulsaciones, cambiando solo los tres sonidos de identidad.
    for q,p in prop.items(): u['Full_Session_'+q]=usos({**s,**p})['Full_Session']
    del u['Full_Session']
    for n,x in u.items(): guarda(D('05_Real_Usage',n+'.wav'),x,16)
    for q,lista in (('V1',originales),('V2',s),*((q,p) for q,p in prop.items())):
        for n,x in lista.items():
            r=mide(q+'/'+n,x); f=fallos(q+'/'+n,r) if q!='V1' else []; r['resultado']='bien' if not f else 'MAL: '+', '.join(f); mal+=len(f); medidas.append(r)
    for n,x in {**pistas,**u}.items():
        p=db(np.abs(x).max()); mal+=p>-1
        if p>-1: print('  FALLO mezcla',n,p)
    os.makedirs(D('06_Technical_Report'),exist_ok=True)
    with open(D('06_Technical_Report','measurements.csv'),'w',newline='') as a:
        w=csv.DictWriter(a,medidas[0]); w.writeheader(); w.writerows({k:round(v,3) if isinstance(v,float) else v for k,v in r.items()} for r in medidas)
    marcas={'vs':mv,'preview':mp,'abc':ma}; return raiz,medidas,{**pistas,**u},marcas,mal

CAMBIOS={
 'mover_1':'El mismo sonido, 2 dB más bajo.','mover_2':'El mismo sonido, 2 dB más bajo.','mover_3':'El mismo sonido, 2 dB más bajo.',
 'rapido':'Rehecho: un golpe blando de 21 ms, sin arista al empezar y 4 dB por debajo de mover.','seccion':'Rehecho: aire sin resonancias y un cuerpo cálido casi quieto, en vez del barrido de una nota.',
 'aceptar':'Sin tocar. Es la referencia de nivel.','volver':'El mismo sonido; solo cambia el nivel.','abrir_menu':'Rehecho: toque apagado al principio y aire que se abre. Se quita la banda estrecha que sonaba a vocal.',
 'cerrar_menu':'Rehecho con su propia forma, un 20 % más corto que abrir: aire que se recoge y cierre blando. No es abrir al revés.','activar':'Rehecho: dos pasos de un mecanismo, con cuerpo en medios. El centro del espectro baja de 1600 a 833 Hz.',
 'desactivar':'El mismo sonido; solo cambia el nivel.','favorito':'Refinado: dos pulsos a distancia de quinta (775 y 1162 Hz), de cristal apagado. El segundo, más ligero.','tope':'El mismo sonido; solo cambia el nivel.','error':'El mismo sonido; solo cambia el nivel.',
 'completado':'Rehecho: las dos notas de la firma se abren sobre un golpe cálido.','lanzar':'Desde cero, en tres propuestas. Aquí, Signature.','bienvenida':'Desde cero, en tres propuestas. Aquí, Signature.'}
def informe(raiz,medidas,pistas,marcas):
    D=lambda *p:os.path.join(raiz,*p); m={r['archivo']:r for r in medidas}; nombres=[(n,t) for n,t,*_ in V2]
    def pon(ruta,texto):
        with open(ruta,'w',encoding='utf-8') as a: a.write(texto.strip()+'\n')
    abc=marcas['abc']; filas=[f'| {reloj(a)} | {q} | {k} |' for a,(q,k) in zip(abc,[(q,k) for k in ('Lanzar','Bienvenida') for q in ('A · Natural','B · Expressive','C · Signature')]+[('C · Signature','Completado, lanzar y bienvenida juntos')])]
    pon(D('README.md'),f"""# Bisel · Sonidos V2, para escuchar

Son muestras para decidir. **No están en la app y no se publican hasta que Aldo dé el visto bueno.**

## Por dónde empezar

1. `04_Comparisons/Bisel_Identity_ABC.wav`: elegir entre A, B y C.
2. `04_Comparisons/Bisel_V1_vs_V2.wav`: cada acción, la V1 dos veces y la V2 dos veces.
3. `05_Real_Usage/Navigation_Sustained.wav`: {reloj(len(pistas['Navigation_Sustained'])/HZ)} de navegación seguida, para saber si cansa.
4. `05_Real_Usage/Full_Session_Natural.wav`, `_Expressive` y `_Signature`: la misma sesión entera con cada identidad.

Si puede ser, en la Thor y en la Portal, con su altavoz.

## Las tres propuestas

En `Bisel_Identity_ABC.wav` cada sonido se oye dos veces.

| Minuto | Propuesta | Sonido |
|---|---|---|
"""+'\n'.join(filas)+"""

- **A · Natural:** golpes suaves de madera, sin fondo sostenido.
- **B · Expressive:** voces que crecen, más aire y más anchura.
- **C · Signature:** golpe preciso delante y profundidad detrás. Dos notas vecinas se abren hacia fuera, una hacia abajo y otra hacia arriba. Completado hace el mismo gesto en pequeño.

Cada propuesta tiene su propio completado.

**En las demás simulaciones y en `02_Individual_V2` se usa C · Signature, de forma provisional.**

## Minutos de las comparativas

| Sonido | V1 | V2 | En Full_Preview |
|---|---|---|---|
"""+'\n'.join(f"| {t} | {reloj(marcas['vs'][2*i])} | {reloj(marcas['vs'][2*i+1])} | {reloj(marcas['preview'][i])} |" for i,(n,t) in enumerate(nombres))+"""

## Carpetas

- `01_Original_V1`: los 17 originales y el programa que los hizo, sin cambios. No falta ninguno.
- `02_Individual_V2`: `Master_24bit` (48 kHz, 24 bits) y `App_16bit`, listos para la app. Cada uno se puede cambiar o recuperar por separado.
- `03_Identity_Proposals`: lanzar, bienvenida y completado de cada propuesta, y los tres sonidos de Signature juntos.
- `06_Technical_Report`: medidas, cambios y lo que falta por probar.

Todo es síntesis original: ni grabaciones, ni muestras, ni melodías de nadie. Se rehace con `herramientas/sonidos_v2.py`.
""")
    pon(D('06_Technical_Report','CHANGELOG.md'),"""# Cambios de la V1 a la V2

La diferencia de nivel es la de los archivos, medida en ventanas de 125 ms con la curva A.

| Sonido | Qué cambia | ms V1 | ms V2 | Nivel V2 respecto a V1 |
|---|---|---:|---:|---:|
"""+'\n'.join(f"| {t} | {CAMBIOS[n]} | {m['V1/'+n]['ms']:.0f} | {m['V2/'+n]['ms']:.0f} | {m['V2/'+n]['nivel_dBA']-m['V1/'+n]['nivel_dBA']:+.1f} dB |" for n,t in nombres)+"""

Los sonidos conservados salen del archivo de la V1 multiplicado por una ganancia, sin volver a sintetizarlos.

## Reglas de navegación, en Mezclador.kt

- Un toque suelto y varios seguidos usan mover, sin repetir la misma variante dos veces y con ±0,6 dB al azar. Rápido queda para el botón mantenido.
- Desde la cuarta repetición baja 1,5 dB; desde la octava, 3; desde la decimosexta, 4,5. Se llega de medio en medio decibelio y se recupera a 6 dB por segundo al parar.
- Entre dos sonidos pasan al menos 95 ms, y hasta 140 al mantener pulsado. Ni la selección ni la vibración dependen de eso.
- Tras una confirmación, la navegación calla 60 ms. Los errores seguidos suenan como mucho cada 250 ms.
""")
    c=lambda r:f"| {r['archivo']} | {r['canales']} | {r['ms']:.0f} | {r['pico_dBFS']:.1f} | {r['respecto_a_aceptar_dB']:+.1f} | {r['centro_Hz']:.0f} | {r['altavoz_pequeno_dB']:.1f} | {r['perdida_en_mono_dB']:.1f} | {r['empieza_ms']:.1f} | {r['resultado']} |"
    pon(D('06_Technical_Report','AUDIO_QA.md'),"""# Control técnico de la V2

**Nadie ha escuchado estos sonidos.** Se han hecho mirando medidas y espectrogramas. Si son cálidos, prémium o reconocibles lo decide quien los oiga: por eso las notas del encargo (≥ 9) están sin puntuar.

## Medidas

| Archivo | Canales | ms | Pico (dBFS) | Respecto a aceptar (dB) | Centro (Hz) | Altavoz pequeño (dB) | En mono (dB) | Empieza (ms) | Resultado |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---|
"""+'\n'.join(c(r) for r in medidas if r['archivo'][:2]!='V1')+"""

Todas las columnas, también las de la V1, están en `measurements.csv`.

- **Nivel:** energía con la curva A en la ventana de 125 ms más fuerte. Lo corto pesa menos que lo largo, como en el oído. Es una aproximación, no una escucha.
- **Altavoz pequeño:** lo que se pierde en uno supuesto, con un corte de 12 dB por octava bajo 500 Hz. No es el de la Thor ni el de la Portal.
- **Empieza:** cuándo se llega al 10 % del pico. No incluye lo que tarda la consola en sonar.

## Niveles

Están dentro de los archivos: al ponerlos en la app, cada uno se reproduce solo con el volumen elegido. Siguen la tabla del encargo salvo en dos casos en que se contradecía:

- **Mover, −7,2 dB y no −6:** así queda 2 dB por debajo de la V1, que es la otra petición.
- **Rápido, −11,2 dB y no −10:** así queda 4 dB por debajo de mover.

## Comprobado

| Comprobación | Cómo | Resultado |
|---|---|---|
| Saturación y cortes | Pico, extremos y componente continua de cada archivo | bien |
| Duraciones pedidas | Medidas | bien |
| Graves, zona de 2 a 5 kHz y agudos | Reparto de energía | bien |
| Suma en mono y fase | Pérdida de nivel y correlación entre canales | bien |
| Mezclas sin saturar | Pico de las tres comparativas y las nueve simulaciones, por debajo de −1 dBFS | bien |
| Reglas de navegación | Pruebas automáticas de `Mezclador.kt` | bien |

Las simulaciones aplican en Python las mismas reglas que la app, con sus tiempos de repetición (300, 110, 70 y 45 ms). No son grabaciones de Bisel.

## Pendiente, solo se puede hacer con la consola

| Prueba | Thor | Portal |
|---|---|---|
| Altavoces al 10, 25, 50 y 75 % | pendiente | pendiente |
| Auriculares por cable y Bluetooth | pendiente | pendiente |
| Ruido o doble sonido con las dos pantallas | pendiente | no aplica |
| Biblioteca grande, mantener la cruceta y táctil | pendiente | pendiente |
| Diez minutos navegando y bajar a cero: no debe quedar nada sonando | pendiente | pendiente |
| Abrir un juego y volver: sin retraso y sin repetir la bienvenida | pendiente | pendiente |
| Volver de la suspensión, cambiar de tema, sonidos importados y de Cocoon | pendiente | pendiente |
| Tiempo entre imagen, sonido y vibración (se busca menos de 10 ms) | sin medir | sin medir |

Estas pruebas, salvo la de altavoces y auriculares, necesitan los sonidos ya conectados a Bisel.

## Prueba que se puede hacer ya

1. Copia `04_Comparisons` y `05_Real_Usage` a la consola.
2. Al 25 % y al 50 %, escucha `Bisel_Identity_ABC.wav` y apunta A, B o C.
3. Escucha `Navigation_Sustained.wav` entero. Apunta en qué minuto molesta, si molesta.
4. Al 10 %, abre `Launch_Experience.wav`: lanzar tiene que reconocerse.
""")

if __name__=='__main__':
    if len(sys.argv)!=2 or sys.argv[1].startswith('-'): sys.exit(__doc__)
    raiz,medidas,pistas,marcas,mal=paquete(sys.argv[1])
    if not mal: informe(raiz,medidas,pistas,marcas); shutil.make_archive(raiz,'zip',sys.argv[1],'Bisel_Sound_Design_V2')
    for r in medidas:
        if r['archivo'][:2]!='V1': print('%-22s %d can %6.0f ms pico %5.1f rel %5.1f centro %5.0f 2-5k %4.1f%% alt %4.1f mono %4.1f corr %.2f ini %4.1f %s'%(r['archivo'],r['canales'],r['ms'],r['pico_dBFS'],r['respecto_a_aceptar_dB'],r['centro_Hz'],r['de_2_a_5_kHz_%'],r['altavoz_pequeno_dB'],r['perdida_en_mono_dB'],r['correlacion'],r['empieza_ms'],r['resultado']))
    for n,x in pistas.items(): print('%-24s %s pico %.1f dBFS'%(n,reloj(len(x)/HZ),db(np.abs(x).max())))
    for k,v in marcas.items(): print(k,' '.join(map(reloj,v)))
    print('Fallos:',mal); sys.exit(1 if mal else 0)
