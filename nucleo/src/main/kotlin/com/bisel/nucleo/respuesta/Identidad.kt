package com.bisel.nucleo.respuesta

/** Cómo va la carga de una muestra. */
enum class Carga { FALTA, PENDIENTE, LISTA, FALLIDA }

/** De dónde sale lo que se oye. */
enum class Origen { IMPORTADO, SIGNATURE, RESPALDO, NADA }

/**
 * La identidad sonora de Bisel es Signature y no se elige: cambia, acción por acción, quien importa sus sonidos. El perfil
 * de movimiento no entra aquí, porque solo decide el volumen.
 */
object Identidad {
    /**
     * Lo que está aún cargando no se sustituye por otra cosa: al arrancar, antes nada que un sonido que no toca. Solo se
     * pasa al siguiente cuando el archivo no se ha podido leer.
     */
    fun resuelve(importado: Carga, signature: Carga): Origen = when (importado) {
        Carga.LISTA -> Origen.IMPORTADO
        Carga.PENDIENTE -> Origen.NADA
        Carga.FALTA, Carga.FALLIDA -> when (signature) {
            Carga.LISTA -> Origen.SIGNATURE
            Carga.PENDIENTE -> Origen.NADA
            Carga.FALTA, Carga.FALLIDA -> Origen.RESPALDO
        }
    }

    /** Lo que sonaba antes de Signature: una de dos muestras a cierta altura. */
    class Respaldo(val acepta: Boolean, val altura: Float, val fuerza: Float)

    fun respaldo(s: Sonido): Respaldo? = when (s) {
        Sonido.MOVER_1, Sonido.MOVER_2, Sonido.MOVER_3, Sonido.RAPIDO -> Respaldo(false, 1f, .5f)
        Sonido.SECCION -> Respaldo(false, 1.25f, .6f)
        Sonido.TOPE -> Respaldo(false, .6f, .6f)
        Sonido.VOLVER, Sonido.CERRAR_MENU -> Respaldo(true, .8f, .7f)
        Sonido.ERROR -> Respaldo(true, .6f, .9f)
        Sonido.ACEPTAR, Sonido.ABRIR_MENU, Sonido.ACTIVAR, Sonido.DESACTIVAR, Sonido.FAVORITO, Sonido.LANZAR -> Respaldo(true, 1f, .8f)
        // El vídeo de bienvenida lleva su propio sonido, y a completado lo acompaña un aviso escrito.
        Sonido.COMPLETADO, Sonido.BIENVENIDA -> null
    }
}
