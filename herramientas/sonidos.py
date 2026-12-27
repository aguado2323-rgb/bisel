"""Sonidos de la interfaz, hechos por síntesis. Solo necesita numpy.

  python3 herramientas/sonidos.py              los escribe en herramientas/v1 y los comprueba
  python3 herramientas/sonidos.py --comprobar  solo comprueba los que ya están; sale con 1 si algo falla

Es la V1, guardada para poder volver a ella. Los que lleva la app los hace sonidos_v21.py.
Todo sale de sumas de senos y de ruido con semilla fija: no hay ninguna grabación ni muestra ajena.
Las notas son proporciones sencillas de 620 Hz, la nota de mover.wav y aceptar.wav.
"""
import os,sys,wave
import numpy as np
RAW=os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),'app','src','main','res','raw')
V1=os.path.join(os.path.dirname(os.path.abspath(__file__)),'v1')
HZ=48000
LA=620.0                                    # nota base de la familia
VENTANA=50                                  # ms sobre los que se mide el nivel
TOL_MS,TOL_DB,TOL_VARIANTES=2.0,1.0,0.5
PICO_MAX=-3.0                               # dBFS

# --- piezas de síntesis ---
def eje(ms): return np.arange(round(ms*HZ/1000))/HZ
def subida(t,ms): return .5-.5*np.cos(np.pi*np.clip(t*1000/ms,0,1))
def golpe(t,ini,ataque,caida):
    """Envolvente de toque: sube suave en `ataque` ms y cae con constante `caida` ms"""
    u=t-ini/1000
    return np.where(u<0,0,subida(u,ataque)*np.exp(-np.maximum(u*1000-ataque,0)/caida))
def oleada(t,ini,cima,fin):
    """Envolvente que crece hasta `cima` y se recoge hasta `fin` (ms), sin aristas"""
    m=t*1000
    return np.where(m<cima,subida(t-ini/1000,cima-ini),.5+.5*np.cos(np.pi*np.clip((m-cima)/(fin-cima),0,1)))
def desliza(t,a,b,ini,fin):
    """Frecuencia que va de a hasta b entre ini y fin (ms), en escala musical"""
    return a*(b/a)**subida(t-ini/1000,fin-ini)
def voz(f,arm=(1,),t=None):
    """Seno de frecuencia f (fija o cambiante) con la amplitud de cada armónico"""
    fase=2*np.pi*np.cumsum(np.broadcast_to(f,t.shape))/HZ
    return sum(a*np.sin(k*fase) for k,a in enumerate(arm,1) if a)
def aire(t,f,ancho,semilla):
    """Ruido suave centrado en f, que puede moverse: ruido grave multiplicado por dos portadoras"""
    r=np.random.Generator(np.random.PCG64(semilla)); n=len(t); m=8192+n
    fr=np.fft.rfftfreq(m,1/HZ); g=np.exp(-.5*(fr/ancho)**2)
    a,b=(np.fft.irfft(np.fft.rfft(r.uniform(-1,1,m))*g,m)[4096:4096+n] for _ in range(2))
    fase=2*np.pi*np.cumsum(np.broadcast_to(f,t.shape))/HZ
    s=(a*np.cos(fase)+b*np.sin(fase))/(a**2+b**2+.2*(a**2+b**2).mean())**.35   # sin picos sueltos
    return s/np.sqrt((s**2).mean())

# --- los sonidos ---
def tic(ms,nota,arm,caida):
    t=eje(ms); return voz(nota*(1+.10*np.exp(-t/.003)),arm,t)*golpe(t,0,2,caida)
def seccion(t):
    return voz(desliza(t,LA,LA*1.5,10,105),(1,.22,.05),t)*oleada(t,0,45,150)
def aceptar(t):
    return .75*voz(LA,(1,.25,.06),t)*golpe(t,0,2,11)+voz(LA*1.5,(1,.2,.04),t)*golpe(t,26,3,17)
def volver(t):
    return voz(desliza(t,LA*.75,LA*.625,0,40),(1,.55,.28,.08),t)*golpe(t,0,2.5,19)
def abrir_menu(t):
    return (.45*aire(t,desliza(t,700,1700,0,110),260,11)+.35*voz(desliza(t,LA,LA*1.5,0,100),(1,.1),t))*oleada(t,0,55,130)
def cerrar_menu(t):
    return .42*aire(t,desliza(t,1700,650,0,75),240,12)*oleada(t,0,42,92)+.6*voz(desliza(t,LA*1.25,LA,20,70),(1,.2),t)*oleada(t,15,68,100)
