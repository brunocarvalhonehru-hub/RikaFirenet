package fr.perso.rika

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Identifiants Firenet, stockés chiffrés sur le téléphone. */
object Store {
    fun prefs(ctx: Context): SharedPreferences {
        val mk = MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        return EncryptedSharedPreferences.create(
            ctx, "rika", mk,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }
    fun email(c: Context) = prefs(c).getString("email", "") ?: ""
    fun password(c: Context) = prefs(c).getString("password", "") ?: ""
    fun stoveId(c: Context) = prefs(c).getString("stove", "") ?: ""
    fun alerts(c: Context) = prefs(c).getBoolean("alerts", true)
    fun configured(c: Context) = email(c).isNotBlank() && password(c).isNotBlank() && stoveId(c).isNotBlank()
}
