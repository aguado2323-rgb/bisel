package com.bisel.launcher

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageInstaller
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.nucleo.Actualizar
import com.bisel.nucleo.Emulador
import com.bisel.nucleo.Origen
import com.bisel.nucleo.Publicacion
import com.bisel.nucleo.Red
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Una app que Bisel puede instalar o poner al día. */
data class Gestionada(
    val paquete: String,
    val nombre: String,
    val origen: Origen,
    val consolas: List<String>,
    val version: String?,
    val instaladaEl: Long = 0,
    val ultima: Publicacion? = null,
    val fallo: String? = null,
    val nueva: Boolean = false
)

/** Busca e instala versiones nuevas de los emuladores desde donde las publica cada proyecto. */
class Actualizador(private val contexto: Context, private val ambito: CoroutineScope) {
    var apps by mutableStateOf<List<Gestionada>>(emptyList())
        private set
    var buscando by mutableStateOf(false)
        private set
    /** Paquete y porcentaje de lo que se está descargando. */
    var progreso by mutableStateOf<Pair<String, Int>?>(null)
        private set
    private var trabajo: Job? = null

    /** Las que esperan a que termine la que se está instalando. */
    var enCola by mutableStateOf<List<Pair<String, () -> Unit>>>(emptyList())
        private set

    val novedades: Int get() = apps.count { it.nueva }

    /** Reconstruye la lista con lo instalado, conservando lo que ya se había averiguado. */
    fun preparar(catalogo: List<Emulador>, otras: Map<String, Origen>, instaladas: List<AppInstalada>, a: Ajustes) {
        val nombres = instaladas.associateBy { it.paquete }
        val origenes = LinkedHashMap<String, Triple<String, Origen, List<String>>>()
        catalogo.forEach { e -> e.origenes.forEach { (p, o) -> origenes[p] = Triple(nombres[p]?.nombre ?: o.nombre ?: nombreDe(e, p), o, e.consolas) } }
        // Las que se pueden instalar desde aquí llevan nombre. Las de AYN solo sirven en sus consolas.
        otras.forEach { (p, o) -> if (p in nombres || p == contexto.packageName || (o.nombre != null && (!o.soloAyn || Consola.disponible))) origenes.putIfAbsent(p, Triple(nombres[p]?.nombre ?: o.nombre ?: "Bisel", o, emptyList())) }
        // De las que ya conoce, la lista cargada cambia de dónde se bajan, no para qué sirven.
        a.importadas.forEach { (p, o) -> if (o.tipo != Origen.Tipo.OBTAINIUM) origenes[p] = origenes[p].let { ya -> Triple(nombres[p]?.nombre ?: o.nombre, o.origen.copy(grupo = ya?.second?.grupo, que = ya?.second?.que), ya?.third ?: emptyList()) } }
        val antes = apps.associateBy { it.paquete }
        apps = origenes.map { (p, d) ->
            val info = runCatching { contexto.packageManager.getPackageInfo(p, 0) }.getOrNull()
            val vieja = antes[p]
            Gestionada(p, d.first, d.second, d.third, info?.versionName ?: info?.let { "?" }, info?.lastUpdateTime ?: 0, vieja?.ultima, vieja?.fallo).marcar(a)
        }.sortedWith(compareBy({ !it.nueva }, { it.version == null }, { it.nombre.lowercase() }))
    }

    private fun nombreDe(e: Emulador, paquete: String) = e.nombre + when { "nightly" in paquete -> " Nightly"; paquete.startsWith("io.github.rfandango") -> " RF"; "edenduo" in paquete -> " Duo"; else -> "" }

    private fun Gestionada.marcar(a: Ajustes) =
        copy(nueva = version != null && ultima != null && paquete !in a.fijadas && Actualizar.hayNueva(version, ultima, a.instaladas[paquete], instaladaEl))

    /** [alTerminar] recibe cuántos proyectos han respondido y a cuántos se ha preguntado. */
    fun buscar(a: Ajustes, solo: String? = null, alTerminar: (Int, Int) -> Unit = { _, _ -> }) {
        if (trabajo?.isActive == true) return
        trabajo = ambito.launch {
            buscando = true
            var respondidas = 0
            var preguntadas = 0
            try {
                val turno = Semaphore(4)
                // GitHub deja 60 consultas por hora sin cuenta: solo se pregunta por lo instalado.
                val hechas = apps.filter { if (solo != null) it.paquete == solo else it.version != null }.map { g ->
                    async(Dispatchers.IO) { turno.withPermit { runCatching { Actualizar.ultima(g.origen, if (g.paquete == contexto.packageName) 0 else a.espera) }.fold({ g.copy(ultima = it, fallo = if (it == null) "No hay ninguna versión para esta consola" else null) }, { g.copy(fallo = it.message ?: "Sin respuesta") }) } }
                }.awaitAll().associateBy { it.paquete }
                preguntadas = hechas.size
                respondidas = hechas.values.count { it.fallo == null }
                apps = apps.map { g -> hechas[g.paquete]?.marcar(a) ?: g }.sortedWith(compareBy({ !it.nueva }, { it.version == null }, { it.nombre.lowercase() }))
            } finally {
                buscando = false
            }
            alTerminar(respondidas, preguntadas)
        }
    }

