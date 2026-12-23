package fr.perso.rika

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

/** Petit kit de style : fond sombre chaud, cartes arrondies, accent orange. */
object Ui {
    const val BG = 0xFFFFFFFF.toInt()
    const val CARD = 0xFFF4F4F4.toInt()
    const val CARD2 = 0xFFE6E6E6.toInt()
    const val ACCENT = 0xFFC8502B.toInt()
    const val ACCENT2 = 0xFFC8502B.toInt()
    const val TEXT = 0xFF333333.toInt()
    const val MUTED = 0xFF8A8A8A.toInt()
    const val BAD = 0xFFD32F2F.toInt()
    const val OK = 0xFF2E9E5B.toInt()

    fun dp(c: Context, x: Int) = (x * c.resources.displayMetrics.density).toInt()

    fun rounded(c: Context, color: Int, radiusDp: Int, stroke: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(c, radiusDp).toFloat()
            if (stroke != null) setStroke(dp(c, 1), stroke)
        }

    fun ripple(c: Context, v: View) {
        val o = TypedValue()
        if (c.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, o, true)) {
            v.foreground = c.getDrawable(o.resourceId)
        }
    }

    fun text(c: Context, t: String, sp: Float, color: Int = TEXT, bold: Boolean = false): TextView =
        TextView(c).apply {
            text = t; textSize = sp; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    fun card(c: Context): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(c, CARD, 20)
        setPadding(dp(c, 18), dp(c, 16), dp(c, 18), dp(c, 16))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(c, 12) }
    }

    /** Bouton « pilule » : plein (accent) ou discret. */
    fun pill(c: Context, t: String, filled: Boolean = false, color: Int = ACCENT, onClick: () -> Unit): TextView =
        TextView(c).apply {
            text = t; textSize = 16f; gravity = Gravity.CENTER
            setTextColor(if (filled) 0xFFFFFFFF.toInt() else TEXT)
            setTypeface(typeface, Typeface.BOLD)
            background = if (filled) rounded(c, color, 28) else rounded(c, CARD2, 28)
            setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14))
            isClickable = true
            setOnClickListener { onClick() }
            ripple(c, this)
        }

    fun roundBtn(c: Context, t: String, onClick: () -> Unit): TextView =
        TextView(c).apply {
            text = t; textSize = 28f; gravity = Gravity.CENTER; setTextColor(ACCENT2)
            background = rounded(c, CARD2, 40)
            layoutParams = LinearLayout.LayoutParams(dp(c, 60), dp(c, 60))
            isClickable = true
            setOnClickListener { onClick() }
            ripple(c, this)
        }

    fun field(c: Context, hint: String, value: String, type: Int): EditText = EditText(c).apply {
        this.hint = hint; setText(value); inputType = type
        setTextColor(TEXT); setHintTextColor(MUTED)
        background = rounded(c, CARD2, 14)
        setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(c, 6); bottomMargin = dp(c, 6) }
    }

    fun tintSeek(s: SeekBar) {
        s.progressTintList = ColorStateList.valueOf(ACCENT)
        s.thumbTintList = ColorStateList.valueOf(ACCENT2)
        s.progressBackgroundTintList = ColorStateList.valueOf(CARD2)
    }
}

/** Grande jauge : température de la pièce (arc) et repère de la consigne. */
class HeroView(c: Context) : View(c) {
    var room: Double? = null
    var target: Double? = null
    var active = false
    var alert = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(w: Int, h: Int) {
        val width = MeasureSpec.getSize(w)
        setMeasuredDimension(width, (width * 0.82f).toInt())
    }

    private fun f(x: Double?) = if (x == null) "—" else String.format("%.1f", x).replace('.', ',')

    override fun onDraw(cv: Canvas) {
        val cx = width / 2f
        val r = minOf(width, height) * 0.40f
        val cy = height * 0.52f
        val stroke = Ui.dp(context, 16).toFloat()
        val box = RectF(cx - r, cy - r, cx + r, cy + r)
        p.style = Paint.Style.STROKE; p.strokeWidth = stroke; p.strokeCap = Paint.Cap.ROUND
        p.shader = null
        p.color = Ui.CARD2
        cv.drawArc(box, 135f, 270f, false, p)
        val lo = 10.0; val hi = 30.0
        room?.let {
            val frac = ((it - lo) / (hi - lo)).coerceIn(0.0, 1.0).toFloat()
            p.shader = SweepGradient(cx, cy, intArrayOf(0xFFE8895F.toInt(), Ui.ACCENT, 0xFFA83A1B.toInt(), 0xFFE8895F.toInt()),
                floatArrayOf(0f, 0.45f, 0.75f, 1f)).also { sg ->
                val m = Matrix(); m.postRotate(135f, cx, cy); sg.setLocalMatrix(m)
            }
            if (frac > 0.01f) cv.drawArc(box, 135f, 270f * frac, false, p)
            p.shader = null
        }
        target?.let {
            val frac = ((it - lo) / (hi - lo)).coerceIn(0.0, 1.0).toFloat()
            val a = Math.toRadians((135f + 270f * frac).toDouble())
            val tx = cx + (r * Math.cos(a)).toFloat(); val ty = cy + (r * Math.sin(a)).toFloat()
            p.style = Paint.Style.FILL; p.color = Ui.BG; cv.drawCircle(tx, ty, stroke * 0.95f, p)
            p.color = Ui.TEXT; cv.drawCircle(tx, ty, stroke * 0.55f, p)
        }
        p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER
        p.color = if (alert) Ui.BAD else Ui.TEXT
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.textSize = r * 0.62f
        cv.drawText(if (room == null) "—" else String.format("%.1f", room).replace('.', ',') + "°", cx, cy + r * 0.12f, p)
        p.typeface = Typeface.DEFAULT; p.color = Ui.MUTED; p.textSize = r * 0.17f
        cv.drawText("température de la pièce", cx, cy - r * 0.50f, p)
        p.color = Ui.ACCENT2; p.textSize = r * 0.20f
        cv.drawText("consigne " + (target?.toInt()?.toString() ?: "—") + "°", cx, cy + r * 0.45f, p)
    }
}

