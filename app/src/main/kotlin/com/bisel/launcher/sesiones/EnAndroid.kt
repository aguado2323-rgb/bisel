package com.bisel.launcher.sesiones

import android.os.SystemClock
import com.bisel.launcher.Biblioteca
import com.bisel.launcher.Consola
import com.bisel.launcher.Perfil
import com.bisel.launcher.Sistema
import java.io.File

/** La consola de verdad. Congelar, mover y los perfiles solo existen en las de AYN. */
class AparatoAndroid(private val sistema: Sistema) : Aparato {
    override fun hora() = System.currentTimeMillis()
    override fun despierta() = SystemClock.uptimeMillis()
    override fun encendido() = sistema.encendidos()
    override fun existePantalla(pantalla: Int) = sistema.existePantalla(pantalla)
    override fun lanzar(p: Pedido): Result<Unit> = if (p.instalado != null) sistema.lanzar(p.instalado, p.juego, p.pantalla, p.seguir, p.quieto) else sistema.abrir(p.app!!, p.pantalla, p.quieto)
    override fun cerrar(paquete: String) = sistema.cerrar(paquete)
    override fun congelar(paquete: String, si: Boolean) = Consola.congelar(paquete, si)
    override fun sigue(paquete: String) = Consola.sigue(paquete)
    override fun delante(pantalla: Int) = Consola.delante(pantalla)
    override fun encendida() = sistema.encendida
    override fun mover(paquete: String, pantalla: Int) = Consola.mover(paquete, pantalla)
    override fun poner(p: Perfil): Perfil? = if (Consola.disponible) Consola.leer().also { Consola.aplicar(p) } else null
}

class SitioAndroid(private val sistema: Sistema) : Sincronia.Sitio {
    override val privada: File get() = sistema.contexto.filesDir
    override val trabajo: File get() = Consola.carpetaTrabajo(sistema.contexto)
    override val publica: File get() = Biblioteca.publica
    override fun volumenes(): List<File> = sistema.volumenes()
    override val conPermisos: Boolean get() = Consola.disponible
    override fun ejecutar(guion: String): String? = Consola.guion(sistema.contexto, guion)
}
