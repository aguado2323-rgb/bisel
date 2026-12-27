"""Añade marcas de tiempo al código antes de compilar, en la versión anterior y en la nueva. No va en la app publicada."""
import os, sys
C = sys.argv[1] + '/app/src/main/kotlin/com/bisel/launcher/'
LOG = 'android.util.Log.i("MEDIDA", '

def cambia(*formas):
    # Cada forma es (archivo, lo que hay, lo que se pone). Cambian con las versiones: se usa la primera que esté.
    for archivo, viejo, nuevo in formas:
        if not os.path.exists(C + archivo): continue
        s = open(C + archivo).read()
        if s.count(viejo) != 1: continue
        open(C + archivo, 'w').write(s.replace(viejo, nuevo))
        return
    sys.exit(f'Ya no está así: {formas}')

M = LOG + '"'
cambia(('Estado.kt', '    fun cambiar(f: Ajustes.() -> Ajustes) {', '    fun cambiar(f: Ajustes.() -> Ajustes) { val t0 = System.nanoTime(); cambiarYa(f); ' + M + 'cambiar ${(System.nanoTime() - t0) / 1000}") }\n\n    private fun cambiarYa(f: Ajustes.() -> Ajustes) {'))
cambia(('Estado.kt', '        gustos()\n        recolocar()\n', '        val t1 = System.nanoTime(); gustos(); val t2 = System.nanoTime(); recolocar()\n        ' + M + 'gustos ${(t2 - t1) / 1000}"); ' + M + 'recolocar ${(System.nanoTime() - t2) / 1000}")\n'),
    ('Estado.kt', '        if (c.mueveListas || vista is Vista.Lista || vista is Vista.Asistente) recolocar()\n', '        val t2 = System.nanoTime(); if (c.mueveListas || vista is Vista.Lista || vista is Vista.Asistente) recolocar()\n        ' + M + 'recolocar ${(System.nanoTime() - t2) / 1000}")\n'))
cambia(('sesiones/Sesiones.kt', '        val empezado = aparato.despierta()\n', '        val empezado = aparato.despierta(); ' + M + 'pulsado")\n'),
    ('Estado.kt', '        val empezado = SystemClock.uptimeMillis()\n        val pantalla', '        val empezado = SystemClock.uptimeMillis(); ' + M + 'pulsado")\n        val pantalla'))
cambia(('sesiones/Sesiones.kt', '            withContext(disco) { registro.recordar(s) }\n', '            withContext(disco) { registro.recordar(s) }; ' + M + 'preparado")\n'),
    ('Estado.kt', ').also(sincronia::recordar)\n                }\n', ').also(sincronia::recordar)\n                }\n                ' + M + 'preparado")\n'))
cambia(('Estado.kt', '    fun alVolver(pantalla: Int) {\n', '    fun alVolver(pantalla: Int) {\n        ' + M + 'vuelta")\n'))
cambia(('Ajustes.kt', '    fun texto(): String = json.encodeToString(this)', '    fun texto(): String { val t0 = System.nanoTime(); val t = json.encodeToString(this); ' + M + 'texto ${(System.nanoTime() - t0) / 1000} ${if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) "main" else "aparte"}"); return t }'))
