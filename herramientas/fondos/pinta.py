import numpy as np, cv2, math, sys, os
import cairocffi as cairo
OUT='salida/'
def hx(h): h=h.lstrip('#'); return np.array([int(h[i:i+2],16) for i in (0,2,4)],np.float32)
def rgb(h): return tuple((hx(h)/255).tolist())
def ruido(w,h,celda,sem,oct=4,gan=.5):
    r=np.random.default_rng(sem); s=np.zeros((h,w),np.float32); a=1;t=0
    for o in range(oct):
        c=max(2,celda/2**o); g=r.random((int(h/c)+4,int(w/c)+4)).astype(np.float32)
        s+=a*cv2.resize(g,(int(g.shape[1]*c),int(g.shape[0]*c)),interpolation=cv2.INTER_CUBIC)[:h,:w]; t+=a; a*=gan
    return s/t
def mapa(v,paradas):
    # paradas: [(0,'#..'),(1,'#..')]
    x=np.clip(v,0,1); xs=[p for p,_ in paradas]; cs=np.array([hx(c) for _,c in paradas])
    return np.stack([np.interp(x,xs,cs[:,i]) for i in range(3)],-1).astype(np.float32)
def grano(im,k=2.2,sem=9):
    r=np.random.default_rng(sem); n=r.normal(0,k,im.shape[:2]).astype(np.float32); return im+n[...,None]
def guarda(n,im,chica):
    im=np.clip(im,0,255).astype(np.uint8); cv2.imwrite(f'{OUT}{n}{"-2" if chica else ""}.webp',im[...,::-1],[cv2.IMWRITE_WEBP_QUALITY,86])
def lienzo(w,h):
    s=cairo.ImageSurface(cairo.FORMAT_RGB24,w,h); c=cairo.Context(s); c.set_antialias(cairo.ANTIALIAS_BEST); return s,c
def aim(s):
    s.flush(); w,h=s.get_width(),s.get_height(); return np.frombuffer(bytes(s.get_data()),np.uint8).reshape(h,s.get_stride(),-1).reshape(h,-1,4)[:,:w,2::-1].astype(np.float32)
def rejilla(w,h): y,x=np.mgrid[0:h,0:w].astype(np.float32); return x/h,y/h   # unidades de alto
def suave(a,b,x): t=np.clip((x-a)/(b-a),0,1); return t*t*(3-2*t)

def dunas(w,h,ch):
    x,y=rejilla(w,h); im=mapa(y*.95,[(0,'#1a1030'),(.3,'#4a1f45'),(.55,'#a8433f'),(.75,'#f08a4b'),(1,'#f8b26a')])
    sx=(w/h)*(.7 if not ch else .62); d=np.hypot(x-sx,y-.40); im=im+(hx('#ffd9a0')-im)*(1-suave(.098,.101,d))[...,None]; im+= (np.exp(-(d/.28)**2)*45)[...,None]*np.array([1,.6,.35],np.float32)
    r=np.random.default_rng(4); cs=['#7d2f43','#5c2340','#421b39','#2b1430','#180c22']; ls=['#e07a4c','#b0503f','#7a3344','#4f2140','#2c1531']
    for i in range(5):
        b=.50+i*.115; f=r.uniform(.6,1.1); p=r.uniform(0,6.28); q=r.uniform(0,6.28)
        cr=b+.055*np.sin(x*f*2.4+p)+.022*np.sin(x*f*5.1+q)
        # cresta afilada: una cara al sol y otra en sombra
        cara=.5+.5*np.sin(x*f*2.4+p+1.1+ (y-cr)*5)
        prof=np.clip((y-cr)/.30,0,1)
        co=hx(cs[i])*(1-prof[...,None]*.45); lz=hx(ls[i]); k=(suave(.45,.62,cara)*(1-prof)**1.6)[...,None]
        capa=co+(lz-co)*k; m=suave(-.0012,.0012,y-cr)[...,None]; im=im*(1-m)+capa*m
    return grano(im,2.6)

