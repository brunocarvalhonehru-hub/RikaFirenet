package fr.perso.rika

import android.app.Activity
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
        val dp = { x: Int -> Ui.dp(this, x) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(34), dp(16), dp(20))
            setBackgroundColor(Ui.BG)
        }
        root.addView(Ui.text(this, "Réglages", 26f, Ui.TEXT, true).apply { setPadding(0, 0, 0, dp(12)) })

        val card = Ui.card(this)
        card.addView(Ui.text(this, "Compte Rika Firenet", 14f, Ui.MUTED))
        val email = Ui.field(this, "e-mail", Store.email(this), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        val pass = Ui.field(this, "mot de passe", Store.password(this), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        val stove = Ui.field(this, "numéro du poêle", Store.stoveId(this), InputType.TYPE_CLASS_TEXT)
        card.addView(email); card.addView(pass); card.addView(stove)
        card.addView(Ui.text(this, "Le numéro est à la fin de l'adresse rika-firenet.com/web/stove/… une fois connecté sur le site.", 12f, Ui.MUTED))
        root.addView(card)

        val c2 = Ui.card(this)
        val alerts = Switch(this).apply {
            text = "Alertes (panne, allumage, extinction)"; setTextColor(Ui.TEXT); textSize = 15f
            isChecked = Store.alerts(this@SettingsActivity)
        }
        c2.addView(alerts)
        root.addView(c2)

        val status = Ui.text(this, "", 14f, Ui.ACCENT2).apply { setPadding(dp(4), 0, dp(4), dp(10)) }
        root.addView(Ui.pill(this, "Enregistrer et tester", filled = true) {
            Store.prefs(this).edit()
                .putString("email", email.text.toString().trim())
                .putString("password", pass.text.toString())
                .putString("stove", stove.text.toString().trim())
                .putBoolean("alerts", alerts.isChecked).apply()
            val wm = WorkManager.getInstance(this)
            if (alerts.isChecked) wm.enqueueUniquePeriodicWork(
                "rika-alerts", ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<AlertWorker>(15, TimeUnit.MINUTES).build()
            ) else wm.cancelUniqueWork("rika-alerts")
            status.text = "Test en cours…"
            io.execute {
                try {
                    RikaApi.login(Store.email(this), Store.password(this))
                    val s = RikaApi.status(this)
                    runOnUiThread { status.text = "OK : poêle trouvé (${s.phase()})." }
                } catch (e: Exception) { runOnUiThread { status.text = e.message ?: "Erreur" } }
            }
        }.apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) } })
        root.addView(status)
        root.addView(Ui.pill(this, "Retour") { finish() })
        setContentView(ScrollView(this).apply { setBackgroundColor(Ui.BG); addView(root) })
    }
}
