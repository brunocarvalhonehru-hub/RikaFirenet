package fr.perso.rika

import android.app.Activity
import android.app.TimePickerDialog
import android.os.Bundle
import android.widget.*
import java.util.concurrent.Executors

/** Planning hebdomadaire : 2 plages par jour, au format Firenet « HHMMHHMM » (00000000 = désactivée). */
class PlanningActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()
    private val days = listOf("Lundi" to "Mon", "Mardi" to "Tue", "Mercredi" to "Wed", "Jeudi" to "Thu", "Vendredi" to "Fri", "Samedi" to "Sat", "Dimanche" to "Sun")
    private val slots = linkedMapOf<String, String>()
    private val buttons = mutableMapOf<String, TextView>()
    private lateinit var active: Switch
    private lateinit var msg: TextView

    private fun fmt(v: String): String =
        if (v.length != 8 || v == "00000000") "—" else "${v.substring(0, 2)}:${v.substring(2, 4)} – ${v.substring(4, 6)}:${v.substring(6, 8)}"

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val dp = { x: Int -> Ui.dp(this, x) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(34), dp(16), dp(20))
            setBackgroundColor(Ui.BG)
        }
        root.addView(Ui.text(this, "Planning", 26f, Ui.TEXT, true).apply { setPadding(0, 0, 0, dp(12)) })

        val top = Ui.card(this)
        active = Switch(this).apply { text = "Planning activé"; setTextColor(Ui.TEXT); textSize = 16f }
        top.addView(active)
        top.addView(Ui.text(this, "Touchez une plage pour choisir début et fin. Appui long : la désactiver.", 12f, Ui.MUTED).apply { setPadding(0, dp(6), 0, 0) })
        root.addView(top)

        for ((fr, en) in days) {
            val card = Ui.card(this).apply { (layoutParams as LinearLayout.LayoutParams).bottomMargin = dp(8) }
            card.addView(Ui.text(this, fr, 15f, Ui.ACCENT2, true))
            val row = LinearLayout(this).apply { setPadding(0, dp(8), 0, 0) }
            for (n in 1..2) {
                val key = "heatingTime$en$n"
                slots[key] = "00000000"
                val bt = Ui.pill(this, "—") { pick(key) }.apply {
                    textSize = 15f
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { if (n == 1) rightMargin = dp(6) else leftMargin = dp(6) }
                    setOnLongClickListener { slots[key] = "00000000"; text = "—"; true }
                }
                buttons[key] = bt; row.addView(bt)
            }
            card.addView(row)
            root.addView(card)
        }
        msg = Ui.text(this, "", 14f, Ui.ACCENT2).apply { setPadding(dp(4), dp(4), dp(4), dp(8)) }
        root.addView(msg)
        root.addView(Ui.pill(this, "Enregistrer le planning", filled = true) { save() }
            .apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) } })
        root.addView(Ui.pill(this, "Retour") { finish() })
        setContentView(ScrollView(this).apply { setBackgroundColor(Ui.BG); addView(root) })
        load()
    }

    private fun load() {
        msg.text = "Chargement…"
        io.execute {
            try {
                val s = RikaApi.status(this)
                runOnUiThread {
                    for (k in slots.keys) {
                        val v = s.controls.optString(k, "00000000")
                        slots[k] = v; buttons[k]?.text = fmt(v)
                    }
                    active.isChecked = s.controls.optBoolean("heatingTimesActiveForComfort", false)
                    msg.text = ""
                }
            } catch (e: Exception) { runOnUiThread { msg.text = e.message ?: "Erreur" } }
        }
    }

    private fun pick(key: String) {
        val cur = slots[key] ?: "00000000"
        val sh = cur.substring(0, 2).toIntOrNull() ?: 6; val sm = cur.substring(2, 4).toIntOrNull() ?: 0
        val eh = cur.substring(4, 6).toIntOrNull() ?: 9; val em = cur.substring(6, 8).toIntOrNull() ?: 0
        TimePickerDialog(this, { _, h1, m1 ->
            TimePickerDialog(this, { _, h2, m2 ->
                val v = "%02d%02d%02d%02d".format(h1, m1, h2, m2)
                slots[key] = v; buttons[key]?.text = fmt(v)
            }, if (eh == 0 && em == 0) 9 else eh, em, true).apply { setTitle("Fin") }.show()
        }, if (sh == 0 && sm == 0) 6 else sh, sm, true).apply { setTitle("Début") }.show()
    }

    private fun save() {
        msg.text = "Envoi…"
        val changes = HashMap<String, Any>()
        changes.putAll(slots)
        changes["heatingTimesActiveForComfort"] = active.isChecked
        io.execute {
            try { RikaApi.setControls(this, changes); runOnUiThread { msg.text = "Planning enregistré." } }
            catch (e: Exception) { runOnUiThread { msg.text = e.message ?: "Erreur" } }
        }
    }
}