    /** Está bajando, instalándose o esperando su turno. */
    fun enMarcha(paquete: String): Boolean = progreso?.first == paquete || enCola.any { it.first == paquete }

    fun puedeInstalar(): Boolean = contexto.packageManager.canRequestPackageInstalls()

    fun pedirPermiso() {
        contexto.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", contexto.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Descarga el APK y se lo entrega a Android, que pide confirmación la primera vez. */
    fun instalar(g: Gestionada, espera: Int, avisar: (String) -> Unit, alInstalar: (String, String) -> Unit) {
        if (progreso != null) {
            // De una en una: las demás esperan su turno.
            if (progreso?.first != g.paquete && enCola.none { it.first == g.paquete }) enCola = enCola + (g.paquete to { instalar(g, espera, avisar, alInstalar) })
            return
        }
        fallo(g.paquete, null)
        progreso = g.paquete to 0
        ambito.launch {
            val f = File(contexto.cacheDir, "apk/${g.paquete}.apk")
            try {
                val p = g.ultima ?: withContext(Dispatchers.IO) { Actualizar.ultima(g.origen, espera) } ?: throw java.io.IOException("No hay ninguna versión para esta consola")
                withContext(Dispatchers.IO) {
                    // Siempre entero y desde el principio: lo de una vez anterior no vale.
                    f.delete()
                    Red.descartar(p.paquete.url, f)
                    var antes = -1
                    Red.descargar(p.paquete.url, f) { hecho, total ->
                        val n = if (total > 0) (hecho * 100 / total).toInt() else 0
                        if (n != antes) { antes = n; ambito.launch { if (progreso?.first == g.paquete) progreso = g.paquete to n } }
                    }
                    val info = contexto.packageManager.getPackageArchiveInfo(f.path, 0) ?: throw java.io.IOException("El archivo descargado no es una app")
                    if (info.packageName != g.paquete) throw java.io.IOException("El archivo es de otra app (${info.packageName})")
                }
                // Antes de entregarlo: Android puede contestar al momento.
                val contestado = CompletableDeferred<Unit>()
                ReceptorInstalacion.alTerminar[g.paquete] = { fallo -> contestado.complete(Unit); if (fallo == null) { alInstalar(g.paquete, p.marca); avisar("${g.nombre} instalado") } else { avisar("${g.nombre}: $fallo"); fallo(g.paquete, fallo) } }
                withContext(Dispatchers.IO) { entregar(f, g.paquete) }
                // La siguiente espera a que se conteste a la pregunta de Android: si no, saldría una encima de otra.
                if (enCola.isNotEmpty()) withTimeoutOrNull(ESPERA_RESPUESTA) { contestado.await() }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                val motivo = e.message ?: "no se ha podido descargar"
                avisar("${g.nombre}: $motivo")
                fallo(g.paquete, motivo)
            } finally {
                progreso = null
                f.delete()
                enCola.firstOrNull()?.let { (_, otra) -> enCola = enCola.drop(1); otra() }
            }
        }
    }

    /** Queda escrito en la página de la app: el aviso dura poco. */
    private fun fallo(paquete: String, motivo: String?) { apps = apps.map { if (it.paquete == paquete) it.copy(fallo = motivo) else it } }

    private fun entregar(f: File, paquete: String) {
        val instalador = contexto.packageManager.packageInstaller
        val datos = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(paquete)
            setSize(f.length())
            // Si la app la instaló Bisel, Android puede actualizarla sin preguntar.
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = instalador.createSession(datos)
        instalador.openSession(id).use { s ->
            s.openWrite("base.apk", 0, f.length()).use { salida -> f.inputStream().use { it.copyTo(salida, 256 * 1024) }; s.fsync(salida) }
            s.commit(remitente(id))
        }
    }

    private fun remitente(id: Int): IntentSender = PendingIntent.getBroadcast(
        contexto, id, Intent(contexto, ReceptorInstalacion::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
    ).intentSender

    private companion object {
        /** Si se sale de la pregunta sin contestar, Android no avisa: pasado esto, sigue la cola. */
        const val ESPERA_RESPUESTA = 120_000L
    }
}

class ReceptorInstalacion : BroadcastReceiver() {
    override fun onReceive(contexto: Context, intent: Intent) {
        val paquete = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME) ?: ""
        when (val estado = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val pregunta = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java) ?: return
                runCatching { contexto.startActivity(pregunta.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PackageInstaller.STATUS_SUCCESS -> alTerminar.remove(paquete)?.invoke(null)
            else -> alTerminar.remove(paquete)?.invoke(
                when (estado) {
                    PackageInstaller.STATUS_FAILURE_ABORTED -> "instalación cancelada"
                    PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "no es compatible con esta consola o es más antigua que la instalada"
                    PackageInstaller.STATUS_FAILURE_CONFLICT -> "la versión instalada tiene otra firma. Desinstálala antes (haz copia de tus partidas)"
                    PackageInstaller.STATUS_FAILURE_STORAGE -> "no hay sitio"
                    else -> intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Android no la ha aceptado"
                }
            )
        }
    }

    companion object {
        val alTerminar = HashMap<String, (String?) -> Unit>()
    }
}