def activar(t):
    return .7*voz(LA*2,(1,.10),t)*golpe(t,0,2,12)+.75*voz(LA*3,(1,.05),t)*golpe(t,20,2.5,12)+.16*voz(LA*4,(1,),t)*golpe(t,32,3,9)
def desactivar(t):
    return voz(desliza(t,LA,LA*.75,0,25),(1,.18),t)*golpe(t,0,4,12)+.20*aire(t,700,320,13)*golpe(t,0,4,8)
def favorito(t):
    a=(1,.16,.03); return .85*voz(LA*1.5,a,t)*golpe(t,0,3,17)+voz(LA*1.875,a,t)*golpe(t,85,3,20)
def tope(t):
    # hueco: solo armónicos impares, como un tubo cerrado
    return voz(LA*.5*(1+.12*np.exp(-t/.004)),(1,0,.62,0,.22),t)*golpe(t,0,2,10)
def error(t):
    a=(1,.7,.4,.12); return voz(LA*.5625,a,t)*golpe(t,0,5,17)+.95*voz(LA*.5,a,t)*golpe(t,80,5,19)
def completado(t):
    # la cuarta baja a la tercera sobre un acorde quieto: descansa sin ser una melodía
    e=golpe(t,0,14,75); a=(1,.25,.08)
    return .5*voz(LA*.5,(1,.6,.3),t)*e+.35*voz(LA,a,t)*e+.8*voz(desliza(t,LA*4/3,LA*1.25,45,95),a,t)*e+.35*voz(LA*1.5,a,t)*golpe(t,55,25,65)
def lanzar(t):
    # quintas abiertas que se ensanchan a la vez, con un poco de aire
    e=oleada(t,0,95,320)
    return (.5*voz(desliza(t,LA*.375,LA*.5,0,110),(1,.6,.35),t)+.7*voz(desliza(t,LA*.75,LA,0,120),(1,.25,.08),t)
        +.45*voz(desliza(t,LA*1.125,LA*1.5,0,130),(1,.15),t))*e+.35*voz(LA*2,(1,.1),t)*oleada(t,70,160,320)+.14*aire(t,desliza(t,700,2200,0,180),350,14)*oleada(t,0,120,300)
def bienvenida(t):
    # un solo acorde que florece: las voces entran solapadas, sin notas sueltas que seguir
    def v(k,g,ini,cima): return g*voz(LA*k,(1,.3,.1),t)*oleada(t,ini,cima,1000)
    return v(.5,.5,0,260)+v(.7515,.5,40,330)+v(.9985,.35,90,400)+v(1.0015,.35,90,400)+v(1.25,.3,170,470)+v(1.5,.22,240,540)+.07*aire(t,desliza(t,700,1900,0,520),350,15)*oleada(t,0,360,850)

# nombre: (acción, ms, nivel buscado en dBA, síntesis). De más discreto a más presente:
# navegación, secundarios, confirmaciones. El error queda por debajo de aceptar para no alarmar.
SONIDOS={
 'ui_mover_1':('mover el foco',35,-25,lambda t:tic(35,LA,(1,.22,.05),7.5)),
 'ui_mover_2':('mover el foco',35,-25,lambda t:tic(35,LA*2**(30/1200),(1,.17,.04),7.5)),
 'ui_mover_3':('mover el foco',35,-25,lambda t:tic(35,LA*2**(-30/1200),(1,.27,.06),7.5)),
 'ui_rapido':('mover el foco muy deprisa',22,-29,lambda t:tic(22,LA*.75,(1,.10),5)),
 'ui_seccion':('cambiar de sección',150,-23,seccion),
 'ui_aceptar':('aceptar',90,-20,aceptar),
 'ui_volver':('volver',85,-22,volver),
 'ui_abrir_menu':('abrir un menú',130,-23,abrir_menu),
 'ui_cerrar_menu':('cerrar un menú',100,-23,cerrar_menu),
 'ui_activar':('activar un ajuste',75,-22,activar),
 'ui_desactivar':('desactivar un ajuste',65,-23,desactivar),
 'ui_favorito':('marcar un favorito',180,-20,favorito),
 'ui_tope':('llegar al final',55,-24,tope),
 'ui_error':('algo no se puede hacer',160,-21,error),
 'ui_completado':('tarea terminada',220,-19,completado),
 'ui_lanzar':('abrir un juego',320,-18,lanzar),
 'ui_bienvenida':('bienvenida, opcional',1000,-19,bienvenida),
}

