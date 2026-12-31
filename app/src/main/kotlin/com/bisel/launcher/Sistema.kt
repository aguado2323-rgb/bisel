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
class Sistema(val contexto: Context) {
    private val pm = contexto.packageManager

    /** Cómo se llama la consola, para que se reconozca en la lista de aparatos de RomM. */
    val modelo: String = listOf(Build.MANUFACTURER, Build.MODEL).filter { it.isNotBlank() }.let { (if (it.size == 2 && it[1].startsWith(it[0], true)) it[1] else it.joinToString(" ")) }.ifEmpty { "Android" }
    val version: String = BuildConfig.VERSION_NAME

    /** Lo que trae esta versión de Bisel. */
    fun novedades(): String = runCatching { contexto.assets.open(if (com.bisel.nucleo.Textos.ingles) "novedades-en.txt" else "novedades.txt").bufferedReader().use { it.readText() } }.getOrDefault("")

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

    fun existePantalla(id: Int): Boolean = contexto.getSystemService(android.hardware.display.DisplayManager::class.java).getDisplay(id) != null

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

    fun consolasDentro(carpeta: File): Int = carpeta.listFiles()?.count { Consolas.porCarpeta(it.name) != null && it.isDirectory } ?: 0

    /**
     * Abre el juego en esa pantalla. Con [seguir], la misma orden sin limpiar la tarea: si el emulador sigue
     * abierto, Android solo lo trae delante; si ya no está, arranca el juego.
     */
    fun lanzar(instalado: Instalado, juego: Juego, pantalla: Int, seguir: Boolean = false, /** De golpe, sin la animación de Android. */ quieto: Boolean = false): Result<Unit> = runCatching {
        val orden = Emuladores.orden(instalado, juego, Environment.getExternalStorageDirectory().absolutePath)
        val intent = Intent(orden.accion).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or if (seguir) 0 else Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (quieto) intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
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
            if (orden.tipo != null) intent.setDataAndType(uri, orden.tipo) else if (!orden.soloExtra) intent.data = uri
            intent.clipData = ClipData.newRawUri(null, uri)
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            contexto.grantUriPermission(orden.paquete, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            orden.extraUri?.let { intent.putExtra(it, uri.toString()) }
        }
        if (orden.actividad == null) {
            contexto.startActivity((pm.getLaunchIntentForPackage(orden.paquete) ?: error("No se puede abrir ${orden.paquete}")).apply { if (quieto) addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION) }, en(pantalla))
        } else {
            contexto.startActivity(intent, en(pantalla))
        }
    }

    /** Abre el cliente de streaming en un PC concreto, o en un juego suyo. */
    fun abrirCliente(paquete: String, e: com.bisel.nucleo.EntradaStreaming, pantalla: Int): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_VIEW).setComponent(ComponentName(paquete, "com.limelight.ShortcutTrampoline")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        e.extras.forEach { (k, v) -> intent.putExtra(k, v.toString()) }
        contexto.startActivity(intent, en(pantalla))
    }

    fun abrir(app: AppInstalada, pantalla: Int, quieto: Boolean = false): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(ComponentName(app.paquete, app.actividad))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or if (quieto) Intent.FLAG_ACTIVITY_NO_ANIMATION else 0)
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

    /** En Android está quitada la respuesta al tocar: Bisel tampoco vibra. */
    val sinVibracion: Boolean get() = Settings.System.getInt(contexto.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0

    /** Android tiene quitadas las animaciones, y eso para también las de Bisel. */
    val sinAnimaciones: Boolean get() = Settings.Global.getFloat(contexto.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    /** La pantalla está encendida: si no, lo que tapa a Bisel es el reposo. */
    val encendida: Boolean get() = contexto.getSystemService(android.os.PowerManager::class.java).isInteractive

    /** Cuántas veces se ha encendido la consola. */
    fun encendidos(): Int = Settings.Global.getInt(contexto.contentResolver, Settings.Global.BOOT_COUNT, 0)

    fun abrirWeb(direccion: String): Result<Unit> = runCatching { contexto.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(direccion)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    fun abrir(accion: String, conPaquete: Boolean = false): Result<Unit> = runCatching {
        val intent = Intent(accion).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (conPaquete) intent.data = Uri.fromParts("package", contexto.packageName, null)
        contexto.startActivity(intent)
    }

    fun puedeEncima(): Boolean = Settings.canDrawOverlays(contexto)

    /**
     * Hay algo encima de Bisel en esa pantalla, con [paquete] jugando. En las consolas de AYN, si no se puede saber se da por hecho: vale más un botón
     * de sobra, que se quita, que no poder llegar al panel. En las demás solo se sabe si a Bisel se le deja leer el estado de Android, y eso solo se le da en las pruebas.
     */
    fun tapa(paquete: String, pantalla: Int): Boolean = if (Consola.disponible) Consola.tapa(contexto, paquete, pantalla) ?: true else ventanas()?.let { mirar(it, paquete, pantalla) } ?: false

    /** El mismo guion que en la consola, con la lista ya leída. */
    private fun mirar(lista: String, paquete: String, pantalla: Int): Boolean? = runCatching {
        val dir = File(contexto.cacheDir, "ventanas").apply { mkdirs() }
        File(dir, "lista").writeText(lista)
        val g = File(dir, "g.sh").apply { writeText("dumpsys() { cat '${dir.path}/lista'; }\n" + com.bisel.nucleo.Ventanas.guion) }
        com.bisel.nucleo.Ventanas.leer(ProcessBuilder("sh", g.path, paquete, "$pantalla", contexto.packageName).start().inputStream.bufferedReader().readText())
    }.getOrNull()

    @android.annotation.SuppressLint("PrivateApi", "DiscouragedPrivateApi")
    private fun ventanas(): String? {
        if (contexto.checkSelfPermission(android.Manifest.permission.DUMP) != android.content.pm.PackageManager.PERMISSION_GRANTED) return null
        return runCatching {
            val s = Class.forName("android.os.ServiceManager").getDeclaredMethod("getService", String::class.java).invoke(null, "window") as android.os.IBinder
            val (lee, escribe) = android.os.ParcelFileDescriptor.createPipe()
            android.os.ParcelFileDescriptor.AutoCloseInputStream(lee).use { e -> escribe.use { s.dumpAsync(it.fileDescriptor, arrayOf("windows")) }; e.bufferedReader().readText() }
        }.onFailure { android.util.Log.w("Bisel", "ventanas", it) }.getOrNull()
    }

    /** Con el servicio de la consola no hace falta pasar por los ajustes de Android. */
    fun permitirEncima(): Boolean = Consola.permitirEncima(contexto.packageName) && puedeEncima()

    /** El servicio de las consolas AYN puede dar el permiso de archivos sin salir de Bisel. */
    fun permitirArchivos(): Boolean = Consola.permitir(contexto.packageName, "MANAGE_EXTERNAL_STORAGE") && accesoArchivos()

    fun permitirInstalar(): Boolean = Consola.permitir(contexto.packageName, "REQUEST_INSTALL_PACKAGES") && pm.canRequestPackageInstalls()

    fun dormir() = Consola.dormir()

    fun pedirEncima(): Result<Unit> = runCatching { contexto.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", contexto.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    /** Enseña o quita los datos sobre el juego. */
    fun encima(si: Boolean) { if (si && puedeEncima()) ServicioSuperposicion.empezar(contexto) else ServicioSuperposicion.parar(contexto) }

    /** Una sola imagen con las dos pantallas, una encima de otra, en la carpeta de capturas de Android. */
    fun capturaDoble(): File? {
        val carpeta = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Screenshots").apply { mkdirs() }
        val nombre = "Bisel_" + java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(java.util.Date())
        val partes = Consola.capturar(carpeta, nombre)
        if (partes.size < 2) return partes.firstOrNull()
        val (a, b) = partes.map { android.graphics.BitmapFactory.decodeFile(it.path) ?: return partes.first() }
        val junta = android.graphics.Bitmap.createBitmap(maxOf(a.width, b.width), a.height + b.height, android.graphics.Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(junta).apply {
            drawColor(android.graphics.Color.BLACK)
            drawBitmap(a, (junta.width - a.width) / 2f, 0f, null)
            drawBitmap(b, (junta.width - b.width) / 2f, a.height.toFloat(), null)
        }
        val f = File(carpeta, "$nombre.png")
        f.outputStream().use { junta.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        partes.forEach { it.delete() }
        android.media.MediaScannerConnection.scanFile(contexto, arrayOf(f.path), null, null)
        return f
    }

    val audio: android.media.AudioManager get() = contexto.getSystemService(android.media.AudioManager::class.java)

    /** Volumen de los juegos, en tanto por ciento. */
    var volumen: Int
        get() = audio.let { it.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) * 100 / it.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
        set(v) { audio.let { runCatching { it.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, (v.coerceIn(0, 100) * it.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC) + 50) / 100, 0) } } }

    /** El de la pantalla de abajo en las consolas que lo llevan aparte. No llamar desde el hilo que dibuja. */
    fun volumenDeAbajo(): Int? = Consola.volumenAbajo(contexto, conAuriculares)

    fun ponerVolumenDeAbajo(v: Int) = Consola.ponerVolumenAbajo(contexto, conAuriculares, v)

    private val conAuriculares: Boolean get() = audio.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS).any { it.type in DE_OIR }

    fun informacion(paquete: String): Result<Unit> = runCatching { contexto.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", paquete, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    fun desinstalar(paquete: String): Result<Unit> = runCatching { contexto.startActivity(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", paquete, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    val yo: String get() = contexto.packageName

    fun version(paquete: String): String = runCatching { "Versión " + pm.getPackageInfo(paquete, 0).versionName }.getOrDefault("")

    /** El usuario ha pedido a Android que ahorre batería. */
    fun ahorro(): Boolean = contexto.getSystemService(android.os.PowerManager::class.java).isPowerSaveMode

    fun abrirPrincipal(): Result<Unit> = runCatching { contexto.startActivity(Intent(contexto, PrincipalActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION), en(0)) }

    fun abrirSecundaria(pantalla: Int): Result<Unit> = runCatching {
        contexto.startActivity(
            Intent(contexto, SecundariaActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
            en(pantalla)
        )
    }

    private fun en(pantalla: Int) = ActivityOptions.makeBasic().setLaunchDisplayId(pantalla).toBundle()

    companion object {
        /** Auriculares y altavoces de fuera. */
        private val DE_OIR = setOf(android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES, android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET, android.media.AudioDeviceInfo.TYPE_USB_HEADSET, android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, android.media.AudioDeviceInfo.TYPE_BLE_HEADSET)

        /** Apps de PC y de streaming que van a su propia pestaña. */
        val locales = listOf("com.droiddeck.*", "app.gamenative*", "com.xiaoji.egggame*", "gamehub.lite*", "com.winlator*", "com.micewine*", "com.mobox*")
        val streaming = listOf("com.butterpollo*", "com.limelight*", "com.moonlight*", "com.valvesoftware.*", "com.microsoft.xcloud*", "com.gamepass*", "com.nvidia.geforcenow*")
        val ps5 = listOf("psplay.grill.com", "com.playstation.remoteplay", "com.metallic.chiaki*", "io.github.yazanj082.momiji")
        val paquetesPc = locales + streaming + ps5
    }
}
