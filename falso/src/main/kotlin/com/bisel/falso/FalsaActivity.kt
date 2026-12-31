package com.bisel.falso

import android.app.Activity
import android.app.Presentation
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Color
import android.graphics.drawable.Icon
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.provider.Settings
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
        intent.getStringExtra("acceso")?.let(::accesos)
        if (Settings.Global.getInt(contentResolver, "falso_relleno", 0) == 1) relleno()
        setContentView(TextView(this).apply { text = lineas.joinToString("\n"); textSize = 20f; setPadding(40, 40, 40, 40); setTextColor(Color.WHITE); setBackgroundColor(0xFF204060.toInt()) })
    }

    private var otra: Presentation? = null

    /** Lo que hacen Peanuts, Azahar o melonDS: ocupar la otra pantalla con una ventana suya, sin actividad. */
    private fun relleno() {
        val d = getSystemService(DisplayManager::class.java).displays.firstOrNull { it.displayId != display?.displayId } ?: return
        otra = Presentation(this, d).apply { setContentView(TextView(context).apply { text = "RELLENO"; textSize = 40f; setTextColor(Color.WHITE); setBackgroundColor(0xFF703030.toInt()) }); show() }
    }

    override fun onDestroy() { otra?.dismiss(); super.onDestroy() }

    /** Lo que hace Nightjar: los últimos juegos en su icono y un acceso directo que se crea a mano. */
    private fun accesos(pc: String) {
        val m = getSystemService(ShortcutManager::class.java)
        fun uno(id: String, nombre: String) = ShortcutInfo.Builder(this, id).setShortLabel(nombre).setIcon(Icon.createWithResource(this, android.R.drawable.sym_def_app_icon)).setIntent(Intent(this, FalsaActivity::class.java).setAction("ACCESO")).build()
        m.dynamicShortcuts = listOf(uno("recent:$pc:app:99999999-aaaa-bbbb-cccc-000000000001", "Prey (2017)"), uno("recent:${pc}777", "Hollow Knight"), uno(pc, "Torre"))
        window.decorView.postDelayed({ Log.i("FALSO", "acceso pedido=" + m.requestPinShortcut(uno("$pc:app:99999999-aaaa-bbbb-cccc-000000000002", "Balatro (Torre)"), null)) }, 1_500)
    }
}
