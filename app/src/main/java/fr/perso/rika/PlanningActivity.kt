package fr.perso.rika

import android.app.Activity
import android.app.TimePickerDialog
import android.graphics.Color
import android.os.Bundle
import android.widget.*
import java.util.concurrent.Executors

/** Planning hebdomadaire : 2 plages par jour, au format Firenet « HHMMHHMM » (00000000 = désactivée). */
class PlanningActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()
    private val days = listOf("Lun" to "Mon", "Mar" to "Tue", "Mer" to "Wed", "Jeu" to "Thu", "Ven" to "Fri", "Sam" to "Sat", "Dim" to "Sun")
    private val slots = linkedMapOf<String, String>()   // ex. heatingTimeMon1 -> "06000900"
    private val buttons = mutableMapOf<String, Button>()
    private lateinit var active: Switch
    private lateinit var msg: TextView

    private fun fmt(v: String): String =
        if (v.length != 8 || v == "00000000") "—" else "${v.substring(0, 2)}:${v.substring(2, 4)} – ${v.substring(4, 6)}:${v.substring(6, 8)}"

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
            setBackgroundColor(Color.parseColor("#140f0f"))
        }
        root.addView(TextView(this).apply { text = "Planning"; textSize = 24f; setTextColor(Color.WHITE) })
        active = Switch(this).apply { text = "Planning activé"; setTextColor(Color.WHITE) }
        root.addView(active)
        root.addView(TextView(this).apply {
            text = "Touchez une plage pour choisir début et fin. Appui long : la désactiver."
            setTextColor(Color.parseColor("#9aa7b1")); textSize = 13f; setPadding(0, pad / 2, 0, pad / 2)
        })
        for ((fr, en) in days) {
            val row = LinearLayout(this).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
            row.addView(TextView(this).apply { text = fr; setTextColor(Color.WHITE); layoutParams = LinearLayout.LayoutParams(pad * 3, -2) })
            for (n in 1..2) {
                val key = "heatingTime$en$n"
                slots[key] = "00000000"
                val bt = Button(this).apply {
                    text = "—"; layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    setOnClickListener { pick(key) }
                    setOnLongClickListener { slots[key] = "00000000"; text = "—"; true }
                }
                buttons[key] = bt; row.addView(bt)
            }
            root.addView(row)
        }
        msg = TextView(this).apply { setTextColor(Color.parseColor("#ffb347")); setPadding(0, pad / 2, 0, pad / 2) }
        root.addView(msg)
        root.addView(Button(this).apply { text = "Enregistrer le planning"; setOnClickListener { save() } })
        root.addView(Button(this).apply { text = "Retour"; setOnClickListener { finish() } })
        setContentView(ScrollView(this).apply { setBackgroundColor(Color.parseColor("#140f0f")); addView(root) })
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
