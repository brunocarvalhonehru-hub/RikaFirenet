package fr.perso.rika

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.*
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()
    private val h = Handler(Looper.getMainLooper())
    private var st: StoveState? = null
    private lateinit var phase: TextView
    private lateinit var temps: TextView
    private lateinit var msg: TextView
    private lateinit var target: TextView
    private lateinit var powerTxt: TextView
    private lateinit var power: SeekBar
    private lateinit var onOff: Button
    private val modeBtns = mutableListOf<Button>()
    private val tick = object : Runnable { override fun run() { refresh(); h.postDelayed(this, 30_000) } }

    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(36), dp(16), dp(16))
            setBackgroundColor(Color.parseColor("#140f0f"))
        }
        fun tv(sz: Float, col: String, bold: Boolean = false) = TextView(this).apply {
            textSize = sz; setTextColor(Color.parseColor(col)); setPadding(0, dp(6), 0, dp(6))
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        root.addView(tv(24f, "#ffffff", true).apply { text = "Poêle Rika" })
        phase = tv(34f, "#ffb347", true); root.addView(phase)
        temps = tv(18f, "#e6edf3"); root.addView(temps)
        msg = tv(14f, "#ff8a80"); root.addView(msg)

        onOff = Button(this).apply { textSize = 18f; setOnClickListener { toggle() } }
        root.addView(onOff)

        // consigne
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        row.addView(Button(this).apply { text = "−"; setOnClickListener { changeTarget(-1.0) } })
        target = tv(20f, "#ffffff").apply { gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        row.addView(target)
        row.addView(Button(this).apply { text = "+"; setOnClickListener { changeTarget(1.0) } })
        root.addView(tv(14f, "#9aa7b1").apply { text = "Température de consigne" })
        root.addView(row)

        // puissance
        powerTxt = tv(14f, "#9aa7b1"); root.addView(powerTxt)
        power = SeekBar(this).apply {
            max = 70 // 30..100 %
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, u: Boolean) { powerTxt.text = "Puissance de chauffe : ${30 + p} %" }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) { send(mapOf("heatingPower" to 30 + s.progress)) }
            })
        }
        root.addView(power)

        // mode
        root.addView(tv(14f, "#9aa7b1").apply { text = "Mode" })
        val modes = LinearLayout(this)
        listOf("Manuel" to 0, "Auto" to 1, "Confort" to 2).forEach { (name, v) ->
            val bt = Button(this).apply {
                text = name; layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                setOnClickListener { send(mapOf("operatingMode" to v)) }
            }
            modeBtns.add(bt); modes.addView(bt)
        }
        root.addView(modes)

        val nav = LinearLayout(this)
        fun nb(t: String, f: () -> Unit) = Button(this).apply {
            text = t; layoutParams = LinearLayout.LayoutParams(0, -2, 1f); setOnClickListener { f() }
        }
        nav.addView(nb("Planning") { startActivity(Intent(this, PlanningActivity::class.java)) })
        nav.addView(nb("Réglages") { startActivity(Intent(this, SettingsActivity::class.java)) })
        nav.addView(nb("Actualiser") { refresh() })
        root.addView(nav)

        root.addView(tv(12f, "#9aa7b1").apply {
            text = "Application personnelle, non officielle : elle utilise le même service Rika Firenet que l'appli du fabricant."
        })
        setContentView(ScrollView(this).apply { setBackgroundColor(Color.parseColor("#140f0f")); addView(root) })
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onResume() {
        super.onResume()
        if (!Store.configured(this)) { startActivity(Intent(this, SettingsActivity::class.java)); return }
        h.post(tick)
    }
    override fun onPause() { h.removeCallbacks(tick); super.onPause() }

    private fun refresh() {
        io.execute {
            try { val s = RikaApi.status(this); runOnUiThread { st = s; msg.text = ""; draw(s) } }
            catch (e: Exception) { runOnUiThread { msg.text = e.message ?: "Erreur" } }
        }
    }

    private fun send(changes: Map<String, Any>) {
        msg.text = "Envoi…"
        io.execute {
            try {
                RikaApi.setControls(this, changes)
                Thread.sleep(1500)
                val s = RikaApi.status(this)
                runOnUiThread { st = s; msg.text = ""; draw(s) }
            } catch (e: Exception) { runOnUiThread { msg.text = e.message ?: "Erreur" } }
        }
    }

    private fun toggle() {
        val s = st ?: return
        if (s.on) { send(mapOf("onOff" to false)); return }
        AlertDialog.Builder(this)
            .setTitle("Allumer le poêle à distance ?")
            .setMessage("Vérifiez que la pièce est dégagée et que le poêle est prêt (porte fermée, bac à granulés rempli).")
            .setPositiveButton("Allumer") { _, _ -> send(mapOf("onOff" to true)) }
            .setNegativeButton("Annuler", null).show()
    }

    private fun changeTarget(d: Double) {
        val t = st?.targetTemp ?: return
        send(mapOf("targetTemperature" to (t + d).coerceIn(14.0, 28.0).toInt()))
    }

    private fun f1(x: Double?) = if (x == null) "—" else String.format("%.1f", x).replace('.', ',')

    private fun draw(s: StoveState) {
        phase.text = s.phase()
        phase.setTextColor(Color.parseColor(if (s.error != 0) "#ff5252" else if (s.on) "#ffb347" else "#9aa7b1"))
        temps.text = "Pièce : ${f1(s.roomTemp)} °C   ·   Flamme : ${f1(s.flameTemp)} °C"
        if (s.error != 0) msg.text = "Erreur poêle n° ${s.error}"
        onOff.text = if (s.on) "Éteindre" else "Allumer"
        target.text = "${s.targetTemp?.toInt() ?: "—"} °C"
        s.power?.let { power.progress = (it - 30).coerceIn(0, 70) }
        powerTxt.text = "Puissance de chauffe : ${s.power ?: "—"} %"
        modeBtns.forEachIndexed { i, b -> b.alpha = if (i == s.mode) 1f else 0.45f }
    }
}
