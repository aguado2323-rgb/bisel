package com.bisel.samba

import com.bisel.nucleo.Archivos
import com.bisel.nucleo.Parcial
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.mssmb2.SMBApiException
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.EnumSet
import java.util.concurrent.TimeUnit

/** De dónde se copian archivos por la red. */
interface Compartida {
    /** Distingue este servidor, esta carpeta y esta cuenta de los demás. No dice cuáles son ni lleva la contraseña. */
    val quien: String
    /** Para enseñarlo. */
    val nombre: String
    fun listar(ruta: String): List<Samba.Entrada>
    fun copiar(ruta: String, destino: File, seguir: () -> Boolean, avance: (Long, Long) -> Unit)
    fun aMedias(ruta: String, destino: File): Long
    fun descartar(ruta: String, destino: File)

    /** Con qué nombre se conoce un archivo en toda la aplicación. Las mayúsculas de la ruta cuentan: hay servidores que las distinguen. */
    fun id(ruta: String): String = "red:$quien:" + ruta.split('/', '\\').filter { it.isNotEmpty() }.joinToString("/")
}

/** Carpeta compartida de la red (Samba o Windows), solo para leer. */
class Samba(private val servidor: String, private val compartida: String, private val usuario: String, private val clave: String) : Compartida {
    override val quien: String = Archivos.huella("${servidor.lowercase()}\n${compartida.lowercase()}\n$usuario").take(16)
    override val nombre: String get() = "$servidor/$compartida"

    data class Entrada(val nombre: String, val carpeta: Boolean, val tamano: Long)

    private fun <T> con(f: (DiskShare) -> T): T {
        val ajustes = SmbConfig.builder().withTimeout(20, TimeUnit.SECONDS).withSoTimeout(30, TimeUnit.SECONDS).build()
        try {
            SMBClient(ajustes).use { cliente ->
                cliente.connect(servidor).use { conexion ->
                    val quien = if (usuario.isEmpty()) AuthenticationContext.guest() else AuthenticationContext(usuario, clave.toCharArray(), "")
                    conexion.authenticate(quien).use { sesion ->
                        val s = sesion.connectShare(compartida) as? DiskShare ?: throw IOException("\"$compartida\" no es una carpeta")
                        return s.use(f)
                    }
                }
            }
        } catch (e: SMBApiException) {
            throw IOException(
                when (e.status.name) {
                    "STATUS_LOGON_FAILURE", "STATUS_ACCOUNT_DISABLED" -> "Usuario o contraseña incorrectos"
                    "STATUS_BAD_NETWORK_NAME" -> "No existe la carpeta compartida \"$compartida\""
                    "STATUS_ACCESS_DENIED" -> "Ese usuario no tiene permiso"
                    "STATUS_OBJECT_NAME_NOT_FOUND", "STATUS_OBJECT_PATH_NOT_FOUND" -> "Esa carpeta ya no existe"
                    else -> "El servidor ha respondido ${e.status.name}"
                }, e
            )
        }
    }

    private fun ruta(r: String) = r.replace('/', '\\').trim('\\')

    override fun listar(ruta: String): List<Entrada> = con { s ->
        s.list(ruta(ruta)).filterNot { it.fileName == "." || it.fileName == ".." || it.fileName.startsWith(".") }
            .map { Entrada(it.fileName, it.fileAttributes and FileAttributes.FILE_ATTRIBUTE_DIRECTORY.value != 0L, it.endOfFile) }
            .sortedWith(compareBy({ !it.carpeta }, { it.nombre.lowercase() }))
    }

    private fun origen(ruta: String) = "samba " + id(ruta)

    /** El que usaban las versiones anteriores, que no decía de qué cuenta era. */
    private fun deAntes(ruta: String) = "samba $servidor/$compartida/$ruta"

    /** Copia un archivo. Si se corta, la próxima vez continúa. */
    override fun copiar(ruta: String, destino: File, seguir: () -> Boolean, avance: (Long, Long) -> Unit) = Parcial.conTurno(destino) {
        con { s ->
            s.openFile(ruta(ruta), EnumSet.of(AccessMask.GENERIC_READ), null, SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OPEN, null).use { f ->
                recibir(destino, origen(ruta), deAntes(ruta), f.fileInformation.standardInformation.endOfFile, f.fileInformation.basicInformation.lastWriteTime.toEpochMillis(), seguir, avance) { trozo, desde -> f.read(trozo, desde) }
            }
        }
    }

    /** Lo que ya se tiene de una copia cortada. */
    override fun aMedias(ruta: String, destino: File): Long = Parcial.hecho(destino, origen(ruta)).takeIf { it > 0 } ?: Parcial.hecho(destino, deAntes(ruta))

    /** Olvida lo que hubiera a medias. */
    override fun descartar(ruta: String, destino: File) { Parcial.descartar(destino, origen(ruta)); Parcial.descartar(destino, deAntes(ruta)) }

    companion object {
        internal fun recibir(destino: File, origen: String, deAntes: String?, total: Long, fecha: Long, seguir: () -> Boolean, avance: (Long, Long) -> Unit, leer: (ByteArray, Long) -> Int) {
            destino.absoluteFile.parentFile?.mkdirs()
            val p = Parcial(destino, origen)
            // Solo se continúa si lo que hay a medias es de este mismo archivo, sin cambios.
            val version = "$total $fecha"
            if (deAntes != null) p.heredar(Parcial(destino, deAntes), version)
            if (p.previo?.version != version || p.datos.length() > total) p.empezar(version, total)
            var suma = p.hecho
            RandomAccessFile(p.datos, "rw").use { salida ->
                salida.setLength(suma)
                salida.seek(suma)
                val trozo = ByteArray(1024 * 1024)
                while (suma < total) {
                    if (!seguir()) throw IOException("Copia cancelada")
                    val n = leer(trozo, suma)
                    if (n <= 0) throw IOException("La copia se ha cortado")
                    // Si ha crecido mientras se copiaba, solo se guarda lo que medía al empezar.
                    val vale = minOf(n.toLong(), total - suma).toInt()
                    salida.write(trozo, 0, vale)
                    suma += vale
                    avance(suma, total)
                }
            }
            if (!seguir()) throw IOException("Copia cancelada")
            p.publicar(total)
        }

        /** "//192.168.1.10/juegos/roms" o "\\servidor\juegos" en servidor, carpeta compartida y ruta. */
        fun partes(direccion: String): Triple<String, String, String>? {
            val t = direccion.trim().removePrefix("smb:").replace('\\', '/').trim('/').split('/').filter { it.isNotEmpty() }
            return if (t.size < 2) null else Triple(t[0], t[1], t.drop(2).joinToString("/"))
        }
    }
}