# --- medidas ---
def db(v): return 20*np.log10(max(float(v),1e-9))
def ponderado(x):
    """La señal con la curva A, que imita la sensibilidad del oído (con silencio alrededor)"""
    y=np.concatenate([np.zeros(4800),x,np.zeros(4800)]); f2=np.fft.rfftfreq(len(y),1/HZ)**2
    a=12194**2*f2**2/((f2+20.6**2)*np.sqrt((f2+107.7**2)*(f2+737.9**2))*(f2+12194**2))*10**(2/20)
    return np.fft.irfft(np.fft.rfft(y)*a,len(y))
def corto(x):
    """RMS mayor de todas las ventanas de VENTANA ms; lo más corto se completa con silencio"""
    n=VENTANA*HZ//1000; c=np.cumsum(np.concatenate([np.zeros(n+1),x**2,np.zeros(n)]))
    return db(np.sqrt((c[n:]-c[:-n]).max()/n))
def nivel(x): return corto(ponderado(x))
def espectro(x):
    m=1<<17; return np.fft.rfftfreq(m,1/HZ),np.abs(np.fft.rfft(x,m))**2
def centro(x):
    f,s=espectro(x); return float((f*s).sum()/s.sum())
def nota(x,a,b,lo=200,hi=6000):
    """Frecuencia más fuerte entre los milisegundos a y b"""
    p=x[round(a*HZ/1000):round(b*HZ/1000)]; f,s=espectro(p*np.hanning(len(p))); q=(f>lo)&(f<hi)
    return float(f[q][s[q].argmax()])
def centro_en(x,a,b): return centro(x[round(a*HZ/1000):round(b*HZ/1000)])
def pulsos(x):
    """Golpes separados: máximos del contorno con un valle entre ellos por debajo de un tercio"""
    n=HZ*8//1000; h=np.hanning(n); e=np.sqrt(np.convolve(x**2,h/h.sum(),'same')); e/=e.max()
    c,arriba=0,False
    for v in e:
        if not arriba and v>.5: c+=1; arriba=True
        elif arriba and v<.33: arriba=False
    return c
def cima(x):
    n=HZ//100; return float(np.convolve(x**2,np.ones(n),'same').argmax()*1000/HZ)

# lo que promete cada nombre, medido
FORMA={
 'ui_seccion':('la nota se desliza hacia arriba',lambda x:nota(x,90,150)>1.25*nota(x,0,50)),
 'ui_aceptar':('sube',lambda x:nota(x,35,90)>1.3*nota(x,0,25)),
 'ui_volver':('es grave, baja y tiene armónicos',lambda x:nota(x,0,85)<500 and nota(x,40,85)<nota(x,0,25) and agudo(x,700)>.08),
 'ui_abrir_menu':('el aire se abre',lambda x:centro_en(x,80,130)>1.25*centro_en(x,0,45)),
 'ui_cerrar_menu':('el aire se recoge',lambda x:centro_en(x,65,100)<.75*centro_en(x,0,40)),
 'ui_activar':('brilla y sube',lambda x:nota(x,25,75)>1.3*nota(x,0,18)),
 'ui_desactivar':('es mate',lambda x:centro(x)<800),
 'ui_favorito':('dos pulsos',lambda x:pulsos(x)==2),
 'ui_tope':('hueco: impares sin pares',lambda x:banda(x,840,1020)>10*banda(x,560,680)),
 'ui_error':('dos pulsos graves con armónicos',lambda x:pulsos(x)==2 and nota(x,0,160)<400 and agudo(x,500)>.2),
 'ui_completado':('un solo gesto que se apaga y resuelve',lambda x:pulsos(x)==1 and cima(x)<110 and nota(x,95,220,700,870)<.96*nota(x,0,55,700,870)),
 'ui_lanzar':('se ensancha',lambda x:pulsos(x)==1 and centro_en(x,140,320)>1.2*centro_en(x,0,70)),
 'ui_bienvenida':('un solo gesto que florece',lambda x:pulsos(x)==1 and 250<cima(x)<700),
}
def banda(x,a,b):
    f,s=espectro(x); return float(s[(f>=a)&(f<=b)].sum()/s.sum())
def altavoz(x):
    """dB que se pierden en un altavoz pequeño, supuesto como un corte de 12 dB por octava bajo 500 Hz"""
    y=np.concatenate([x,np.zeros(9600)]); u=np.fft.rfftfreq(len(y),1/HZ)/500
    return nivel(x)-nivel(np.fft.irfft(np.fft.rfft(y)*u**2/np.sqrt(1+u**4),len(y)))
def agudo(x,a): return banda(x,a,HZ/2)

