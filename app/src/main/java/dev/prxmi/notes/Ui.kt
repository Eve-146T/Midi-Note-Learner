package dev.prxmi.notes

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

fun View.buzz(effect: Int = VibrationEffect.EFFECT_CLICK) {
    context.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createPredefined(effect))
}

fun shade(c: Int, f: Float) = Color.rgb(
    (Color.red(c) * f).toInt().coerceIn(0, 255),
    (Color.green(c) * f).toInt().coerceIn(0, 255),
    (Color.blue(c) * f).toInt().coerceIn(0, 255),
)

/** Chunky raised button: colored face on a darker lip that sinks when pressed. */
class RaisedButton(ctx: Context) : View(ctx) {
    var label = ""
    var color = Color.LTGRAY
        set(v) { field = v; invalidate() }
    var textSp = 26f
    var round = false
    /** "play" draws a triangle instead of text. */
    var icon: String? = null

    private val dp = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bounds = Rect()

    init { isClickable = true }

    override fun drawableStateChanged() { super.drawableStateChanged(); invalidate() }

    override fun performClick(): Boolean {
        buzz()
        return super.performClick()
    }

    override fun onDraw(c: Canvas) {
        val lip = 7 * dp
        val sink = if (isPressed) lip * 0.8f else 0f
        var r = RectF(0f, 0f, width.toFloat(), height - lip)
        if (round) {
            val d = min(width.toFloat(), height - lip)
            r = RectF((width - d) / 2, (height - lip - d) / 2, (width + d) / 2, (height - lip + d) / 2)
        }
        val rad = if (round) r.width() / 2 else 18 * dp
        // soft drop shadow
        p.shader = null
        p.color = Color.argb(40, 0, 0, 0)
        c.drawRoundRect(RectF(r.left + 2 * dp, r.top + lip + 3 * dp, r.right - 2 * dp, r.bottom + lip + 3 * dp), rad, rad, p)
        // lip
        p.color = shade(color, 0.72f)
        c.drawRoundRect(RectF(r.left, r.top + lip, r.right, r.bottom + lip), rad, rad, p)
        // face
        r.offset(0f, sink)
        p.shader = LinearGradient(0f, r.top, 0f, r.bottom, shade(color, 1.12f), color, Shader.TileMode.CLAMP)
        c.drawRoundRect(r, rad, rad, p)
        p.shader = null
        // content
        val cx = r.centerX(); val cy = r.centerY()
        p.color = Color.argb(225, 0, 0, 0)
        if (icon == "play") {
            // equilateral-ish, rounded corners, shifted right to look centered
            val s = min(r.width(), r.height()) * 0.17f
            val ox = cx + s * 0.18f
            val path = Path().apply {
                moveTo(ox - s * 0.8f, cy - s); lineTo(ox + s * 0.95f, cy); lineTo(ox - s * 0.8f, cy + s); close()
            }
            p.pathEffect = android.graphics.CornerPathEffect(s * 0.22f)
            p.color = shade(color, 0.72f)
            c.save(); c.translate(0f, 3 * dp); c.drawPath(path, p); c.restore()
            p.color = Color.WHITE
            c.drawPath(path, p)
            p.pathEffect = null
            return
        }
        val symbol = label.length == 1
        p.typeface = if (symbol) Typeface.DEFAULT else Typeface.DEFAULT_BOLD
        p.textSize = textSp * resources.displayMetrics.scaledDensity * (if (symbol) 1.7f else 1f)
        p.textAlign = Paint.Align.CENTER
        p.getTextBounds(label, 0, label.length, bounds)
        c.drawText(label, cx, cy - bounds.exactCenterY(), p)
    }
}

/** One slider with two thumbs over the white keys; note labels ride above the thumbs. */
class RangeSlider(ctx: Context) : View(ctx) {
    var lo = 0; var hi = 0
    var onChange: (Int, Int) -> Unit = { _, _ -> }

