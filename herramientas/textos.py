import re,glob,json,sys,os
R='/home/claude/bisel/'
def lits(s):
    """Literales de Kotlin con sus plantillas: (texto con {n}, contexto de linea)"""
    out=[];n=len(s)
    def cad(i,trip):
        # i: tras las comillas de apertura
        b='';k=0
        while i<n:
            if trip:
                if s.startswith('"""',i): return b,i+3
            else:
                if s[i]=='"': return b,i+1
                if s[i]=='\\':
                    if s[i+1]=='u': b+=chr(int(s[i+2:i+6],16)); i+=6; continue
                    b+={'n':'\n','t':'\t','"':'"','\\':'\\','$':'$',"'":"'"}.get(s[i+1],s[i+1]); i+=2; continue
            if s[i]=='$' and i+1<n and s[i+1]=='{':
                i=cod(i+2,'}'); b+='{%d}'%k; k+=1; continue
            m=re.match(r'\$[A-Za-z_]\w*',s[i:i+60])
            if m: i+=len(m.group()); b+='{%d}'%k; k+=1; continue
            b+=s[i]; i+=1
        return b,i
    def cod(i,fin):
        d=0
        while i<n:
            ch=s[i]
            if s.startswith('//',i): i=s.find('\n',i); i=n if i<0 else i; continue
            if s.startswith('/*',i): i=s.find('*/',i)+2; continue
            if s.startswith('"""',i): a=i; b,i=cad(i+3,True); out.append((b,a,True)); continue
            if ch=='"': a=i; b,i=cad(i+1,False); out.append((b,a,False)); continue
            if ch=="'":
                m=re.match(r"'(\\u[0-9a-fA-F]{4}|\\.|[^'\\])'",s[i:i+10])
                if m: i+=len(m.group()); continue
            if ch=='{': d+=1
            if ch=='}':
                if d==0 and fin: return i+1
                d-=1
            i+=1
        return i
    cod(0,None); return out
if __name__=='__main__':
    vistos={}
    for f in sorted(glob.glob(R+'app/src/main/kotlin/**/*.kt',recursive=True)+glob.glob(R+'nucleo/src/main/kotlin/**/*.kt',recursive=True)):
        s=open(f).read()
        for b,a,t in lits(s):
            if t: continue
            x=re.sub(r'\{\d+\}','',b)
            if not re.search(r'[A-Za-zÁÉÍÓÚáéíóúñ]{2}',x): continue
            l=s.rfind('\n',0,a)+1; e=s.find('\n',a); lin=s[l:e]
            vistos.setdefault(b,[]).append((os.path.basename(f),s.count('\n',0,a)+1,s[max(l,a-45):a],s[a:a+0]))
    json.dump(vistos,open('/tmp/kt/lits.json','w'),ensure_ascii=False,indent=0); print(len(vistos))
