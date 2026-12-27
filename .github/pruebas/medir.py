"""Añade marcas de tiempo al código antes de compilar, en la versión anterior y en la nueva. No va en la app publicada."""
import sys
C = sys.argv[1] + '/app/src/main/kotlin/com/bisel/launcher/'
LOG = 'android.util.Log.i("MEDIDA", '

def cambia(archivo, viejo, nuevo, *otras):
    # Con otras formas de escribirlo, por versiones: se usa la que esté.
    t = open(C + archivo).read()
    for v, n in otras:
        if viejo not in t: viejo, nuevo = v, n
    s = open(C + archivo).read()
    assert s.count(viejo) == 1, (archivo, viejo, s.count(viejo))
    open(C + archivo, 'w').write(s.replace(viejo, nuevo))

cambia('Estado.kt', '    fun cambiar(f: Ajustes.() -> Ajustes) {', '    fun cambiar(f: Ajustes.() -> Ajustes) { val t0 = System.nanoTime(); cambiarYa(f); ' + LOG + '"cambiar ${(System.nanoTime() - t0) / 1000}") }\n\n    private fun cambiarYa(f: Ajustes.() -> Ajustes) {')
cambia('Estado.kt', '        gustos()\n        recolocar()\n', '        val t1 = System.nanoTime(); gustos(); val t2 = System.nanoTime(); recolocar()\n        ' + LOG + '"gustos ${(t2 - t1) / 1000}"); ' + LOG + '"recolocar ${(System.nanoTime() - t2) / 1000}")\n',
    ('        if (c.mueveListas || vista is Vista.Lista || vista is Vista.Asistente) recolocar()\n', '        val t2 = System.nanoTime(); if (c.mueveListas || vista is Vista.Lista || vista is Vista.Asistente) recolocar()\n        ' + LOG + '"recolocar ${(System.nanoTime() - t2) / 1000}")\n'))
cambia('Estado.kt', '        val empezado = SystemClock.uptimeMillis()\n        val pantalla', '        val empezado = SystemClock.uptimeMillis(); ' + LOG + '"pulsado")\n        val pantalla')
cambia('Estado.kt', '                val a = ajustes\n                // La foto', '                val a = ajustes; ' + LOG + '"empieza")\n                // La foto')
cambia('Estado.kt', ').also(sincronia::recordar)\n                }\n', ').also(sincronia::recordar)\n                }\n                ' + LOG + '"preparado")\n')
cambia('Estado.kt', '    fun alVolver(pantalla: Int) {\n', '    fun alVolver(pantalla: Int) {\n        ' + LOG + '"vuelta")\n')
cambia('Ajustes.kt', '    fun texto(): String = json.encodeToString(this)', '    fun texto(): String { val t0 = System.nanoTime(); val t = json.encodeToString(this); ' + LOG + '"texto ${(System.nanoTime() - t0) / 1000} ${if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) "main" else "aparte"}"); return t }')
