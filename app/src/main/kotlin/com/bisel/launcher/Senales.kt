package com.bisel.launcher

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Lo que se lee en la esquina, junto a la hora. */
data class Senales(
    val hora: String = "", val carga: Int = 100, val enchufada: Boolean = false,
    /** Fuerza de la señal, de 0 a 3. Nulo: la red no llega por wifi. */
    val wifi: Int? = null,
    /** Si hay algo conectado. Nulo: está apagado o no lo tiene. */
    val bluetooth: Boolean? = null
) {
    companion object {
        /** Lo último que se leyó: al cambiar de pantalla la esquina no empieza vacía. */
        @Volatile var ultimas = Senales()
            private set

        private val horas = DateTimeFormatter.ofPattern("H:mm")
        private val deOir = setOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER, AudioDeviceInfo.TYPE_HEARING_AID)
        /** Sonido, audífonos y, con el 4, mandos y teclados: Android tiene ese número pero no le da nombre. */
        private val perfiles = listOf(BluetoothProfile.HEADSET, BluetoothProfile.A2DP, 4, BluetoothProfile.HEARING_AID, BluetoothProfile.LE_AUDIO)

        /** Con los dBm que da Android. Por debajo de -80 la conexión ya se corta. */
        fun nivel(dbm: Int): Int = if (dbm >= -60) 3 else if (dbm >= -70) 2 else if (dbm >= -80) 1 else 0

        fun puedeVerBluetooth(c: Context) = c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

        suspend fun leer(c: Context): Senales = withContext(Dispatchers.IO) {
            val bateria = c.getSystemService(BatteryManager::class.java)
            Senales(LocalTime.now().format(horas), bateria.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY), bateria.isCharging, runCatching { wifi(c) }.getOrNull(), runCatching { bluetooth(c) }.getOrNull()).also { ultimas = it }
        }

        private fun wifi(c: Context): Int? {
            val redes = c.getSystemService(ConnectivityManager::class.java)
            val red = redes.getNetworkCapabilities(redes.activeNetwork)?.takeIf { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) } ?: return null
            // Una VPN no dice con qué fuerza llega la red que lleva debajo.
            return if (red.signalStrength == NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED) 3 else nivel(red.signalStrength)
        }

        @SuppressLint("MissingPermission")
        private fun bluetooth(c: Context): Boolean? {
            val b = c.getSystemService(BluetoothManager::class.java)?.adapter?.takeIf { it.isEnabled } ?: return null
            // Los auriculares y altavoces se notan sin permiso; lo demás, no.
            if (c.getSystemService(AudioManager::class.java).getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in deOir }) return true
            return puedeVerBluetooth(c) && perfiles.any { p -> runCatching { b.getProfileConnectionState(p) == BluetoothProfile.STATE_CONNECTED }.getOrDefault(false) }
        }
    }
}