def relieve(w,h,ch):
    x,y=rejilla(w,h); n=ruido(w,h,h*.62,21 if not ch else 23,3,.42); n=(n-n.min())/(n.max()-n.min())
    n=cv2.GaussianBlur(n,(0,0),h/150); niv=n*17; gy,gx=np.gradient(niv); g=np.hypot(gx,gy)+1e-5
    f=np.abs(niv-np.round(niv))/g; gr=np.where(np.round(niv)%4==0,1.5,.75)*h/1080
    l=1-suave(gr*.6,gr*.6+1.1,f)
    im=mapa(n,[(0,'#061311'),(.5,'#0a201c'),(1,'#12352d')]); col=mapa(n,[(0,'#1d5a4b'),(.6,'#37a184'),(1,'#a8f0d0')])
    al=(l*np.where(np.round(niv)%4==0,.72,.38))[...,None]; im=im*(1-al)+col*al
    # sombreado como de mapa en relieve
    dy,dx=np.gradient(cv2.GaussianBlur(n,(0,0),h/90)); im+=((dx+dy)*-h*9)[...,None]*np.array([.7,1,.9],np.float32)
    return grano(im,1.6)

def vidrio(w,h,ch):
    x,y=rejilla(w,h); a=w/h
    im=np.zeros((h,w,3),np.float32)+hx('#0d0b26')
    for cx,cy,r,c in [(a*.95,.05,.75,'#5a3df0'),(a*.62,.95,.7,'#e2447f'),(a*.12,.85,.75,'#1b4fd6'),(a*.80,.55,.45,'#ff8a5c'),(a*.2,.05,.6,'#2a1a73')]:
        k=np.exp(-((x-cx)**2+(y-cy)**2)/(r*r)*2.2)[...,None]; im=im+(hx(c)-im)*k*.85
    # placas de vidrio: lo de detrás, borroso, desplazado y con el canto iluminado
    def placa(im,cx,cy,an,al,g,rad):
        t=math.radians(g); u=(x-cx)*math.cos(t)+(y-cy)*math.sin(t); v=-(x-cx)*math.sin(t)+(y-cy)*math.cos(t)
        qx=np.abs(u)-an/2+rad; qy=np.abs(v)-al/2+rad; d=np.hypot(np.maximum(qx,0),np.maximum(qy,0))+np.minimum(np.maximum(qx,qy),0)-rad
        px=1/h; m=(1-suave(-px,px,d))[...,None]
        som=np.exp(-np.maximum(d,0)/.055)*.36*(d>0); im=im*(1-som[...,None])
        pq=cv2.resize(im,(w//4,h//4),interpolation=cv2.INTER_AREA); bo=cv2.resize(cv2.GaussianBlur(pq,(0,0),h/90),(w,h),interpolation=cv2.INTER_LINEAR); bo=np.roll(bo,(int(h*.03),int(-h*.05)),(0,1))
        luz=(.10+.13*suave(al/2,-al/2,v))[...,None]; dentro=bo*(1-luz)+255*luz
        can=np.exp(-((d+.0022)/.0017)**2)*(.25+.55*suave(al/2,-al/2,v+u*.5)); dentro=dentro+(255-dentro)*can[...,None]
        return im*(1-m)+dentro*m
    for p in ([(a*.86,.30,.62,.95,24,.07),(a*.64,.60,.50,.80,24,.07),(a*.97,.86,.55,.55,24,.07)] if not ch else [(a*.80,.24,.56,.85,24,.07),(a*.42,.68,.52,.74,24,.07),(a*1.0,.90,.5,.5,24,.07)]): im=placa(im,*p)
    return grano(im,1.8)

def trama(w,h,ch):
    paso=h/60; s,c=lienzo(w,h); c.set_source_rgb(*rgb('#0e0f11')); c.paint()
    n=ruido(w,h,h*.55,33 if not ch else 35,2,.4); n=(n-n.min())/(n.max()-n.min()); a=w/h
    t=math.radians(30); 
    R=int((w+h)/paso)+4
    for i in range(-R,R):
        for j in range(-R,R):
            px=(i*math.cos(t)-j*math.sin(t))*paso+w/2; py=(i*math.sin(t)+j*math.cos(t))*paso+h/2
            if not(-paso<px<w+paso and -paso<py<h+paso): continue
            v=n[min(h-1,max(0,int(py))),min(w-1,max(0,int(px)))]; k=max(0,(px/w)*.75+(1-py/h)*.35-.28)
            r=paso*.62*max(0,min(1,(v*1.15*k*1.7)))
            if r<.5: continue
            q=min(1,k*.9+.08); col=hx('#2a2d32')*(1-q)+hx('#d7dade')*q*.62+hx('#2a2d32')*q*.38
            c.arc(px,py,r,0,6.2832); c.set_source_rgb(*(col/255)); c.fill()
    return grano(aim(s),1.3)

def geometria(w,h,ch):
    s,c=lienzo(w,h); c.set_source_rgb(*rgb('#ece4d4')); c.paint(); nx,ny=(8,4.5) if not ch else (5.1667,4.5); L=h/4.5
    r=np.random.default_rng(12 if not ch else 31); P=['#d6452b','#1f3f77','#e9ad2f','#23262b','#7fa6a0','#ece4d4','#ddd2bc']
    for j in range(5):
        for i in range(math.ceil(nx)):
            X,Y=i*L,j*L-L*.25; den=(i/nx)*.85+(1-j/5)*.25
            if r.random()>den+.05:  # zona tranquila a la izquierda y abajo
                f='#ece4d4' if r.random()<.75 else '#e4dac6'; c.rectangle(X,Y,L+1,L+1); c.set_source_rgb(*rgb(f)); c.fill(); continue
            f,g=r.choice(P,2,replace=False); k=r.integers(0,7); q=r.integers(0,4)
            c.save(); c.rectangle(X,Y,L+1,L+1); c.set_source_rgb(*rgb(f)); c.fill(); c.rectangle(X,Y,L,L); c.clip(); c.translate(X+L/2,Y+L/2); c.rotate(q*math.pi/2); c.set_source_rgb(*rgb(g))
            if k==0: c.move_to(-L/2,-L/2); c.arc(-L/2,-L/2,L,0,math.pi/2); c.fill()
            elif k==1: c.arc(0,0,L*.5,0,6.2832); c.fill(); c.arc(0,0,L*.2,0,6.2832); c.set_source_rgb(*rgb(f)); c.fill()
            elif k==2: c.move_to(-L/2,-L/2); c.line_to(L/2,-L/2); c.line_to(-L/2,L/2); c.fill()
            elif k==3:
                for m in range(4): c.rectangle(-L/2,-L/2+m*L/4,L,L/8); c.fill()
            elif k==4: c.arc(-L/2,0,L/2,-math.pi/2,math.pi/2); c.fill(); c.arc(0,0,L/2,-math.pi/2,math.pi/2); c.set_source_rgb(*rgb(P[int(r.integers(0,5))])); c.fill()
            elif k==5:
                for m in range(4): c.arc(-L/2,-L/2,L*(1-m*.25),0,math.pi/2); c.line_to(-L/2,-L/2); c.set_source_rgb(*rgb(g if m%2==0 else f)); c.fill()
            else: c.rectangle(-L/2,-L/2,L/2,L); c.fill(); c.arc(0,0,L*.25,0,6.2832); c.set_source_rgb(*rgb(P[int(r.integers(0,5))])); c.fill()
            c.restore()
    return grano(aim(s),3)

def papel(w,h,ch):
    x,y=rejilla(w,h); a=w/h; im=np.zeros((h,w,3),np.float32)+hx('#f4e9da')
    cs=['#f0dcc4','#ecc8a8','#e5a987','#d98468','#bf5f50','#8f3f43']; cx,cy=(a*1.02,.02) if not ch else (a*1.0,.0)
    an=np.arctan2(y-cy,x-cx); d=np.hypot(x-cx,y-cy)
    for i,c in enumerate(cs):
        R=1.22-i*.185; on=R+.055*np.sin(an*3.1+i*1.3)+.030*np.sin(an*6.3+i*2.2+.7); e=d-on
        som=np.exp(-np.maximum(e,0)/.028)*.30*(e>0); som2=np.exp(-np.maximum(e,0)/.007)*.16*(e>0); im=im*(1-np.maximum(som,som2)[...,None]*np.array([.75,.95,1.],np.float32))
        m=(1-suave(-.0011,.0011,e))[...,None]; co=hx(c)*(1+.05*np.clip(-e/.18,0,1)[...,None]); im=im*(1-m)+co*m
    f=ruido(w,h,5,3,2,.6)-.5; return grano(im+f[...,None]*7,1.8)

def aurora(w,h,ch):
    x,y=rejilla(w,h); a=w/h; q=ruido(w,h,h*.9,41,3,.5); q2=ruido(w,h,h*.7,45,3,.5)
    im=mapa(y,[(0,'#050914'),(.6,'#07131f'),(1,'#0a1c26')])
    for k,(b,c,amp,seed) in enumerate([(.30,'#1fd6a0',.95,51),(.44,'#3a86ff',.6,53),(.20,'#9b5cff',.75,57)]):
        o=ruido(w,h,h*.8,seed,3,.5)-.5; lin=b+o*.85+.07*np.sin(x*2.1+k*2); e=y-lin
        f=np.where(e<0,np.exp(e/.26),np.exp(-e/.045)); ray=.62+.38*np.clip((cv2.resize(ruido(w,1*8,h*.05,seed+1,3,.6)[:1],(w,h))-.5)*3+.5,0,1)
        im+=(f*ray*amp*(.45+.9*np.clip(x/a,0,1)))[...,None]*hx(c)*.62
    r=np.random.default_rng(6); 
    for _ in range(420 if not ch else 260):
        px,py=r.integers(2,w-2),int(h*.8*r.random()**1.4)+2; b=r.random()**3*170+25; cv2.circle(im,(int(px),int(py)),1 if b<140 else 2,(float(b),float(b),float(b*1.05)),-1,cv2.LINE_AA) if im[py,px].mean()<95 else None
    cr=.86+.05*(ruido(w,8,h*.35,61,4,.55)[:1]-.5)*2.6-.02; m=suave(-.001,.001,y-np.repeat(cr,h,0))[...,None]; im=im*(1-m)+hx('#03070b')*m
    return grano(im,2)

def cubos(w,h,ch):
    s,c=lienzo(w,h); c.set_source_rgb(*rgb('#141a33')); c.paint(); L=h/9; hh=L*math.sqrt(3)/2; r=np.random.default_rng(8); n=ruido(w,h,h*.5,71 if not ch else 73,2,.5); n=(n-n.min())/(n.max()-n.min())
    base=[hx('#2b3a7a'),hx('#1c2756'),hx('#121a3d')]; ac=[hx('#ffb84d'),hx('#e0803a'),hx('#a8522c')]
    fila=0; Y=-L
    while Y<h+L*2:
        X=-hh+(hh if fila%2 else 0)
        while X<w+hh*2:
            v=n[int(np.clip(Y,0,h-1)),int(np.clip(X,0,w-1))]; f=.55+.75*v*(.45+.75*np.clip(X/w,0,1)); esp=r.random()<.035 and X>w*.42; T=ac if esp else base
            if esp: f=1
            alt=(v-.5)*L*.0
            for k,pt in enumerate([[(0,-L),(hh,-L/2),(0,0),(-hh,-L/2)],[(hh,-L/2),(hh,L/2),(0,L),(0,0)],[(-hh,-L/2),(0,0),(0,L),(-hh,L/2)]]):
                c.move_to(X+pt[0][0],Y+pt[0][1]); [c.line_to(X+p,Y+q) for p,q in pt[1:]]; c.close_path(); col=np.clip(T[k]*f/255,0,1); c.set_source_rgb(*col); c.fill_preserve(); c.set_line_width(1); c.stroke()
            X+=hh*2
        Y+=L*1.5; fila+=1
    return grano(aim(s),1.6)

def cumbres(w,h,ch):
    x,y=rejilla(w,h); a=w/h; im=mapa(y,[(0,'#b9d3e4'),(.45,'#e4ecee'),(.75,'#f5efe6'),(1,'#f7f2ea')])
    d=np.hypot(x-a*.72,y-.27); im+=(np.exp(-(d/.25)**2)*22)[...,None]; im=im+(hx('#fffdf6')-im)*(1-suave(.062,.064,d))[...,None]
    cs=['#c4d6df','#a3bfcd','#7fa3b6','#5b8299','#3c627a']
    r=np.random.default_rng(5)
    for i,c in enumerate(cs):
        n=ruido(w,8,h*(.62-.06*i),80+i*3+(40 if ch else 0),7,.5)[:1]; cr=.40+i*.125-(n-.5)*(.62-.05*i); cr=np.repeat(cr,h,0)
        m=suave(-.0011,.0011,y-cr)[...,None]; niebla=np.clip((y-cr)/(.34),0,1)[...,None]**1.3*.80; capa=hx(c)*(1-niebla)+hx('#f3efe8')*niebla; im=im*(1-m)+capa*m
    return grano(im,1.8)

def orbita(w,h,ch):
    x,y=rejilla(w,h); a=w/h; cx,cy=(a*.74,.42) if not ch else (a*.66,.40); im=np.zeros((h,w,3),np.float32)
    d=np.hypot(x-cx,y-cy); R=.21; z=np.sqrt(np.clip(R*R-d*d,0,None))/R; nx,ny=(x-cx)/R,(y-cy)/R
    luz=np.clip(-nx*.62-ny*.55+z*.42,0,1); fr=ruido(w,h,h*.16,91,5,.55); fr=cv2.remap(fr,((x+y*.4)*h%w).astype(np.float32),(y*h).astype(np.float32),cv2.INTER_LINEAR)
    pl=mapa(luz*(.72+.55*fr),[(0,'#050302'),(.25,'#3a1a08'),(.6,'#c4681c'),(1,'#ffd08a')]); m=(1-suave(-.0011,.0011,d-R))[...,None]; im=im*(1-m)+pl*m
    im+=(np.exp(-np.maximum(d-R,0)/.030)*(d>R)*np.clip(-nx*.6-ny*.6,0,1)*70)[...,None]*np.array([1,.55,.2],np.float32)
    # anillos finos en perspectiva, por delante y por detrás
    t=math.radians(-18); u=(x-cx)*math.cos(t)+(y-cy)*math.sin(t); v=(-(x-cx)*math.sin(t)+(y-cy)*math.cos(t))/.24; e=np.hypot(u,v)
    for rr,al,gr in [(.31,.85,1.3),(.335,.45,.8),(.40,.95,2.6),(.425,.35,.8),(.52,.55,1.),(.70,.32,.9),(.95,.20,.8),(1.25,.12,.8)]:
        gy,gx=np.gradient(e); l=1-suave(gr*.5*h/1080,gr*.5*h/1080+1.2,np.abs(e-rr)/(np.hypot(gx,gy)+1e-6)); tapa=(d<R)&(v<0); l=l*al*(~tapa); im=im+(hx('#ffb765')-im)*l[...,None]
    for rr,an,ta in [(.52,.5,.012),(.70,2.7,.008),(.95,3.6,.014)]:
        U,V=rr*math.cos(an),rr*math.sin(an)*.24; px,py=cx+U*math.cos(t)-V*math.sin(t),cy+U*math.sin(t)+V*math.cos(t); q=np.hypot(x-px,y-py); im=im+(hx('#ffe2b8')-im)*(1-suave(ta-.001,ta+.001,q))[...,None]
    return im   # negro puro: sin grano

def pixel(w,h,ch):
    E=6 if not ch else 6; W,H=w//E,h//E; x,y=rejilla(W,H); a=W/H
    v=.18+.50*(1-y)*0+.0
    n=ruido(W,H,H*.5,101,3,.5); v=np.clip(.70-y*.62+(n-.5)*.22,0,1)
    d=np.hypot(x-a*.74,y-.30); v=np.where(d<.17,np.clip(1.02-(y-.13)*1.5,0,1),v)
    for i in range(4):
        cr=.56+i*.115-.11*ruido(W,8,H*(.34-.05*i),110+i,4,.5)[:1]*1.7+.08; m=y>np.repeat(cr,H,0); v=np.where(m,np.clip(.50-i*.145+.30*np.clip(1-(y-cr)/.07,0,1)*.6,0,1),v)
    B=np.array([[0,32,8,40,2,34,10,42],[48,16,56,24,50,18,58,26],[12,44,4,36,14,46,6,38],[60,28,52,20,62,30,54,22],[3,35,11,43,1,33,9,41],[51,19,59,27,49,17,57,25],[15,47,7,39,13,45,5,37],[63,31,55,23,61,29,53,21]])/64.
    b=np.tile(B,(H//8+1,W//8+1))[:H,:W]; P=np.array([hx(c) for c in ['#0f1a14','#1d3326','#37573a','#6c8b4b','#b7c46a']]); k=np.clip(np.floor(v*4+b),0,4).astype(int)
    im=cv2.resize(P[k].astype(np.float32),(W*E,H*E),interpolation=cv2.INTER_NEAREST); im=cv2.copyMakeBorder(im,0,h-H*E,0,w-W*E,cv2.BORDER_REPLICATE)
    g=np.ones((h,w),np.float32); g[::E]*=.90; g[:,::E]*=.90; return im*g[...,None]

def tinta(w,h,ch):
    x,y=rejilla(w,h); C=h*.75; a1=ruido(w,h,C,121,3,.5); a2=ruido(w,h,C,123,3,.5)
    def dob(b,ax,ay,k): X=(np.mgrid[0:h,0:w][1]+ (ax-.5)*k*h).astype(np.float32); Y=(np.mgrid[0:h,0:w][0]+(ay-.5)*k*h).astype(np.float32); return cv2.remap(b,X,Y,cv2.INTER_LINEAR,borderMode=cv2.BORDER_REFLECT)
    b1=dob(ruido(w,h,C*.8,125,3,.5),a1,a2,1.5); b2=dob(ruido(w,h,C*.8,127,3,.5),a2,a1,1.5); f=dob(ruido(w,h,C*.7,129,4,.5),b1,b2,1.7); f=cv2.GaussianBlur(f,(0,0),h/500); f=(f-np.percentile(f,1))/(np.percentile(f,99)-np.percentile(f,1))
    im=mapa(f,[(0,'#07080c'),(.35,'#0e1220'),(.55,'#1a2140'),(.75,'#31305e'),(1,'#5a3a72')]); niv=f*9; gy,gx=np.gradient(niv); l=1-suave(.5,1.9,np.abs(niv-np.round(niv))/(np.hypot(gx,gy)+1e-5)); br=np.clip((b1-.45)*4,0,1)
    im=im+(hx('#e6bd72')-im)*(l*(.18+.75*br))[...,None]; return grano(im,1.8)

T=dict(dunas=dunas,relieve=relieve,vidrio=vidrio,trama=trama,geometria=geometria,papel=papel,aurora=aurora,cubos=cubos,cumbres=cumbres,orbita=orbita,pixel=pixel,tinta=tinta)
for n in (sys.argv[1].split(',') if len(sys.argv)>1 else T):
    for ch,(w,h) in ((False,(1920,1080)),(True,(1240,1080))): guarda(n,T[n](w,h,ch),ch)
    print(n,os.path.getsize(f'{OUT}{n}.webp')//1024,os.path.getsize(f'{OUT}{n}-2.webp')//1024,flush=True)
