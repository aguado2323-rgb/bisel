package com.bisel.launcher.preferencias

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Claves de las cuentas, cifradas con una llave que no sale del almacén seguro de Android. */
class Secretos(contexto: Context) {
    private val prefs = contexto.getSharedPreferences("secretos", Context.MODE_PRIVATE)

    private fun llave(): SecretKey {
        val almacen = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (almacen.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build()
            )
        }.generateKey()
    }

    /** Para que las pantallas se enteren de que se ha conectado o quitado una cuenta. */
    private var version by mutableIntStateOf(0)
    private val leidas = java.util.concurrent.ConcurrentHashMap<String, String>()

    operator fun get(clave: String): String {
        version
        return leidas.getOrPut(clave) { descifrar(clave) }
    }

    private fun descifrar(clave: String): String = runCatching {
        val (iv, datos) = (prefs.getString(clave, null) ?: return "").split(':').map { Base64.decode(it, Base64.NO_WRAP) }
        String(Cipher.getInstance(MODO).apply { init(Cipher.DECRYPT_MODE, llave(), GCMParameterSpec(128, iv)) }.doFinal(datos))
    }.getOrDefault("")

    operator fun set(clave: String, valor: String) {
        leidas[clave] = valor
        version++
        if (valor.isEmpty()) return prefs.edit().remove(clave).apply()
        val c = Cipher.getInstance(MODO).apply { init(Cipher.ENCRYPT_MODE, llave()) }
        val datos = c.doFinal(valor.toByteArray())
        prefs.edit().putString(clave, Base64.encodeToString(c.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(datos, Base64.NO_WRAP)).apply()
    }

    private companion object {
        const val ALIAS = "bisel"
        const val MODO = "AES/GCM/NoPadding"
    }
}
