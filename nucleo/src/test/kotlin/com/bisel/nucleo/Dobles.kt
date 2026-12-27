package com.bisel.nucleo

import java.io.ByteArrayOutputStream

/** Los bytes del paquete, para estropearlos a mano o servirlos. */
fun PaquetePartida.zip(): ByteArray = ByteArrayOutputStream().also(::escribir).toByteArray()
