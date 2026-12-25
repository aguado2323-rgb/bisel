package com.bisel.launcher

import android.app.ActivityManager
import android.app.ActivityOptions
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.Settings
import android.view.Display
import androidx.core.content.FileProvider
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Emuladores
import com.bisel.nucleo.Instalado
import com.bisel.nucleo.Juego
import java.io.File

data class AppInstalada(val paquete: String, val actividad: String, val nombre: String, val juego: Boolean)

/** Lo que el launcher le pide a Android: apps, pantallas, almacenamiento y arranque de juegos. */
class Sistema(private val contexto: Context) {
    private val pm = contexto.packageManager

    fun apps(): List<AppInstalada> {
        val consulta = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(consulta, PackageManager.ResolveInfoFlags.of(0))
            .filter { it.activityInfo.packageName != contexto.packageName }
            .map {
                AppInstalada(
                    it.activityInfo.packageName, it.activityInfo.name, it.loadLabel(pm).toString(),
                    it.activityInfo.applicationInfo.let { i -> @Suppress("DEPRECATION") (i.category == android.content.pm.ApplicationInfo.CATEGORY_GAME || i.flags and android.content.pm.ApplicationInfo.FLAG_IS_GAME != 0) }
                )
            }
            .distinctBy { it.paquete }.sortedBy { it.nombre.lowercase() }
    }

    fun icono(app: AppInstalada): Drawable? = runCatching { pm.getActivityIcon(ComponentName(app.paquete, app.actividad)) }.getOrNull()

    /** La segunda pantalla integrada o conectada, si la hay. */
    fun segundaPantalla(): Display? = contexto.getSystemService(DisplayManager::class.java).displays
        .filter { it.displayId != Display.DEFAULT_DISPLAY && it.flags and Display.FLAG_PRIVATE == 0 && it.state != Display.STATE_OFF }
        .minByOrNull { it.displayId }

    fun accesoArchivos(): Boolean = Environment.isExternalStorageManager()

    fun volumenes(): List<File> = contexto.getSystemService(StorageManager::class.java).storageVolumes.mapNotNull { it.directory }

    /** Busca carpetas de ROMs con nombres habituales y, si no hay, las que contienen carpetas de consolas. */
    fun raicesProbables(): List<File> = volumenes().flatMap { volumen ->
        val candidatas = listOf(volumen) + (volumen.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") && it.name != "Android" } ?: emptyList())
        val conNombre = (candidatas + candidatas.drop(1).flatMap { it.listFiles()?.filter { h -> h.isDirectory } ?: emptyList() })
            .filter { Consolas.normalizar(it.name) in setOf("roms", "rom", "juegos", "games", "emulacion", "emulation") }
            .filter { consolasDentro(it) > 0 }
        conNombre.ifEmpty { candidatas.filter { consolasDentro(it) >= 2 } }
    }.distinctBy { it.absolutePath }

    fun consolasDentro(carpeta: File): Int = carpeta.listFiles()?.count { it.isDirectory && Consolas.porCarpeta(it.name) != null } ?: 0

    /**
     * Abre el juego en esa pantalla. Con [seguir], la misma orden sin limpiar la tarea: si el emulador sigue
     * abierto, Android solo lo trae delante; si ya no está, arranca el juego.
     */
    fun lanzar(instalado: Instalado, juego: Juego, pantalla: Int, seguir: Boolean = false): Result<Unit> = runCatching {
        val orden = Emuladores.orden(instalado, juego, Environment.getExternalStorageDirectory().absolutePath)
        val intent = Intent(orden.accion).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or if (seguir) 0 else Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val actividad = orden.actividad
        if (actividad != null) intent.component = ComponentName(orden.paquete, actividad) else intent.setPackage(orden.paquete)
        orden.extras.forEach { (clave, valor) ->
            when (valor) {
                is Int -> intent.putExtra(clave, valor)
                is Boolean -> intent.putExtra(clave, valor)
                else -> intent.putExtra(clave, valor.toString())
            }
        }
        orden.archivoUri?.let { ruta ->
            val uri: Uri = FileProvider.getUriForFile(contexto, contexto.packageName + ".archivos", File(ruta))
            intent.data = uri
            intent.clipData = ClipData.newRawUri(null, uri)
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            contexto.grantUriPermission(orden.paquete, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            orden.extraUri?.let { intent.putExtra(it, uri.toString()) }
        }
        if (orden.actividad == null) {
            contexto.startActivity(pm.getLaunchIntentForPackage(orden.paquete) ?: error("No se puede abrir ${orden.paquete}"), en(pantalla))
        } else {
            contexto.startActivity(intent, en(pantalla))
        }
    }

    fun abrir(app: AppInstalada, pantalla: Int): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(ComponentName(app.paquete, app.actividad))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        contexto.startActivity(intent, en(pantalla))
    }

    /** Cierra un emulador que está en segundo plano. Falso si no hay forma: desde Android 14 una app no puede cerrar otra. */
    fun cerrar(paquete: String): Boolean {
        if (Consola.cerrar(paquete)) return true
        if (Build.VERSION.SDK_INT >= 34) return false
        return runCatching { contexto.getSystemService(ActivityManager::class.java).killBackgroundProcesses(paquete) }.isSuccess
    }

    fun portapapeles(): String? = contexto.getSystemService(ClipboardManager::class.java).primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(contexto)?.toString()?.takeIf { it.isNotBlank() }

    fun esInicio(): Boolean = pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.ResolveInfoFlags.of(0))?.activityInfo?.packageName == contexto.packageName

    /** Cuántas veces se ha encendido la consola. */
    fun encendidos(): Int = Settings.Global.getInt(contexto.contentResolver, Settings.Global.BOOT_COUNT, 0)

    fun abrir(accion: String, conPaquete: Boolean = false): Result<Unit> = runCatching {
        val intent = Intent(accion).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (conPaquete) intent.data = Uri.fromParts("package", contexto.packageName, null)
        contexto.startActivity(intent)
    }

    fun informacion(paquete: String): Result<Unit> = runCatching { contexto.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", paquete, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    fun desinstalar(paquete: String): Result<Unit> = runCatching { contexto.startActivity(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", paquete, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    /** El usuario ha pedido a Android que ahorre batería. */
    fun ahorro(): Boolean = contexto.getSystemService(android.os.PowerManager::class.java).isPowerSaveMode

    fun abrirSecundaria(pantalla: Int): Result<Unit> = runCatching {
        contexto.startActivity(
            Intent(contexto, SecundariaActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
            en(pantalla)
        )
    }

    private fun en(pantalla: Int) = ActivityOptions.makeBasic().setLaunchDisplayId(pantalla).toBundle()

    companion object {
        /** Apps de PC y de streaming que van a su propia pestaña. */
        val paquetesPc = listOf(
            "com.droiddeck.*", "app.gamenative*", "com.xiaoji.egggame*", "gamehub.lite*", "com.butterpollo.client*", "com.limelight*",
            "com.moonlight*", "psplay.grill.com", "com.playstation.remoteplay", "com.valvesoftware.*", "com.winlator*", "com.micewine*",
            "com.butterpollo*", "com.microsoft.xcloud*", "com.gamepass*", "com.nvidia.geforcenow*", "com.mobox*"
        )
    }
}
