package fr.perso.rika

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.Worker
import androidx.work.WorkerParameters

/** Vérifie le poêle toutes les ~15 min (minimum d'Android) et notifie les changements importants. */
class AlertWorker(ctx: Context, p: WorkerParameters) : Worker(ctx, p) {
    override fun doWork(): Result {
        val c = applicationContext
        if (!Store.configured(c) || !Store.alerts(c)) return Result.success()
        return try {
            val s = RikaApi.status(c)
            val prefs = Store.prefs(c)
            val lastMain = prefs.getInt("last_main", -99)
            val lastErr = prefs.getInt("last_err", 0)
            if (s.error != 0 && s.error != lastErr) notify(c, 1, "Poêle : erreur n° ${s.error}", "Ouvrez l'appli pour voir l'état du poêle.")
            if (lastMain != -99 && lastMain != s.mainState) {
                when {
                    s.mainState == 4 -> notify(c, 2, "Poêle en fonctionnement", "Il chauffe normalement.")
                    s.mainState == 1 && lastMain != 1 -> notify(c, 3, "Poêle éteint", "Il est maintenant ${s.phase().lowercase()}.")
                }
            }
            prefs.edit().putInt("last_main", s.mainState).putInt("last_err", s.error).apply()
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    private fun notify(c: Context, id: Int, title: String, text: String) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("alerts", "Alertes poêle", NotificationManager.IMPORTANCE_HIGH))
        nm.notify(id, NotificationCompat.Builder(c, "alerts")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title).setContentText(text).setAutoCancel(true).build())
    }
}
