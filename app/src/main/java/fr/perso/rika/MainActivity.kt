package fr.perso.rika

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.drawable.AnimationDrawable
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
    private lateinit var hero: HeroView
    private lateinit var phase: TextView
    private lateinit var stove: ImageView
    private lateinit var flame: TextView
    private lateinit var msg: TextView
    private lateinit var target: TextView
    private lateinit var powerTxt: TextView
    private lateinit var power: SeekBar
    private lateinit var onOff: TextView
    private lateinit var codes: TextView
    private val modeBtns = mutableListOf<TextView>()
    private val tick = object : Runnable { override fun run() { refresh(); h.postDelayed(this, 30_000) } }

    private var stoveKey = ""
    private val frames = mapOf("allumage" to 24, "controle" to 24, "nettoyage" to 24, "fin" to 30)

    private fun showStove(key: String) {
        if (key == stoveKey) return
        stoveKey = key
        val n = frames[key]
        if (n == null) {
            stove.setImageResource(resources.getIdentifier("ill_$key", "drawable", packageName))
            return
        }
        val ad = AnimationDrawable()
        for (i in 0 until n) {
            val id = resources.getIdentifier("anim_${key}_%02d".format(i), "drawable", packageName)
            ad.addFrame(resources.getDrawable(id, theme), 55)
        }
        ad.isOneShot = false
        stove.setImageDrawable(ad)
        ad.start()
    }

    private fun dp(x: Int) = Ui.dp(this, x)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(26), dp(14), dp(16))
            setBackgroundColor(Ui.BG)
        }

        // en-tête
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(Ui.text(this, "Poêle Rika", 26f, Ui.TEXT, true).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        top.addView(Ui.pill(this, "↻") { refresh() }.apply { textSize = 18f; setPadding(dp(16), dp(8), dp(16), dp(8)) })
        root.addView(top)

        // carte principale : jauge + illustration
        val hc = Ui.card(this)
        val hrow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        left.addView(Ui.text(this, "Température de la pièce", 13f, Ui.MUTED).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(dp(200), -2))
        hero = HeroView(this); left.addView(hero)
        hrow.addView(left)
        val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        stove = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setImageResource(R.drawable.ill_eteint) }
        right.addView(stove, LinearLayout.LayoutParams(dp(100), dp(149)))
        flame = Ui.text(this, "", 13f, Ui.MUTED).apply { gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0) }
        right.addView(flame)
        hrow.addView(right, LinearLayout.LayoutParams(0, -2, 1f))
        hc.addView(hrow)
        phase = Ui.text(this, "—", 16f, Ui.ACCENT2, true)
        root.addView(hc)

        msg = Ui.text(this, "", 13f, Ui.BAD).apply { setPadding(dp(4), 0, dp(4), dp(2)) }
        root.addView(msg)

        // marche / arrêt
        onOff = Ui.pill(this, "Allumer", filled = true) { toggle() }.apply { textSize = 18f; setPadding(dp(16), dp(12), dp(16), dp(12)) }
        root.addView(onOff, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        // consigne
        val c1 = Ui.card(this)
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        row.addView(Ui.roundBtn(this, "−") { changeTarget(-1.0) })
        val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        mid.addView(Ui.text(this, "Consigne", 13f, Ui.MUTED).apply { gravity = Gravity.CENTER })
        target = Ui.text(this, "—", 30f, Ui.TEXT, true).apply { gravity = Gravity.CENTER }
        mid.addView(target)
        row.addView(mid, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(Ui.roundBtn(this, "+") { changeTarget(1.0) })
        c1.addView(row)
        root.addView(c1)

        // puissance
        val c2 = Ui.card(this)
        powerTxt = Ui.text(this, "Puissance de chauffe", 14f, Ui.MUTED)
        c2.addView(powerTxt)
        power = SeekBar(this).apply {
            max = 70
            Ui.tintSeek(this)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, u: Boolean) { powerTxt.text = "Puissance de chauffe : ${30 + p} %" }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) { send(mapOf("heatingPower" to 30 + s.progress)) }
            })
        }
        c2.addView(power, LinearLayout.LayoutParams(-1, dp(44)).apply { topMargin = dp(6) })
        root.addView(c2)

        // mode
        val c3 = Ui.card(this)
        c3.addView(Ui.text(this, "Mode", 13f, Ui.MUTED))
        val seg = LinearLayout(this).apply { background = Ui.rounded(this@MainActivity, Ui.CARD2, 24); setPadding(dp(4), dp(4), dp(4), dp(4)) }
        listOf("Manuel" to 0, "Auto" to 1, "Confort" to 2).forEach { (name, v) ->
            val bt = Ui.pill(this, name) { send(mapOf("operatingMode" to v)) }.apply {
                textSize = 15f; background = null
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            modeBtns.add(bt); seg.addView(bt)
        }
        c3.addView(seg, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        root.addView(c3)

        // navigation
        val nav = LinearLayout(this)
        nav.addView(Ui.pill(this, "Planning") { startActivity(Intent(this, PlanningActivity::class.java)) }
            .apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) } })
        nav.addView(Ui.pill(this, "Réglages") { startActivity(Intent(this, SettingsActivity::class.java)) }
            .apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(6) } })
        root.addView(nav)

        codes = Ui.text(this, "", 12f, Ui.MUTED).apply { gravity = Gravity.CENTER; setPadding(0, dp(14), 0, 0) }
        root.addView(codes)
        root.addView(Ui.text(this, "Application personnelle, non officielle : elle utilise le service Rika Firenet.", 11f, Ui.MUTED)
            .apply { gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0) })

        setContentView(ScrollView(this).apply { setBackgroundColor(Ui.BG); addView(root) })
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

    private fun draw(s: StoveState) {
        hero.room = s.roomTemp; hero.target = s.targetTemp; hero.alert = s.error != 0; hero.invalidate()
        phase.text = s.phase()
        showStove(when {
            s.error != 0 -> "erreur"
            s.mainState == 1 && s.subState == 1 -> "veille"
            s.mainState == 1 -> "eteint"
            s.mainState == 2 || s.mainState == 3 -> "allumage"
            s.mainState == 4 -> "controle"
            s.mainState == 5 -> "nettoyage"
            s.mainState == 6 -> "fin"
            else -> "eteint"
        })
        phase.setTextColor(if (s.error != 0) Ui.BAD else if (s.on) Ui.ACCENT2 else Ui.MUTED)
        flame.text = if (s.flameTemp != null) "Flamme : ${String.format("%.0f", s.flameTemp)} °C" else ""
        if (s.error != 0) msg.text = "Erreur poêle n° ${s.error}"
        if (s.on) {
            onOff.text = "Éteindre"
            onOff.setTextColor(Ui.TEXT)
            onOff.background = Ui.rounded(this, Ui.CARD2, 28, Ui.BAD)
        } else {
            onOff.text = "Allumer"
            onOff.setTextColor(0xFFFFFFFF.toInt())
            onOff.background = Ui.rounded(this, Ui.ACCENT, 28)
        }
        target.text = "${s.targetTemp?.toInt() ?: "—"} °C"
        s.power?.let { power.progress = (it - 30).coerceIn(0, 70) }
        powerTxt.text = "Puissance de chauffe : ${s.power ?: "—"} %"
        modeBtns.forEachIndexed { i, b ->
            val on = i == s.mode
            b.background = if (on) Ui.rounded(this, Ui.ACCENT, 20) else null
            b.setTextColor(if (on) 0xFFFFFFFF.toInt() else Ui.MUTED)
        }
        codes.text = "codes d'état : ${s.mainState} / ${s.subState}"
    }
}
