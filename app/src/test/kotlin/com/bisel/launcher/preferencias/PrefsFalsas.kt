package com.bisel.launcher.preferencias

import android.content.SharedPreferences
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** Las preferencias de Android sin Android: un disco que puede ir despacio o no tener sitio. Con apply, lo mismo que con commit. */
class PrefsFalsas(vararg inicio: Pair<String, Any>) : SharedPreferences {
    private val datos = ConcurrentHashMap<String, Any>(inicio.toMap())
    private val cuantas = AtomicInteger()
    val escrituras: Int get() = cuantas.get()
    @Volatile var tarda = 0L
    @Volatile var falla = false

    operator fun get(k: String): Any? = datos[k]

    override fun getAll(): MutableMap<String, *> = HashMap(datos)
    override fun getString(k: String, d: String?): String? = datos[k] as String? ?: d
    override fun getStringSet(k: String, d: MutableSet<String>?): MutableSet<String>? = d
    override fun getInt(k: String, d: Int): Int = datos[k] as Int? ?: d
    override fun getLong(k: String, d: Long): Long = datos[k] as Long? ?: d
    override fun getFloat(k: String, d: Float): Float = datos[k] as Float? ?: d
    override fun getBoolean(k: String, d: Boolean): Boolean = datos[k] as Boolean? ?: d
    override fun contains(k: String): Boolean = datos.containsKey(k)
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val cambios = LinkedHashMap<String, Any?>()
        private fun con(k: String, v: Any?) = apply { cambios[k] = v }
        override fun putString(k: String, v: String?) = con(k, v)
        override fun putStringSet(k: String, v: MutableSet<String>?) = con(k, v)
        override fun putInt(k: String, v: Int) = con(k, v)
        override fun putLong(k: String, v: Long) = con(k, v)
        override fun putFloat(k: String, v: Float) = con(k, v)
        override fun putBoolean(k: String, v: Boolean) = con(k, v)
        override fun remove(k: String) = con(k, null)
        override fun clear() = apply { datos.keys.forEach { cambios[it] = null } }
        override fun apply() { commit() }
        override fun commit(): Boolean {
            if (tarda > 0) Thread.sleep(tarda)
            if (falla) return false
            cambios.forEach { (k, v) -> if (v == null) datos.remove(k) else datos[k] = v }
            cuantas.incrementAndGet()
            return true
        }
    }
}
