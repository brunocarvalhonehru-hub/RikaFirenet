package fr.perso.rika

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.widget.*
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class SettingsActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
            setBackgroundColor(Color.parseColor("#140f0f"))
        }
        fun label(t: String) = TextView(this).apply { text = t; setTextColor(Color.parseColor("#9aa7b1")); setPadding(0, pad / 2, 0, 0) }
        fun field(hint: String, value: String, type: Int) = EditText(this).apply {
            this.hint = hint; setText(value); inputType = type
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
        }
        root.addView(TextView(this).apply { text = "Réglages"; textSize = 24f; setTextColor(Color.WHITE) })
        root.addView(label("E-mail du compte Rika Firenet"))
        val email = field("e-mail", Store.email(this), InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS or InputType.TYPE_CLASS_TEXT)
        root.addView(email)
        root.addView(label("Mot de passe"))
        val pass = field("mot de passe", Store.password(this), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        root.addView(pass)
        root.addView(label("Numéro du poêle (dans l'adresse rika-firenet.com/web/stove/…)"))
        val stove = field("numéro du poêle", Store.stoveId(this), InputType.TYPE_CLASS_TEXT)
        root.addView(stove)
        val alerts = Switch(this).apply {
            text = "Alertes (panne, allumage, extinction)"; setTextColor(Color.WHITE); isChecked = Store.alerts(this@SettingsActivity)
        }
        root.addView(alerts)
        val status = TextView(this).apply { setTextColor(Color.parseColor("#ffb347")); setPadding(0, pad / 2, 0, pad / 2) }
        root.addView(Button(this).apply {
            text = "Enregistrer et tester"
            setOnClickListener {
                Store.prefs(this@SettingsActivity).edit()
                    .putString("email", email.text.toString().trim())
                    .putString("password", pass.text.toString())
                    .putString("stove", stove.text.toString().trim())
                    .putBoolean("alerts", alerts.isChecked).apply()
                val wm = WorkManager.getInstance(this@SettingsActivity)
                if (alerts.isChecked) wm.enqueueUniquePeriodicWork(
                    "rika-alerts", ExistingPeriodicWorkPolicy.UPDATE,
                    PeriodicWorkRequestBuilder<AlertWorker>(15, TimeUnit.MINUTES).build()
                ) else wm.cancelUniqueWork("rika-alerts")
                status.text = "Test en cours…"
                io.execute {
                    try {
                        RikaApi.login(Store.email(this@SettingsActivity), Store.password(this@SettingsActivity))
                        val s = RikaApi.status(this@SettingsActivity)
                        runOnUiThread { status.text = "OK : poêle trouvé (${s.phase()})."; }
                    } catch (e: Exception) { runOnUiThread { status.text = e.message ?: "Erreur" } }
                }
            }
        })
        root.addView(status)
        root.addView(Button(this).apply { text = "Retour"; setOnClickListener { finish() } })
        setContentView(ScrollView(this).apply { setBackgroundColor(Color.parseColor("#140f0f")); addView(root) })
    }
}
