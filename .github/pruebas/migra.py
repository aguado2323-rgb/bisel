import json,re,sys,html,os,hashlib
def prefs(p): 
    t=open(p).read(); return t, html.unescape(re.search(r'<string name="ajustes">(.*?)</string>',t,re.S).group(1))
if sys.argv[1]=='siembra':
    t,a=prefs('/tmp/bisel.xml'); a=json.loads(a); ids=[j['i'] for j in json.load(open('/tmp/juegos.json'))]
    print('juegos',len(ids),ids[:4])
    H=1798300000000
    a.update(favoritos=ids[:5],ocultos=ids[5:7],titulos={ids[1]:'Título ñ puesto a mano'},notas={ids[2]:'Voy por el capítulo 3'},acento='AZUL',letra=110,volumenInterfaz=30,columnasJuegos=5,partidasSolas=True)
    h=a.get('historial',{}); r=lambda i:{'ultima':H-i*86400000,'minutos':17+i}
    for i,x in enumerate(ids[8:18]): h.setdefault(x,r(i))
    a['historial']=h
    n=html.escape(json.dumps(a,ensure_ascii=False,separators=(',',':')),quote=True)
    open('/tmp/bisel-nuevo.xml','w').write(re.sub(r'(<string name="ajustes">).*?(</string>)',lambda m:m[1]+n+m[2],t,flags=re.S))
    json.dump({'2026-12-%02d'%d:{ids[8]:d,ids[9]:3} for d in range(1,20)},open('/tmp/diario.json','w'))
else:
    x,y='/tmp/antes','/tmp/despues'; mal=0
    def di(ok,q):
        global mal; mal+=not ok; print(('BIEN ' if ok else 'MAL ')+q)
    A,B=[json.loads(prefs(p+'/prefs/bisel.xml')[1]) for p in (x,y)]
    d={k:(A.get(k),B.get(k)) for k in A.keys()|B.keys() if A.get(k)!=B.get(k)}
    di(not d,f'ajustes iguales: {len(A)} valores guardados'+(f', distintos {str(d)[:900]}' if d else ''))
    di(len(B.get('favoritos',[]))==5 and len(B.get('ocultos',[]))==2 and len(B.get('historial',{}))>=10,f"favoritos {len(B.get('favoritos',[]))}, ocultos {len(B.get('ocultos',[]))}, historial {len(B.get('historial',{}))}, títulos {B.get('titulos')}, notas {B.get('notas')}")
    J,K=[json.load(open(p+'/files/biblioteca/juegos.json')) for p in (x,y)]
    ij,ik=[{j['i']:j for j in l} for l in (J,K)]
    di(not ij.keys()-ik.keys(),f'juegos: {len(ij)} antes, {len(ik)} después, perdidos {sorted(ij.keys()-ik.keys())}, nuevos {sorted(ik.keys()-ij.keys())}')
    di(all(ij[i]==ik[i] for i in ij.keys()&ik.keys()),'cada juego conserva identificador, ruta y consola')
    for f in ('fichas.json','diario.json','romm.json','compartido.json','buscados.json','modelos'):
        p=[f'{q}/files/{f}' if os.path.exists(f'{q}/files/{f}') else f'{q}/files/biblioteca/{f}' for q in (x,y)]
        if not os.path.exists(p[0]): print('   sin',f); continue
        a,b=[json.load(open(q)) if os.path.exists(q) else None for q in p]
        if isinstance(a,dict): m=[k for k in a if b is None or k not in b]; c=[k for k in a if b and k in b and a[k]!=b[k]]; di(not m,f'{f}: {len(a)} entradas, perdidas {m[:5]}, cambiadas {c[:5]}')
        else: di(a==b or (b is not None and len(b)>=len(a)),f'{f}: {len(a)} antes, {len(b or [])} después')
    s=[open(p+'/prefs/secretos.xml').read() if os.path.exists(p+'/prefs/secretos.xml') else '' for p in (x,y)]
    di(s[0]!='' and s[0]==s[1],'cuenta de RomM guardada, sin cambios')
    t=[dict(reversed(l.rstrip('\n').split('  ',1)) for l in open(p+'/tarjeta.txt') if '  ' in l) for p in (x,y)]
    falta=[f for f in t[0] if f not in t[1]]; otro=[f for f in t[0] if f in t[1] and t[0][f]!=t[1][f]]
    di(not falta and not otro,f'archivos de la tarjeta: {len(t[0])} antes, {len(t[1])} después, faltan {falta[:8]}, cambiados {otro[:8]}')
    di(sum(1 for f in t[1] if 'Coleccion.bisel.zip' in f or 'Mia.parte' in f or 'apuntes.bisel-tmp' in f)==3,'carpetas y archivos ajenos con nombre de temporal, intactos')
    print('PERDIDAS' if mal else 'NO SE PIERDE NADA',mal)