    private val n = WHITE_KEYS.size
    private val dp = ctx.resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var drag = -1 // 0 lo, 1 hi
    private val pad get() = 30 * dp
    private val trackY get() = height * 0.68f

    private fun xOf(i: Int) = pad + (width - 2 * pad) * i / (n - 1f)
    private fun idxOf(x: Float) = ((x - pad) / (width - 2 * pad) * (n - 1)).roundToInt().coerceIn(0, n - 1)

    override fun onDraw(c: Canvas) {
        val ty = trackY
        val th = 14 * dp
        // track
        p.color = Color.rgb(222, 222, 222)
        c.drawRoundRect(pad, ty - th / 2, width - pad, ty + th / 2, th / 2, th / 2, p)
        // C ticks, middle C longer
        WHITE_KEYS.forEachIndexed { i, m ->
            if (m % 12 == 0) {
                p.color = if (m == 60) Color.rgb(120, 120, 120) else Color.rgb(185, 185, 185)
                p.strokeWidth = 2 * dp
                val l = if (m == 60) 16 * dp else 9 * dp
                c.drawLine(xOf(i), ty + th / 2 + 4 * dp, xOf(i), ty + th / 2 + 4 * dp + l, p)
            }
        }
        // active range
        p.shader = LinearGradient(0f, ty - th / 2, 0f, ty + th / 2, Color.rgb(80, 170, 255), Color.rgb(20, 120, 235), Shader.TileMode.CLAMP)
        c.drawRoundRect(xOf(lo), ty - th / 2, xOf(hi), ty + th / 2, th / 2, th / 2, p)
        p.shader = null
        // thumbs
        val tr = 24 * dp
        for (i in listOf(lo, hi)) {
            val x = xOf(i)
            p.setShadowLayer(5 * dp, 0f, 3 * dp, Color.argb(80, 0, 0, 0))
            p.color = Color.WHITE
            c.drawCircle(x, ty, tr, p)
            p.clearShadowLayer()
            p.color = Color.rgb(30, 140, 255)
            c.drawCircle(x, ty, tr * 0.55f, p)
        }
        // labels, pushed apart when close
        p.textSize = 30 * resources.displayMetrics.scaledDensity
        p.typeface = Typeface.DEFAULT_BOLD
        p.color = Color.BLACK
        p.textAlign = Paint.Align.CENTER
        val a = label(WHITE_KEYS[lo]); val b = label(WHITE_KEYS[hi])
        var xa = xOf(lo); var xb = xOf(hi)
        val need = (p.measureText(a) + p.measureText(b)) / 2 + 16 * dp
        if (xb - xa < need) { val m = (xa + xb) / 2; xa = m - need / 2; xb = m + need / 2 }
        val half = p.measureText("C8") / 2
        xa = xa.coerceIn(half, width - half - need); xb = xb.coerceIn(half + need, width - half)
        val ly = ty - tr - 14 * dp
        if (lo == hi) { c.drawText(a, xOf(lo).coerceIn(half, width - half), ly, p); return }
        c.drawText(a, xa, ly, p)
        c.drawText(b, xb, ly, p)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = idxOf(e.x)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent.requestDisallowInterceptTouchEvent(true)
                drag = when {
                    lo == hi -> -2 // decide by direction
                    abs(xOf(lo) - e.x) <= abs(xOf(hi) - e.x) -> 0
                    else -> 1
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (drag == -2 && i != lo) drag = if (i < lo) 0 else 1
                var nlo = lo; var nhi = hi
                if (drag == 0) { nlo = i; nhi = maxOf(hi, i) }
                if (drag == 1) { nhi = i; nlo = min(lo, i) }
                if (nlo != lo || nhi != hi) {
                    lo = nlo; hi = nhi
                    buzz(VibrationEffect.EFFECT_TICK)
                    onChange(lo, hi)
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> drag = -1
        }
        return true
    }
}
