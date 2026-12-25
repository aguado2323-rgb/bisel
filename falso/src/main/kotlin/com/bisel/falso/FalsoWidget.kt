package com.bisel.falso

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews

/** Un widget como los de PXPlay: casi todo abre el juego y un botón pequeño despierta la consola. */
class FalsoWidget : AppWidgetProvider() {
    override fun onUpdate(contexto: Context, gestor: AppWidgetManager, ids: IntArray) = ids.forEach { pintar(contexto, gestor, it) }

    companion object {
        fun pintar(c: Context, g: AppWidgetManager, id: Int) {
            fun abre(que: String, n: Int) = PendingIntent.getActivity(c, id * 10 + n, Intent(c, FalsaActivity::class.java).setAction(que).putExtra("widget", id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            g.updateAppWidget(id, RemoteViews(c.packageName, R.layout.widget).apply { setOnClickPendingIntent(R.id.juego, abre("JUGAR", 1)); setOnClickPendingIntent(R.id.despertar, abre("DESPERTAR", 2)) })
        }
    }
}

/** La pantalla en la que se elige el juego. Aquí elige sola. */
class ElegirActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        FalsoWidget.pintar(this, AppWidgetManager.getInstance(this), id)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        finish()
    }
}