# --- escribir y leer ---
def crear(nombre):
    _,ms,meta,f=SONIDOS[nombre]; t=eje(ms); n=len(t)
    borde=np.minimum(subida(t,1),subida(t[::-1],min(12,ms*.3)))
    x=f(t)*borde
    x-=borde*x.sum()/borde.sum()            # sin componente continua y con los extremos en cero
    x*=10**((meta-nivel(x))/20)
    assert np.abs(x).max()<1,nombre
    return np.round(x*32767).astype('<i2')
def ruta(nombre): return os.path.join(V1 if nombre.startswith('ui_') else RAW,nombre+'.wav')
def escribir(nombre,d):
    with wave.open(ruta(nombre),'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(HZ); w.writeframes(d.tobytes())
def leer(nombre):
    with wave.open(ruta(nombre),'rb') as w:
        if (w.getnchannels(),w.getsampwidth(),w.getframerate(),w.getcomptype())!=(1,2,HZ,'NONE'): raise ValueError('no es WAV mono de 16 bits a 48 kHz')
        return np.frombuffer(w.readframes(w.getnframes()),'<i2')
def fila(nombre,d):
    x=d/32768
    print('%-15s %7.1f ms  pico %6.1f  RMS %6.1f  nivel %6.1f dBA  centro %5.0f Hz  altavoz pequeño -%.1f dB'%(nombre,len(x)*1000/HZ,db(np.abs(x).max()),corto(x),nivel(x),centro(x),altavoz(x)))

def fallos(nombre,d):
    _,ms,meta,_=SONIDOS[nombre]; x=d/32768; r=[]; pico=np.abs(x).max(); m=HZ//1000
    def pide(bien,texto):
        if not bien: r.append(texto)
    if len(x)<2*m or pico==0: return ['vacío o en silencio']
    dur=len(x)*1000/HZ
    pide(abs(dur-ms)<=TOL_MS,'dura %.1f ms y se buscaban %d'%(dur,ms))
    pide(db(pico)<=PICO_MAX,'pico de %.1f dBFS'%db(pico))
    pide(np.abs(d.astype(int)).max()<32767,'muestras recortadas')
    pide(max(abs(x[0]),abs(x[-1]))<=.002*pico,'no empieza o no acaba en cero')
    salto=max(np.abs(np.diff(x[:m+1])).max(),np.abs(np.diff(x[-m-1:])).max())/pico
    pide(salto<=.08,'chasquido en un extremo: salto de %.3f del pico'%salto)
    pide(np.abs(x[-m:]).max()<=.05*pico,'el final se corta en vez de apagarse')
    pide(abs(x.mean())<=.001*pico,'componente continua')
    pide(abs(nivel(x)-meta)<=TOL_DB,'nivel de %.1f dBA y se buscaba %d'%(nivel(x),meta))
    pide(banda(x,250,5000)>=.95,'solo el %d%% de la energía entre 250 Hz y 5 kHz'%(100*banda(x,250,5000)))
    pide(agudo(x,6000)<=.005,'demasiado agudo')
    pide(altavoz(x)<=6,'se pierde en un altavoz pequeño: %.1f dB menos'%altavoz(x))
    if nombre in FORMA: pide(FORMA[nombre][1](x),'no cumple su descripción: '+FORMA[nombre][0])
    y=crear(nombre)                         # margen de 2 por el redondeo de otra versión de numpy
    pide(len(y)==len(d) and np.abs(y.astype(int)-d).max()<=2,'no coincide con lo que genera este programa')
    return r
def comprobar():
    mal=0; niveles={}
    for n in SONIDOS:
        try: d=leer(n); r=fallos(n,d); fila(n,d); niveles[n]=nivel(d/32768)
        except (OSError,EOFError,ValueError,wave.Error) as e: r=['no se puede leer (%s: %s)'%(type(e).__name__,e)]
        for t in r: print('  FALLO %s: %s'%(n,t)); mal+=1
    v=[niveles[n] for n in niveles if n.startswith('ui_mover_')]
    if len(v)==3 and max(v)-min(v)>TOL_VARIANTES: print('  FALLO ui_mover: %.2f dB entre variantes'%(max(v)-min(v))); mal+=1
    for n in sorted(os.listdir(V1)):
        if n.startswith('ui_') and n[:-4] not in SONIDOS: print('  FALLO %s: sobra'%n); mal+=1
    print('Fallos: %d'%mal if mal else 'Todo bien: %d sonidos'%len(SONIDOS)); return mal

if __name__=='__main__':
    if sys.argv[1:] not in ([],['--comprobar']): sys.exit(__doc__)
    if not sys.argv[1:]:
        for n in SONIDOS: escribir(n,crear(n))
    for n in ('mover','aceptar'): fila(n,leer(n))
    print(); sys.exit(1 if comprobar() else 0)
