package com.bisel.nucleo

/**
 * Qué se ve en la pantalla en la que no se juega, según «dumpsys window windows». Un emulador puede enseñar algo ahí sin abrir ninguna
 * actividad: solo se ve aquí. Lo mira la propia consola y contesta con una palabra, porque la lista entera es larga y el servicio de AYN no la entrega.
 */
object Ventanas {
    private const val D = '$'

    /** Recibe el juego, la pantalla y Bisel. Las ventanas van de la de más arriba a la de más abajo. Del juego cuenta cualquiera; de las demás apps, solo las que no son avisos ni barras. */
    val guion = """
        dumpsys window windows | awk -v juego="${D}1" -v en="${D}2" -v bisel="${D}3" '
        /Window #/ { n++; aqui = 0; de = ""; tipo = "" }
        match(${D}0, /mDisplayId=[0-9]+/) { aqui = (substr(${D}0, RSTART + 11, RLENGTH - 11) == en) }
        match(${D}0, / package=[A-Za-z0-9_.]+/) { de = substr(${D}0, RSTART + 9, RLENGTH - 9) }
        match(${D}0, / ty=[A-Z_]+/) { tipo = substr(${D}0, RSTART + 4, RLENGTH - 4) }
        /isVisible=true/ && aqui && !visto {
          if (de == bisel) { if (tipo == "BASE_APPLICATION") visto = 1 }
          else if (de == juego || (de != "android" && de != "com.android.systemui" && tipo ~ /^(BASE_APPLICATION|APPLICATION|PRESENTATION|PRIVATE_PRESENTATION)${D}/)) { si = 1; visto = 1 }
        }
        END { if (n) print (si ? "si" : "no") }'
    """.trimIndent() + "\n"

    /** Lo que ha contestado. Nulo si no se ha podido mirar. */
    fun leer(respuesta: String?): Boolean? = when (respuesta?.trim()) { "si" -> true; "no" -> false; else -> null }
}
