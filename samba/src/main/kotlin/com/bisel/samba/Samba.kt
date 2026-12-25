package com.bisel.samba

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
import java.util.EnumSet
import java.util.concurrent.TimeUnit

/** Carpeta compartida de la red (Samba o Windows), solo para leer. */
class Samba(private val servidor: String, private val compartida: String, private val usuario: String, private val clave: String) {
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

    fun listar(ruta: String): List<Entrada> = con { s ->
        s.list(ruta(ruta)).filterNot { it.fileName == "." || it.fileName == ".." || it.fileName.startsWith(".") }
            .map { Entrada(it.fileName, it.fileAttributes and FileAttributes.FILE_ATTRIBUTE_DIRECTORY.value != 0L, it.endOfFile) }
            .sortedWith(compareBy({ !it.carpeta }, { it.nombre.lowercase() }))
    }

    /** Copia un archivo. Si se corta, la próxima vez continúa. */
    fun copiar(ruta: String, destino: File, seguir: () -> Boolean, avance: (Long, Long) -> Unit) = con { s ->
        s.openFile(ruta(ruta), EnumSet.of(AccessMask.GENERIC_READ), null, SMB2ShareAccess.ALL, SMB2CreateDisposition.FILE_OPEN, null).use { f ->
            val total = f.fileInformation.standardInformation.endOfFile
            val parte = File(destino.path + ".parte")
            // Solo se continúa si lo que hay a medias es de este mismo archivo, sin cambios.
            val sello = File(destino.path + ".sello")
            val marca = "samba $servidor/$compartida/$ruta $total ${f.fileInformation.basicInformation.lastWriteTime.toEpochMillis()}"
            destino.parentFile?.mkdirs()
            var suma = if (sello.isFile && sello.readText() == marca) parte.length().takeIf { it in 1..total } ?: 0L else 0L
            sello.writeText(marca)
            java.io.RandomAccessFile(parte, "rw").use { salida ->
                salida.setLength(suma)
                salida.seek(suma)
                val trozo = ByteArray(1024 * 1024)
                while (suma < total) {
                    if (!seguir()) throw IOException("Copia cancelada")
                    val n = f.read(trozo, suma)
                    if (n < 0) throw IOException("La copia se ha cortado")
                    salida.write(trozo, 0, n)
                    suma += n
                    avance(suma, total)
                }
            }
            if (!parte.renameTo(destino)) throw IOException("No se puede guardar ${destino.name}")
            sello.delete()
        }
    }

    companion object {
        /** "//192.168.1.10/juegos/roms" o "\\servidor\juegos" en servidor, carpeta compartida y ruta. */
        fun partes(direccion: String): Triple<String, String, String>? {
            val t = direccion.trim().removePrefix("smb:").replace('\\', '/').trim('/').split('/').filter { it.isNotEmpty() }
            return if (t.size < 2) null else Triple(t[0], t[1], t.drop(2).joinToString("/"))
        }
    }
}
