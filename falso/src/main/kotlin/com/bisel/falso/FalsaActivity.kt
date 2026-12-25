package com.bisel.falso

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import java.io.File

/** Enseña el intent recibido, comprueba que puede leer la ROM y guarda una partida como haría PPSSPP. */
class FalsaActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val lineas = mutableListOf(packageName, "accion=${intent.action}", "pantalla=${display?.displayId}")
        @Suppress("DEPRECATION")
        intent.extras?.keySet()?.sorted()?.forEach { k -> intent.extras?.get(k).let { lineas += "extra $k=$it (${it?.javaClass?.simpleName})" } }
        intent.data?.let { u -> lineas += "datos=$u"; lineas += "leido=" + runCatching { contentResolver.openInputStream(u)!!.use { it.readBytes().size } } }
        if (packageName == "org.ppsspp.ppsspp") lineas += "partida=" + runCatching {
            val f = File("/sdcard/PSP/SAVEDATA/ULES00001DATA/DATA.BIN").apply { parentFile!!.mkdirs() }
            val n = (if (f.exists()) f.readText().toInt() else 0) + 1
            f.writeText(n.toString())
            n
        }
        lineas.forEach { Log.i("FALSO", it) }
        setContentView(TextView(this).apply { text = lineas.joinToString("\n"); textSize = 20f; setPadding(40, 40, 40, 40); setTextColor(Color.WHITE); setBackgroundColor(0xFF204060.toInt()) })
    }
}
