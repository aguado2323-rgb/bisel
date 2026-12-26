import sys; sys.argv=[sys.argv[0]]+sys.argv[1:]
src=open(''+__import__('os').path.dirname(__import__('os').path.abspath(__file__))+'/pinta.py').read().split('\nT=dict(')[0]
src=src.replace("bo=np.roll(bo,(int(h*.03),int(-h*.05)),(0,1))","bo=cv2.warpAffine(bo,np.float32([[1,0,-h*.05],[0,1,h*.03]]),(w,h),borderMode=cv2.BORDER_REPLICATE)")
exec(src)
B8=np.array([[0,32,8,40,2,34,10,42],[48,16,56,24,50,18,58,26],[12,44,4,36,14,46,6,38],[60,28,52,20,62,30,54,22],[3,35,11,43,1,33,9,41],[51,19,59,27,49,17,57,25],[15,47,7,39,13,45,5,37],[63,31,55,23,61,29,53,21]],np.float32)/64
def bay(W,H,n=8): 
    b=B8 if n==8 else np.array([[0,8,2,10],[12,4,14,6],[3,11,1,9],[15,7,13,5]],np.float32)/16
    return np.tile(b,(H//n+1,W//n+1))[:H,:W]
def tramar(v,P,n=4): v=np.clip(v,0,1); k=np.clip(np.floor(v*(len(P)-1)+bay(v.shape[1],v.shape[0],n)),0,len(P)-1).astype(int); return np.array([hx(c) for c in P],np.float32)[k]
def subir(im,w,h):
    E=h//im.shape[0]; o=cv2.resize(im,(im.shape[1]*E,im.shape[0]*E),interpolation=cv2.INTER_NEAREST); return cv2.copyMakeBorder(o,0,max(0,h-o.shape[0]),0,max(0,w-o.shape[1]),cv2.BORDER_REPLICATE)[:h,:w]
def sello(im,x,y,filas,pal):
    for j,f in enumerate(filas):
        for i,ch in enumerate(f):
            if ch!='.' and 0<=y+j<im.shape[0] and 0<=x+i<im.shape[1]: im[y+j,x+i]=hx(pal[ch])

def plataformas(w,h,ch):
    E=5; W,H=-(-w//E),h//E; im=np.zeros((H,W,3),np.float32); y,x=np.mgrid[0:H,0:W].astype(np.float32); r=np.random.default_rng(3)
    im[:]=tramar(y/H*1.25,['#1b1a4a','#2f2a6e','#573a8c','#94508f','#d9737f','#f5a878'])
    # nubes de bolas, con sombra por debajo
    for _ in range(9 if not ch else 7):
        cx,cy=r.integers(0,W),r.integers(int(H*.06),int(H*.42)); t=r.uniform(.6,1.5)
        bl=[(cx+dx*t,cy+dy*t,rr*t) for dx,dy,rr in [(-15,3,6),(-7,-1,8),(3,-4,10),(13,0,8),(20,4,5)]]
        m=np.zeros((H,W),bool); s=np.zeros((H,W),bool)
        for a,b,c in bl: d=(x-a)**2+(y-b)**2; m|=d<c*c; s|=((x-a+1.5)**2+(y-b+3*t)**2)<c*c
        m&=y<cy+6*t; im[m]=hx('#7a4a90'); im[m&s]=hx('#c77a9c')
    # montes lejanos y colinas con franjas
    m1=H*.62-np.abs(((x[0]*.9+20)%92)-46)*.62-6*np.sin(x[0]*.05); mm=y>m1[None]; ni=(y-m1[None])<9+3*np.sin(x*1.1); im[mm]=tramar(np.clip((y-H*.35)/(H*.5),0,1),['#2c2a62','#3f3778','#5d468a'])[mm]; im[mm&ni&(m1[None]<H*.52)]=hx('#e8b9c4')
    for k,(b,A,f,c1,c2) in enumerate([(.68,13,.030,'#1f5a6a','#276a76'),(.78,10,.047,'#17484f','#1e585a')]):
        c=H*b-A*np.abs(np.sin(x[0]*f+k*1.3)); q=y>c[None]; fr=((np.floor((x+ (y-c[None])*.5)/7)%2)==0); im[q]=np.where(fr[...,None],hx(c1),hx(c2))[q]; im[q&(y-c[None]<2)]=hx('#3f9a84' if k else '#4a93a0')
    # suelo y plataformas de tierra con hierba
    def bloque(X,Y,A,Al):
        for j in range(Al):
            for i in range(A):
                px,py=X+i,Y+j
                if not(0<=px<W and 0<=py<H): continue
                gr=3+((i*7)%5<2)+((i*3)%7<2)
                if j==0: c='#b9e8a0'
                elif j<gr: c='#3f9a62'
                elif j<gr+1: c='#1f5a48'
                else:
                    u,v=(i+(j//8%2)*8)%16,j%8; c='#3a2448' if u==0 or v==0 else ('#8a5a80' if u==1 or v==1 else '#6a4268')
                im[py,px]=hx(c)
        im[max(0,Y+Al-1):Y+Al,max(0,X):X+A]=hx('#2a1a38')
    bloque(-4,int(H*.885),int(W*.44),40); bloque(int(W*.56),int(H*.885),W,40)
    for a,b,l in ([(.60,.60,54),(.80,.44,42),(.40,.70,30)] if not ch else [(.56,.58,48),(.78,.40,36),(.22,.72,28)]): bloque(int(W*a),int(H*b),l,14)
    mon=['...a...','..aba..','.abcba.','abccbba','.abbba.','..aba..','...a...']; P={'a':'#1d6f8a','b':'#4fd8e8','c':'#e8ffff'}
    for a,b,n in ([(.615,.60,5),(.815,.44,4),(.41,.70,3)] if not ch else [(.575,.58,5),(.80,.40,3),(.235,.72,3)]):
        for i in range(n): sello(im,int(W*a)+i*9,int(H*b)-13-(2 if i%2 else 0),mon,P)
    for a in (.07,.30,.70,.92): 
        X=int(W*a); Y=int(H*.885); sello(im,X,Y-9,['....v....','.v.vVv.v.','vVvvVvvVv','.vVvVvVv.','..vVVVv..','..vvVvv..','...vVv...','...vVv...','...vVv...'],{'v':'#1f6a55','V':'#4fb083'})
    return subir(im,w,h)

def recreativa(w,h,ch):
    E=5; W,H=-(-w//E),h//E; im=np.zeros((H,W,3),np.float32)+hx('#05040f'); r=np.random.default_rng(14); y,x=np.mgrid[0:H,0:W].astype(np.float32)
    n=ruido(W,H,H*.5,141+ch,4,.55); im+=tramar(np.clip((n-.48)*3.2,0,1)*np.clip(x/W*1.1,0,1),['#000000','#0c0a2a','#1d1250','#3a1a6e','#6a2a86'],4)
    for _ in range(170 if not ch else 120): px,py=r.integers(0,W),r.integers(0,H); im[py,px]=hx(r.choice(['#ffffff','#7f8cff','#ff9ad5','#5a5a8a','#5a5a8a']))
    A1=['a.....a','aa...aa','aabbbaa','.abcba.','..aba..','...a...']; A2=['..aaaaa..','.abbbbba.','aabcccbaa','a.abcba.a','a..aaa..a','...d.d...']; A3=['a.......a','aa..a..aa','.aabbbaa.','..abcba..','..aabaa..','.aa...aa.','.a.....a.']
    p1={'a':'#ff5b7f','b':'#ffc0cf','c':'#5a1030'}; p2={'a':'#8a6bff','b':'#c9b8ff','c':'#ffe27a','d':'#ff8a4a'}; p3={'a':'#35cfc0','b':'#c8fff4','c':'#0c4a4a'}
    gx=int(W*(.66 if not ch else .52)); gy=int(H*.16); sello(im,gx-4,gy,A2,p2)
    for k in range(1,6 if not ch else 5):
        for l in (-1,1): sello(im,gx-4+l*k*17,gy+int(k*k*1.7)+2,A1 if k%2 else A3,p1 if k%2 else p3)
    for k in range(3):
        for l in (-1,1): sello(im,gx-4+l*(k*17+9),gy+26+int(k*k*2.2),A1,p1)
    nave=['......a......','.....aba.....','.....aba.....','....aabaa....','.a..aabaa..a.','.a.aaabaaa.a.','aaaaaabaaaaaa','aaacaabaacaaa','aa.c.aaa.c.aa','a....d.d....a']; nx=gx-6-22; ny=int(H*.82); sello(im,nx,ny,nave,{'a':'#dfe6ff','b':'#4aa8ff','c':'#ff5b7f','d':'#ffc94a'})
    for q in range(5):
        for dx in (1,11): Y=ny-8-q*13; im[Y:Y+6,nx+dx]=hx('#fff7b0'); im[Y+1:Y+7,nx+dx+1]=hx('#ff9a3a')
    ex,ey=gx,int(H*.50)
    for an in range(18):
        t=an*.349
        for q in (13,24): X,Y=int(ex+math.cos(t+q*.02)*q*1.5),int(ey+math.sin(t+q*.02)*q); 
        for q in (15,27): X,Y=int(ex+math.cos(t+q*.02)*q*1.5),int(ey+math.sin(t+q*.02)*q); im[Y-1:Y+2,X-1:X+2]=hx('#ff5bc0'); im[Y,X]=hx('#ffffff')
    o=subir(im,w,h); g=cv2.GaussianBlur(o,(0,0),9)*.55; o=np.minimum(255,o*.92+g)
    ln=.80+.20*np.cos(np.arange(h)*2*np.pi/ E)[:,None,None].astype(np.float32); o=o*ln
    yy,xx=np.mgrid[0:h,0:w].astype(np.float32); u,v=xx/w*2-1,yy/h*2-1; mx=((u*(1+v*v*.035)+1)*w/2).astype(np.float32); my=((v*(1+u*u*.05)+1)*h/2).astype(np.float32); o=cv2.remap(o,mx,my,cv2.INTER_LINEAR,borderValue=(0,0,0)); return o*(1-.45*np.clip((u*u+v*v)/2,0,1)**2)[...,None]

def carretera(w,h,ch):
    E=4; W,H=w//E,h//E; y,x=np.mgrid[0:H,0:W].astype(np.float32); hz=int(H*.50); im=tramar(y/hz,['#1c1247','#3a1a6b','#7a2a86','#c8417d','#f4735e','#ffb45e','#ffe08a'],4); cx=W*(.60 if not ch else .5)
    d=np.hypot(x-cx,y-H*.36); so=d<H*.17; im[so]=tramar(np.clip((y-H*.19)/(H*.34),0,1),['#fff1a0','#ffd060','#ff8a5a'],4)[so]
    r=np.random.default_rng(22)
    n=ruido(W,8,H*.35,221+ch,4,.55)[:1]; c=hz-(n-.32)*H*.34; m=(y>np.repeat(c,H,0))&(y<hz+1); im[m]=hx('#4a1f63'); n=ruido(W,8,H*.22,231+ch,4,.55)[:1]; c=hz-(n-.36)*H*.17; m=(y>np.repeat(c,H,0))&(y<hz+1); im[m]=hx('#2c1548')
    # carretera en falsa perspectiva, con curva
    for j in range(hz,H):
        p=(j-hz+.6)/(H-hz); z=1/p; seg=int(z*3.2+.4*0)%2; s2=int(z*6.4)%2; curva=((1-p)**2.4)*W*.16; c0=cx+curva-(p**1.3)*W*.05; an=W*(.018+.44*p) if not ch else W*(.03+.60*p)
        fila=np.where((np.floor(z*3.2)%2)==0,1,0); im[j]=hx('#2a6e5e' if fila else '#235c52')
        X=np.arange(W); e=np.abs(X-c0); im[j][e<an*1.13]=hx('#f6f0e6' if s2 else '#e23b4e'); im[j][e<an]=hx('#4b4660' if fila else '#454058'); 
        if s2: im[j][(np.abs(e-an/3)<max(.6,an*.018))]=hx('#f6f0e6')
        im[j][(e<an*.96)&(e>an*.93)]=hx('#f6f0e6')
    # palmeras a los lados
    def palma(px,base,t):
        for j in range(int(t)): X=int(px+math.sin(j/t*1.2)*t*.10); im[max(0,base-j),max(0,X):X+max(1,int(t*.045))]=hx('#1a0d2e')
        tx,ty=px+math.sin(1.2)*t*.10,base-t
        for a in (-2.9,-2.4,-1.9,-1.2,-.7,-.2,.25,2.95):
            for q in np.linspace(0,1,int(t*1.3)): X=tx+math.cos(a)*q*t*.46; Y=ty+math.sin(a)*q*t*.30+q*q*t*.24; g=max(1,int(t*.055*(1-q)+.7)); im[int(max(0,Y)):int(max(0,Y))+g,int(np.clip(X,0,W-1)):int(np.clip(X,0,W-1))+max(1,g)]=hx('#1a0d2e')
    for p in (.06,.12,.24,.50):
        c0=cx+((1-p)**2.4)*W*.16-(p**1.3)*W*.05; an=W*(.018+.44*p) if not ch else W*(.03+.60*p)
        for l in (-1,1): palma(c0+l*an*1.55,int(hz+p*(H-hz)),H*(.06+.95*p))
    return subir(im,w,h)

def poligonal(w,h,ch):
    # valle de triángulos con sombreado plano, niebla y pocos colores, como en los 32 bits
    E=3; W,H=w//E,h//E; y,x=np.mgrid[0:H,0:W].astype(np.float32); im=tramar(y/(H*.50),['#1f2850','#374a7e','#6a76a8','#b795ae','#f0b796'],4); N=64; Nz=54; g=ruido(N+1,Nz+1,15,307,4,.5); g=(g-g.min())/(g.max()-g.min())
    d=np.hypot(x-W*(.70 if not ch else .62),y-H*.27); im[d<H*.085]=hx('#fff0cf'); f=.80*H; cy=H*.40; nie=hx('#c99fae'); ca=2.3; cen=.60 if not ch else .5
    def alt(i,j): k=abs(i/N-cen)*2; ri=1-abs(2*g[j,i]-1); return max(0,ri*1.5+max(0,k-.13)**.9*4.4*(.35+ri)-1.05)
    A=[[alt(i,j) for i in range(N+1)] for j in range(Nz+1)]
    P=lambda i,j:np.array(((i-N*cen)*.62,ca-A[j][i],1.35+j*.42)); L=np.array([.62,-.55,-.30]); L/=np.linalg.norm(L)
    for j in range(Nz-1,-1,-1):
        for i in range(N):
            for t in (((i,j),(i+1,j),(i,j+1)),((i+1,j),(i+1,j+1),(i,j+1))):
                v=[P(*q) for q in t]; nn=np.cross(v[1]-v[0],v[2]-v[0]); nn/=np.linalg.norm(nn)+1e-6; nn=nn if nn[1]<0 else -nn; lu=.36+.95*max(0,float(nn@L)); al=ca-np.mean([q[1] for q in v]); z=np.mean([q[2] for q in v])
                if al<.004: c=hx('#3d6fa8')*(.93+((i+j)%3)*.05); lu=1
                else: c=hx('#d9b27a') if al<.16 else hx('#4d8a5a') if al<1.0 else hx('#7a5f6a') if al<2.1 else hx('#f4ecec')
                c=c*lu; k=np.clip((z-5)/19,0,1)**.8; c=np.round((c*(1-k)+nie*k)/8)*8
                cv2.fillConvexPoly(im,np.round(np.array([[W*(.60 if not ch else .5)+q[0]*f/q[2],cy+q[1]*f/q[2]] for q in v])*16).astype(np.int32),np.clip(c,0,255).tolist(),cv2.LINE_8,4)
    return subir(im,w,h)

def vectorial(w,h,ch):
    s,c=lienzo(w,h); c.set_source_rgb(0,0,0); c.paint(); c.set_line_join(cairo.LINE_JOIN_ROUND); N=40; Nz=26; g=ruido(N+1,Nz+1,6,407,3,.6); g=(g-g.min())/(g.max()-g.min()); f=h*.95; cy=h*.55; cen=.5; X0=w*(.60 if not ch else .5); u=h/1080
    # planeta de meridianos
    px,py,R=X0+(h*.10 if not ch else h*.02),h*.30,h*.215; t0=.42
    for k in range(1,9): la=-math.pi/2+k*math.pi/9; q=[(math.cos(la)*math.cos(t),math.sin(la),math.cos(la)*math.sin(t)) for t in np.linspace(0,2*math.pi,90)]; Q=q; vis=[(a,b*math.cos(t0)-z*math.sin(t0),b*math.sin(t0)+z*math.cos(t0)) for a,b,z in Q]; ant=False; [ (c.line_to(px+a*R,py+b*R) if ant else c.move_to(px+a*R,py+b*R)) if z>=0 else None or (None) for a,b,z in vis[:0]]; 
    def linea(P,co):
        pr=False
        for a,b,z in P:
            b,z=b*math.cos(t0)-z*math.sin(t0),b*math.sin(t0)+z*math.cos(t0)
            if z<0: pr=False; continue
            (c.line_to if pr else c.move_to)(px+a*R,py+b*R); pr=True
        c.set_source_rgb(*rgb(co)); c.set_line_width(1.6*u); c.stroke()
    for k in range(1,10): la=-math.pi/2+k*math.pi/10; linea([(math.cos(la)*math.cos(t),math.sin(la),math.cos(la)*math.sin(t)) for t in np.linspace(0,6.29,120)],'#4a6fd8')
    for k in range(10): lo=k*math.pi/10; linea([(math.cos(la)*math.cos(lo),math.sin(la),math.cos(la)*math.sin(lo)) for la in np.linspace(0,6.29,120)],'#4a6fd8')
    c.arc(px,py,R,0,6.2832); c.set_source_rgb(*rgb('#8fb0ff')); c.set_line_width(2.4*u); c.stroke()
    r=np.random.default_rng(44)
    for _ in range(90): X,Y=r.random()*w,r.random()*h*.55; q=r.uniform(.8,1.9)*u; b=r.uniform(.25,.9); (c.arc(X,Y,q,0,6.2832),c.set_source_rgb(b,b,b),c.fill()) if math.hypot(X-px,Y-py)>R*1.05 else None
    def P(i,j): k=abs(i/N-cen)*2; a=max(0,k-.10)**.8*3.3*(g[j,i]**1.3); X=(i-N/2)*.60; Z=1.15+j*.50; return (X0+X*f/Z,cy+(.95-a)*f/Z*.75),Z
    for j in range(Nz-1,-1,-1):
        for i in range(N):
            q=[P(i,j),P(i+1,j),P(i+1,j+1),P(i,j+1)]; c.move_to(*q[0][0]); [c.line_to(*v[0]) for v in q[1:]]; c.close_path(); c.set_source_rgb(0,0,0); c.fill_preserve(); a=max(.13,1-(q[0][1]-1.1)/14); c.set_source_rgb(.18*a,1*a,.62*a); c.set_line_width((.9+1.1*a)*u); c.stroke()
    im=aim(s); b=cv2.GaussianBlur(im,(0,0),h/110)*.9+cv2.GaussianBlur(im,(0,0),h/400)*.6; o=np.minimum(255,im+b); o[o.max(-1)<3]=0; return o

def mazmorra(w,h,ch):
    E=5; T=16; W,H=-(-w//E),h//E; im=np.zeros((H,W,3),np.float32)+hx('#0b0a12'); r=np.random.default_rng(52+ch); nx,ny=W//T+1,H//T+1; M=np.zeros((ny,nx),int)
    salas=[(1,1,6,4),(9,0,7,5),(18,2,6,5),(2,8,5,4),(10,7,8,6),(20,9,4,4)] if not ch else [(1,1,5,4),(8,0,6,5),(1,7,5,5),(8,8,7,5)]
    for X,Y,A,B in salas: M[Y:Y+B,X:X+A]=1
    cen=[(X+A//2,Y+B//2) for X,Y,A,B in salas]
    for (a,b),(c,d) in zip(cen,cen[1:]+cen[:1]): M[b,min(a,c):max(a,c)+1]=1; M[min(b,d):max(b,d)+1,c]=1
    for j in range(ny):
        for i in range(nx):
            X,Y=i*T,j*T
            for v in range(T):
                for u in range(T):
                    if Y+v>=H or X+u>=W: continue
                    if M[j,i]:
                        lo=((u//8+v//8)%2); c='#3b3550' if u%8==0 or v%8==0 else ('#544c70' if lo else '#4c4566'); 
                        if (u*7+v*13+i*5+j*3)%61==0: c='#6a618a'
                    elif j+1<ny and M[j+1,i]: 
                        q=(u+(v//5%2)*4)%8; c='#8d7fae' if v<2 else ('#2b2540' if v%5==1 or q==0 else '#6b5f8c')
                    else: continue
                    im[Y+v,X+u]=hx(c)
    luz=np.zeros((H,W),np.float32)+.34; y,x=np.mgrid[0:H,0:W].astype(np.float32); an=[]
    for X,Y,A,B in salas:
        for q in (1,A-2):
            tx,ty=(X+q)*T+8,Y*T-8
            if ty<0: ty=Y*T+6
            an.append((tx,ty)); luz=np.maximum(luz,1.25*np.exp(-((x-tx)**2+((y-ty-14)*1.05)**2)/(52**2)))
    cof=['.aaaaaaaa.','abbbbbbbba','abbbccbbba','aaaaccaaaa','abbbccbbba','abbbbbbbba','aaaaaaaaaa']; [sello(im,int((X+A/2)*T)-5,int((Y+B/2)*T),cof,{'a':'#4a2a16','b':'#b5722c','c':'#ffd75a'}) for X,Y,A,B in salas[1::2]]
    k=np.floor(np.clip(luz,0,1)*6+bay(W,H,4)*.9)/6; im=im*k[...,None]*np.array([1.12,1.,.88],np.float32)
    for tx,ty in an: sello(im,tx-2,ty-4,['..a..','.aba.','.bcb.','.bcb.','..d..','..d..'],{'a':'#ff7a2a','b':'#ffb53a','c':'#fff2b0','d':'#7a4a26'})
    im=np.maximum(im,hx('#07060c')); return subir(im,w,h)

def tablero(w,h,ch):
    # campo de batalla isométrico, con alturas
    s,c=lienzo(w,h); 
    for i in range(h): q=i/h; k=hx('#1b2b4a')*(1-q)+hx('#0d1526')*q; c.set_source_rgb(*(k/255)); c.rectangle(0,i,w,1); c.fill()
    n=ruido(24,24,7,505,3,.5); n=(n-n[:15,:15].min())/(n[:15,:15].max()-n[:15,:15].min()); L=h/19 if not ch else h/18.5; hh=L; al=L*.46; ox,oy=w*(.67 if not ch else .52),h*.075; N=15; r=np.random.default_rng(51)
    def cara(p,col): c.move_to(*p[0]); [c.line_to(*q) for q in p[1:]]; c.close_path(); c.set_source_rgb(*np.clip(hx(col)/255 if isinstance(col,str) else col/255,0,1)); c.fill_preserve(); c.set_line_width(1.1); c.stroke()
    for sm in range(2*N-1):
        for i in range(N):
            j=sm-i
            if not 0<=j<N: continue
            if np.hypot(i-7,j-7)>7.6+n[i,j]*1.6: continue
            v=n[i,j]; v=v*(1.12-.075*np.hypot(i-6,j-6)); H=int(np.clip(v*7.2-1.1,0,5)); agua=H==0; top='#3d8fd1' if agua else ['#e0c883','#6fb552','#5da348','#8c8f96','#e9edf2'][min(4,H-1)]
            X=ox+(i-j)*L; Y=oy+(i+j)*L*.5+L*2.4-H*al; t=hx(top)*(1.0 if (i+j)%2 else .94); pr=H*al+L*.9; tie=hx('#7d5a3c') if not agua else hx('#2a6aa6')
            cara([(X-L,Y),(X,Y+L*.5),(X,Y+L*.5+pr),(X-L,Y+pr)],tie*.72); cara([(X+L,Y),(X,Y+L*.5),(X,Y+L*.5+pr),(X+L,Y+pr)],tie*.50); cara([(X,Y-L*.5),(X+L,Y),(X,Y+L*.5),(X-L,Y)],t)
            if (i,j) in ((6,7),(7,7),(8,7),(7,6),(7,8),(6,6),(8,8),(5,7),(9,7)): cara([(X,Y-L*.36),(X+L*.72,Y),(X,Y+L*.36),(X-L*.72,Y)],hx('#ffcf5a') if (i,j)==(7,7) else t*.55+hx('#7fc8ff')*.45)
            if H in(2,3) and r.random()<.30 and abs(i-7)+abs(j-7)>3:
                c.rectangle(X-L*.06,Y-L*.35,L*.12,L*.4); c.set_source_rgb(*rgb('#5a3d28')); c.fill()
                for q,cc in ((0,'#2f7a45'),(1,'#3d9150'),(2,'#58ad5e')): cara([(X-L*(.42-q*.1),Y-L*(.25+q*.35)),(X+L*(.42-q*.1),Y-L*(.25+q*.35)),(X,Y-L*(.95+q*.32))],cc)
            if (i,j)==(7,7): 
                for q,cc in ((.0,'#d9443f'),(.0,'#ff6a5c')): pass
                c.move_to(X,Y-L*.15); c.line_to(X,Y-L*1.75); c.set_source_rgb(*rgb('#f2ead8')); c.set_line_width(L*.09); c.stroke(); cara([(X,Y-L*1.75),(X+L*.95,Y-L*1.45),(X,Y-L*1.12)],'#e2483f')
    return grano(aim(s),1.2)

def mapa_mundo(w,h,ch):
    W,H=w,h; n=ruido(W,H,H*.5,601+ch*3,6,.52); x,y=rejilla(W,H); a=W/H; n=n-.16*np.clip(1-(x/a)*1.9,0,1)-.10*np.clip(y*1.6-1.1,0,1); t=.497; tie=n>t; pap=hx('#efe2c4')+ (ruido(W,H,H*.3,611,4,.6)-.5)[...,None]*26+(ruido(W,H,4,613,2,.6)-.5)[...,None]*12; im=pap.copy()
    im=im*np.where(tie[...,None],np.array([1.0,.985,.93],np.float32),np.array([.86,.915,.915],np.float32)); gy,gx=np.gradient(cv2.GaussianBlur(n,(0,0),1.2)); g=np.hypot(gx,gy)+1e-6; ink=hx('#5b4129'); D=cv2.distanceTransform((~tie).astype(np.uint8),cv2.DIST_L2,5)
    l=1-suave(1.,2.6,np.abs(n-t)/g); im=im*(1-l[...,None]*.9)+ink*l[...,None]*.9
    for q,al in ((9,.42),(19,.28),(31,.17)): e=(1-suave(.5,1.8,np.abs(D-q*h/1080)))*(~tie); im=im*(1-(e*al)[...,None])+ink*(e*al)[...,None]
    s=cairo.ImageSurface(cairo.FORMAT_ARGB32,w,h); c=cairo.Context(s); c.set_line_join(cairo.LINE_JOIN_ROUND); c.set_line_cap(cairo.LINE_CAP_ROUND); r=np.random.default_rng(62); I=rgb('#5b4129'); u=h/1080
    pts=sorted([(int(r.integers(30,w-30)),int(r.integers(40,h-20))) for _ in range(900)],key=lambda p:p[1]); usados=[]
    for X,Y in pts:
        v=n[Y,X]
        if v<t+.022 or any((X-p)**2+((Y-q)*1.5)**2<(46*u)**2 for p,q in usados): continue
        usados.append((X,Y))
        if v>t+.085 and r.random()<.62: 
            k=(20+r.random()*14)*u; c.move_to(X-k,Y); c.line_to(X-k*.1,Y-k*1.35); c.line_to(X+k,Y); c.set_source_rgba(*rgb('#efe0bd'),1); c.fill_preserve(); c.set_source_rgb(*I); c.set_line_width(2.1*u); c.stroke()
            for q in (.25,.5,.75): c.move_to(X-k*.1+k*1.1*q*.95,Y-k*1.35*(1-q)); c.line_to(X-k*.1+k*1.1*q*.95-k*.34*q,Y-k*1.35*(1-q)+k*.42); c.set_line_width(1.2*u); c.stroke()
        elif r.random()<.55:
            for dx in (-9,0,9): c.move_to(X+dx*u,Y); c.line_to(X+dx*u,Y-5*u); c.set_line_width(1.4*u); c.set_source_rgb(*I); c.stroke(); c.arc(X+dx*u,Y-11*u,6*u,0,6.2832); c.set_source_rgb(*rgb('#cdd0a0')); c.fill_preserve(); c.set_source_rgb(*I); c.stroke()
    # ruta punteada y meta
    R=[p for p in usados if p[0]>w*.35]; R=[min(R,key=lambda p:(p[0]-w*a_)**2+(p[1]-h*b_)**2) for a_,b_ in ((.45,.72),(.60,.52),(.72,.66),(.86,.34))]
    c.set_source_rgb(*rgb('#b8402f')); c.set_line_width(4.5*u); c.set_dash([1,13*u]); c.move_to(*R[0]); [c.curve_to((p[0]+q[0])/2,p[1],(p[0]+q[0])/2,q[1],*q) for p,q in zip(R,R[1:])]; c.stroke(); c.set_dash([]); X,Y=R[-1]; k=15*u; c.set_line_width(6.5*u); c.move_to(X-k,Y-k); c.line_to(X+k,Y+k); c.move_to(X+k,Y-k); c.line_to(X-k,Y+k); c.stroke()
    # rosa de los vientos en el mar
    D2=D.copy(); mg=int(h*.13); D2[:mg]=0; D2[-mg:]=0; D2[:,:mg]=0; D2[:,int(w*.5):]=0; Y,X=np.unravel_index(int(D2.argmax()),D2.shape); X,Y=float(X),float(Y); k=h*.085; c.set_source_rgb(*I); c.set_line_width(1.6*u); [ (c.arc(X,Y,k*q,0,6.2832),c.stroke()) for q in (.62,.68)]
    for i in range(8):
        t_=i*math.pi/4; L=k*(1.12 if i%2==0 else .60); 
        for sg,co in ((.17,'#5b4129'),(-.17,'#efe2c4')): c.move_to(X,Y); c.line_to(X+math.sin(t_+sg*2.2)*k*.22,Y-math.cos(t_+sg*2.2)*k*.22); c.line_to(X+math.sin(t_)*L,Y-math.cos(t_)*L); c.close_path(); c.set_source_rgb(*rgb(co)); c.fill_preserve(); c.set_source_rgb(*I); c.stroke()
    s.flush(); b=np.frombuffer(bytes(s.get_data()),np.uint8).reshape(h,-1,4)[:,:w].astype(np.float32); A=b[...,3:]/255; im=im*(1-A)+b[...,2::-1]; e=np.minimum(np.minimum(x,a-x),np.minimum(y,1-y)); return im*(1-.16*np.exp(-e/.06))[...,None]

def disco(w,h,ch):
    x,y=rejilla(w,h); a=w/h; cx,cy=(a*.80,.46) if not ch else (a*.72,.44); R=.60; d=np.hypot(x-cx,y-cy); t=np.arctan2(y-cy,x-cx); im=mapa(np.hypot(x-cx,y-cy)/1.6,[(0,'#1c1d26'),(1,'#07070b')])
    def arco(f): # paleta de difracción
        f=f%1; return np.stack([.5+.5*np.cos(6.2832*(f+q)) for q in (0,.33,.67)],-1)
    luz=np.zeros((h,w),np.float32); col=np.zeros((h,w,3),np.float32)
    for g,an,F in ((-2.25,.36,1.),(.89,.36,1.),(-.6,.20,.5),(2.54,.20,.5)): q=np.exp(-(((t-g+math.pi)%(2*math.pi)-math.pi)/an)**2); col+=arco((t-g)*1.05+d*1.6+.1)*(q*F)[...,None]; luz+=q*F
    s=np.zeros((h,w,3),np.float32)+hx('#3a3c4a'); s=s*(.75+.35*luz[...,None])+col*150; s+=(np.sin(d*h*1.1)*2.2)[...,None]; ma=(1-suave(-.0011,.0011,d-R))
    s[(d>R*.965)]*=.55; pist=np.exp(-((d-R*.62)/.0022)**2); s=s*(1-.35*pist[...,None]); bo=d<R*.385; s[bo]=(hx('#8d92a6')*(.45+.55*luz[...,None])*.8)[bo] if False else s[bo]*.55+np.array([26,28,36],np.float32)
    for q,k in ((.385,.9),(.30,.5),(.15,.9)): s+=(np.exp(-((d-R*q)/.0016)**2)*110*k)[...,None]
    ag=d<R*.13; som=np.exp(-np.maximum(d-R,0)/.07)*(d>R)*.5; im=im*(1-som[...,None]); im=im*(1-ma[...,None])+s*ma[...,None]; im[ag]=hx('#0b0b10'); b=cv2.GaussianBlur(im,(0,0),h/28); return grano(np.minimum(255,im*.94+b*.22),1.6)

def placa(w,h,ch):
    s,c=lienzo(w,h); c.set_source_rgb(*rgb('#07231c')); c.paint(); g=h/54; nx,ny=int(w/g)+1,int(h/g)+1; oc=np.zeros((ny+2,nx+2),bool); r=np.random.default_rng(72+ch); c.set_line_cap(cairo.LINE_CAP_ROUND); c.set_line_join(cairo.LINE_JOIN_ROUND)
    ch_=[(.62,.24,17,17,'q'),(.82,.60,13,9,'d'),(.50,.70,9,9,'q'),(.88,.16,9,6,'d'),(.24,.18,8,5,'d'),(.20,.78,7,7,'q')] if not ch else [(.52,.24,16,16,'q'),(.72,.70,13,9,'d'),(.16,.66,8,8,'q'),(.88,.14,7,6,'d')]
    cj=[]
    for a,b,A,B,t in ch_: X,Y=int(nx*a),int(ny*b); X,Y=min(X,nx-A-3),min(Y,ny-B-3); cj.append((X,Y,A,B,t)); oc[Y-1:Y+B+2,X-1:X+A+2]=True
    D=[(1,0),(1,1),(0,1),(-1,1),(-1,0),(-1,-1),(0,-1),(1,-1)]
    ini=[]
    for X,Y,A,B,t in cj:
        for i in range(0,A+1): ini+=[(X+i,Y-1,6),(X+i,Y+B+1,2)]
        for j in range(0,B+1): ini+=[(X-1,Y+j,4),(X+A+1,Y+j,0)]
    r.shuffle(ini); ini=[tuple(int(v) for v in q) for q in ini]+[(int(r.integers(0,nx)),int(r.integers(0,ny)),int(r.integers(0,8))) for _ in range(150)]
    for X,Y,d in ini:
        p=[(X,Y)]; k=d; L=int(r.integers(6,34))
        for m in range(L):
            if m>2 and r.random()<.12: k=(d+int(r.integers(-1,2)))%8
            q=(p[-1][0]+D[k][0],p[-1][1]+D[k][1])
            if not(0<=q[0]<nx and 0<=q[1]<ny) or oc[q[1],q[0]]: break
            p.append(q); oc[q[1],q[0]]=True
        if len(p)<4: continue
        br=.30+.70*min(1,max(0,p[0][0]/nx*1.2-.1)); co=(hx('#0f4a3a')*(1-br)+hx('#1f8a68')*br)/255; c.set_source_rgb(*co); c.set_line_width(g*.26); c.move_to(p[0][0]*g,p[0][1]*g); [c.line_to(a*g,b*g) for a,b in p[1:]]; c.stroke()
        X,Y=p[-1]; c.arc(X*g,Y*g,g*.36,0,6.2832); c.set_source_rgb(*(hx('#d8a848')*(.4+.6*br)/255)); c.fill(); c.arc(X*g,Y*g,g*.15,0,6.2832); c.set_source_rgb(*rgb('#07231c')); c.fill()
    for X,Y,A,B,t in cj:
        for i in range(0,A+1):
            for yy in ((Y-.75,Y+.1),(Y+B-.1,Y+B+.75)): c.rectangle((X+i-.17)*g,yy[0]*g,g*.34,(yy[1]-yy[0])*g); c.set_source_rgb(*rgb('#c9ccd2')); c.fill()
        if t=='q':
            for j in range(0,B+1):
                for xx in ((X-.75,X+.1),(X+A-.1,X+A+.75)): c.rectangle(xx[0]*g,(Y+j-.17)*g,(xx[1]-xx[0])*g,g*.34); c.set_source_rgb(*rgb('#c9ccd2')); c.fill()
        c.rectangle((X-.35)*g,(Y-.35)*g,(A+.7)*g,(B+.7)*g); c.set_source_rgb(*rgb('#14161b')); c.fill_preserve(); c.set_source_rgb(*rgb('#2c3038')); c.set_line_width(g*.16); c.stroke()
        c.arc((X+.6)*g,(Y+.6)*g,g*.28,0,6.2832); c.set_source_rgb(*rgb('#3a3f49')); c.fill(); c.set_source_rgb(*rgb('#4c525e'))
        for m in range(3): c.rectangle((X+A*.28)*g,(Y+B*.42+m*g*.0+m*.9)*g,A*(.46-.1*m)*g,g*.32); c.fill()
    im=aim(s); x,y=rejilla(w,h); im*=(.55+.60*np.clip(x/(w/h)*1.15-.05+(.5-y)*.25,0,1))[...,None]; return grano(im,1.4)

def radar(w,h,ch):
    im=relieve(w,h,ch)*.62; im=im*np.array([.55,.95,1.25],np.float32); s=cairo.ImageSurface(cairo.FORMAT_ARGB32,w,h); c=cairo.Context(s); u=h/1080; cx,cy=(w*.70,h*.46) if not ch else (w*.56,h*.46); C=rgb('#7fe3ff'); 
    def li(al,g): c.set_source_rgba(*C,al); c.set_line_width(g*u)
    for q,al,g in ((90,.5,1.5),(180,.38,1.3),(270,.38,1.3),(360,.62,2.)): c.arc(cx,cy,q*u,0,6.2832); li(al,g); c.stroke()
    for k in range(72): t=k*math.pi/36; L=22 if k%6==0 else 10; c.move_to(cx+math.cos(t)*372*u,cy+math.sin(t)*372*u); c.line_to(cx+math.cos(t)*(372+L)*u,cy+math.sin(t)*(372+L)*u); li(.8 if k%6==0 else .4,1.6); c.stroke()
    for t in (0,math.pi/2): c.move_to(cx-math.cos(t)*360*u,cy-math.sin(t)*360*u); c.line_to(cx+math.cos(t)*360*u,cy+math.sin(t)*360*u); li(.25,1.2); c.stroke()
    for k in range(60): c.move_to(cx,cy); c.arc(cx,cy,360*u,-1.05-k*.016,-1.05-k*.016+.018); c.close_path(); c.set_source_rgba(*C,.26*(1-k/60)**1.6); c.fill()
    c.move_to(cx,cy); c.line_to(cx+math.cos(-1.05)*360*u,cy+math.sin(-1.05)*360*u); li(.95,2.2); c.stroke()
    def rombo(X,Y,k,co,al=1): c.move_to(X,Y-k); c.line_to(X+k,Y); c.line_to(X,Y+k); c.line_to(X-k,Y); c.close_path(); c.set_source_rgba(*rgb(co),al)
    for q,t,co in ((240,-1.5,'#ff9a4a'),(140,-2.1,'#ff9a4a'),(300,.5,'#ff9a4a'),(210,2.4,'#ff9a4a')): X,Y=cx+math.cos(t)*q*u,cy+math.sin(t)*q*u; rombo(X,Y,9*u,co); c.fill(); rombo(X,Y,18*u,co,.7); c.set_line_width(1.8*u); c.stroke()
    c.move_to(cx,cy-13*u); c.line_to(cx+10*u,cy+11*u); c.line_to(cx,cy+5*u); c.line_to(cx-10*u,cy+11*u); c.close_path(); c.set_source_rgb(1,1,1); c.fill()
    m=36*u; L=70*u
    for X,Y,a,b in ((m,m,1,1),(w-m,m,-1,1),(m,h-m,1,-1),(w-m,h-m,-1,-1)): c.move_to(X,Y+b*L); c.line_to(X,Y); c.line_to(X+a*L,Y); li(.75,2.4); c.stroke()
    s.flush(); b=np.frombuffer(bytes(s.get_data()),np.uint8).reshape(h,-1,4)[:,:w].astype(np.float32); A=b[...,3:]/255; f=b[...,2::-1]; return np.minimum(255,im*(1-A)+f+cv2.GaussianBlur(f,(0,0),h/120)*.55)

def piezas(w,h,ch):
    # colección de objetos de juego en línea, sobre claro
    s,c=lienzo(w,h); c.set_source_rgb(*rgb('#eef0ee')); c.paint(); L=h/6; r=np.random.default_rng(83+ch); INK='#22262e'; PA=['#ff6b4a','#2f6fed','#f2b632','#1fa67a','#8a63d2']; c.set_line_join(cairo.LINE_JOIN_ROUND); c.set_line_cap(cairo.LINE_CAP_ROUND); G=L*.030
    def rr(x,y,a,b,q): c.new_sub_path(); c.arc(x+a-q,y+q,q,-math.pi/2,0); c.arc(x+a-q,y+b-q,q,0,math.pi/2); c.arc(x+q,y+b-q,q,math.pi/2,math.pi); c.arc(x+q,y+q,q,math.pi,1.5*math.pi); c.close_path()
    def pin(f,b=True): c.set_source_rgb(*rgb(f)); c.fill_preserve() if b else c.fill(); (c.set_source_rgb(*rgb(INK)),c.set_line_width(G),c.stroke()) if b else None
    u=L*.34
    def cartucho(k): rr(-u*.8,-u,u*1.6,u*2,u*.16); pin(k); rr(-u*.55,-u*.55,u*1.1,u*.95,u*.08); pin('#ffffff'); [ (c.move_to(q*u,-u*.98),c.line_to(q*u,-u*.75),c.stroke()) for q in (-.4,-.2,0,.2,.4)]; c.move_to(-u*.2,u*.66); c.line_to(u*.2,u*.66); c.line_to(0,u*.86); c.close_path(); pin(INK,False)
    def cd(k): c.arc(0,0,u,0,6.2832); pin(k); c.arc(0,0,u*.42,0,6.2832); pin('#ffffff'); c.arc(0,0,u*.15,0,6.2832); pin('#eef0ee'); c.arc(0,0,u*.76,-1.3,-.4); c.set_source_rgb(1,1,1); c.set_line_width(G*1.4); c.stroke()
    def cruz(k): q=u*.34; c.move_to(-q,-u); [c.line_to(a*u if abs(a)==1 else a*q*3 if False else a,b) for a,b in ((q,-u),(q,-q),(u,-q),(u,q),(q,q),(q,u),(-q,u),(-q,q),(-u,q),(-u,-q),(-q,-q))]; c.close_path(); pin(k); c.arc(0,0,q*.55,0,6.2832); pin('#ffffff')
    def mando(k): c.move_to(-u*.7,-u*.62); c.curve_to(-u*.3,-u*.78,u*.3,-u*.78,u*.7,-u*.62); c.curve_to(u*1.15,-u*.5,u*1.45,u*.75,u*1.05,u*.85); c.curve_to(u*.75,u*.92,u*.62,u*.35,u*.3,u*.35); c.line_to(-u*.3,u*.35); c.curve_to(-u*.62,u*.35,-u*.75,u*.92,-u*1.05,u*.85); c.curve_to(-u*1.45,u*.75,-u*1.15,-u*.5,-u*.7,-u*.62); c.close_path(); pin(k); [ (c.arc(a*u,b*u,q*u,0,6.2832),pin(f)) for a,b,q,f in ((-.62,-.18,.21,'#ffffff'),(.36,.08,.18,'#ffffff'),(.66,-.36,.09,INK),(.84,-.18,.09,INK),(.66,0,.09,INK),(.48,-.18,.09,INK))]
    def portatil(k): rr(-u*1.25,-u*.62,u*2.5,u*1.24,u*.36); pin(k); rr(-u*.7,-u*.42,u*1.4,u*.84,u*.06); pin('#bfe3d4'); [ (c.arc(a*u,b*u,u*.10,0,6.2832),pin('#ffffff')) for a,b in ((.98,-.2),(.98,.14),(-.98,-.2))]
    def moneda(k): c.arc(0,0,u*.85,0,6.2832); pin(k); c.arc(0,0,u*.62,0,6.2832); c.set_source_rgb(*rgb(INK)); c.set_line_width(G*.8); c.stroke(); rr(-u*.13,-u*.36,u*.26,u*.72,u*.1); pin('#ffffff')
    def cora(k): c.move_to(0,u*.85); c.curve_to(-u*1.35,-u*.05,-u*.75,-u*1.05,0,-u*.38); c.curve_to(u*.75,-u*1.05,u*1.35,-u*.05,0,u*.85); c.close_path(); pin(k); c.arc(-u*.42,-u*.28,u*.13,0,6.2832); pin('#ffffff',False)
    def palanca(k): rr(-u*.85,u*.35,u*1.7,u*.55,u*.14); pin('#ffffff'); c.move_to(0,u*.35); c.line_to(0,-u*.35); c.set_source_rgb(*rgb(INK)); c.set_line_width(G*3); c.stroke(); c.arc(0,-u*.55,u*.38,0,6.2832); pin(k); c.arc(u*.55,u*.62,u*.12,0,6.2832); pin(k)
    def espada(k): c.rotate(math.pi/4); c.move_to(0,-u*1.15); c.line_to(u*.17,-u*.92); c.line_to(u*.17,u*.35); c.line_to(-u*.17,u*.35); c.line_to(-u*.17,-u*.92); c.close_path(); pin('#ffffff'); rr(-u*.5,u*.35,u,u*.18,u*.08); pin(k); rr(-u*.10,u*.53,u*.2,u*.5,u*.08); pin(k)
    O=[cartucho,cd,cruz,mando,portatil,moneda,cora,palanca,espada]; k=0; ant=None
    for j in range(-1,8):
        for i in range(-1,int(w/L)+2):
            X=i*L*1.12+(L*.56 if j%2 else 0); Y=j*L*.95+L*.30; o=int(r.integers(0,9)); 
            while o==ant: o=int(r.integers(0,9))
            ant=o; c.save(); c.translate(X,Y); c.rotate(r.uniform(-.28,.28)); O[o](PA[int(r.integers(0,5))]); c.restore()
    im=aim(s); x,y=rejilla(w,h); q=np.clip(.80-.55*np.clip((x/(w/h)-.30)*1.8,0,1)+.35*np.clip(y-.62,0,1),0,.86)[...,None]; return im*(1-q)+hx('#eef0ee')*q

def tarjetas(w,h,ch): return vidrio(w,h,ch)
T=dict(pixel=pixel,plataformas=plataformas,recreativa=recreativa,carretera=carretera,poligonal=poligonal,vectorial=vectorial,mazmorra=mazmorra,tablero=tablero,mapa=mapa_mundo,disco=disco,placa=placa,radar=radar,piezas=piezas,tarjetas=tarjetas)
if __name__=='__main__':
    for n in (sys.argv[1].split(',') if len(sys.argv)>1 else T):
        try:
            for ch,(w,h) in ((False,(1920,1080)),(True,(1240,1080))): guarda(n,T[n](w,h,ch),ch)
            print(n,os.path.getsize(f'{OUT}{n}.webp')//1024,os.path.getsize(f'{OUT}{n}-2.webp')//1024,flush=True)
        except Exception as e:
            import traceback; print(n,'FALLO',e); print(traceback.format_exc().splitlines()[-3])