/** Illustration du foyer : fenêtre sombre, flamme et granulés, avec l'état écrit en haut. */
class StoveView(c: Context) : View(c) {
    var label = ""
    var lit = false
    var level = 0.6f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(w: Int, h: Int) =
        setMeasuredDimension(Ui.dp(context, 150), Ui.dp(context, 190))

    private fun shape(w: Float, h: Float, bb: Float, i: Float, slope: Float): Path = Path().apply {
        moveTo(i, i); lineTo(w - i, i); lineTo(w - i, bb - i * 0.2f)
        lineTo(w * (0.80f - slope) , h - i); lineTo(w * (0.20f + slope), h - i); lineTo(i, bb - i * 0.2f); close()
    }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val bb = h * 0.84f
        val i = Ui.dp(context, 7).toFloat()
        p.style = Paint.Style.FILL; p.shader = null
        p.color = 0xFFB4B4B4.toInt()
        cv.drawPath(shape(w, h, bb, 0f, 0f), p)
        val inner = shape(w, h, bb, i, 0.03f)
        val bot = if (lit) 0xFFFFB347.toInt() else 0xFF4A413D.toInt()
        val mid = if (lit) 0xFFD9694A.toInt() else 0xFF2E2825.toInt()
        p.shader = LinearGradient(0f, 0f, 0f, h,
            intArrayOf(0xFF000000.toInt(), 0xFF000000.toInt(), mid, bot), floatArrayOf(0f, 0.35f, 0.8f, 1f), Shader.TileMode.CLAMP)
        cv.drawPath(inner, p)
        p.shader = null
        val cx = w / 2f
        val base = h - i - Ui.dp(context, 16)
        if (lit) {
            val s = 0.55f + 0.45f * level.coerceIn(0f, 1f)
            val ht = h * 0.30f * s; val wd = w * 0.10f * s
            fun flame(k: Float, col: Int) {
                p.color = col
                val path = Path()
                path.moveTo(cx, base)
                path.cubicTo(cx - wd * 1.3f * k, base, cx - wd * k, base - ht * 0.45f * k, cx, base - ht * k)
                path.cubicTo(cx + wd * k, base - ht * 0.45f * k, cx + wd * 1.3f * k, base, cx, base)
                cv.drawPath(path, p)
            }
            flame(1f, 0xFFFF9A4D.toInt()); flame(0.55f, 0xFFFFE08A.toInt())
        }
        // granulés
        val pw = Ui.dp(context, 22).toFloat(); val ph = Ui.dp(context, 11).toFloat()
        val ys = base + Ui.dp(context, 2)
        listOf(-0.55f to -12f, 0.1f to 8f, 0.65f to -5f).forEachIndexed { k, (dx, rot) ->
            cv.save()
            val px = cx + dx * pw; val py = ys + (if (k == 1) -ph * 0.7f else 0f)
            cv.rotate(rot, px, py)
            p.style = Paint.Style.FILL; p.color = Color.WHITE
            cv.drawRect(px - pw / 2, py - ph / 2, px + pw / 2, py + ph / 2, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = Ui.dp(context, 1.5f.toInt().coerceAtLeast(1)).toFloat(); p.color = Color.BLACK
            cv.drawRect(px - pw / 2, py - ph / 2, px + pw / 2, py + ph / 2, p)
            cv.restore()
        }
        // état
        p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER; p.color = Color.WHITE
        p.typeface = Typeface.DEFAULT; p.textSize = Ui.dp(context, 17).toFloat()
        val words = label.split(" ")
        val lines = if (label.length > 11 && words.size > 1) listOf(words.first(), words.drop(1).joinToString(" ")) else listOf(label)
        lines.forEachIndexed { k, t -> cv.drawText(t, cx, i + Ui.dp(context, 28) + k * Ui.dp(context, 22), p) }
    }
}
