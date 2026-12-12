package dev.prxmi.notes

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import kotlin.math.max
import kotlin.math.min

class StaffView(ctx: Context) : View(ctx) {
    /** slot: horizontal position 0..1 across the note area. */
    data class Item(val note: Note, val color: Int, val slot: Float)

    var items: List<Item> = emptyList()
        set(v) { field = v; invalidate() }
    var wrong: Note? = null
        set(v) { field = v; invalidate() }
    var wrongSlot = 0.5f

    private var treble = true
    private var bass = false
    private var hiStep = 38
    private var loStep = 30

    fun setRange(minMidi: Int, maxMidi: Int) {
        treble = maxMidi >= 60
        bass = minMidi < 60
        hiStep = natural(maxMidi).step + 1
        loStep = natural(minMidi).step - 1
        invalidate()
    }

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT }

    // layout, recomputed on draw
    private var s = 0f
    private var trebleTop = 0f
    private var bassTop = 0f
    private var left = 0f
    private var right = 0f

    private fun onTreble(n: Note) = treble && (!bass || n.midi >= 60)

    private fun yOf(n: Note) =
        if (onTreble(n)) trebleTop + (38 - n.step) * s / 2 else bassTop + (26 - n.step) * s / 2

    private fun layout() {
        val grand = treble && bass
        // units of staff spacing above the top line / below the bottom line
        val above = max(2f, ((hiStep - if (treble) 38 else 26) / 2f) + 1.5f)
        val below = max(2f, ((if (bass) 18 else 30) - loStep) / 2f + 1.5f)
        val staffUnits = if (grand) 4f + 4f + 4f else 4f
        val total = above + staffUnits + below
        val reserve = 56 * resources.displayMetrics.density
        val h = height - reserve
        s = min(h * 0.9f / total, h / 12f)
        val top = reserve + (h - total * s) / 2 + above * s
        trebleTop = top
        bassTop = if (grand) top + 8 * s else top
        left = s * 1.5f
        right = width - 170 * resources.displayMetrics.density
    }

    override fun onDraw(c: Canvas) {
        layout()
        line.strokeWidth = max(2f, s * 0.08f)
        line.color = Color.BLACK
        if (treble) staff(c, trebleTop, true)
        if (bass) staff(c, bassTop, false)
        if (treble && bass) c.drawLine(left, trebleTop, left, bassTop + 4 * s, line)

        val x0 = left + s * 7
        val x1 = right - s * 2
        for (it in items) drawNote(c, it.note, x0 + (x1 - x0) * it.slot, it.color)
        wrong?.let { drawNote(c, it, x0 + (x1 - x0) * wrongSlot + s * 2.2f, Color.rgb(230, 30, 30)) }
    }

    private fun staff(c: Canvas, top: Float, isTreble: Boolean) {
        for (i in 0..4) c.drawLine(left, top + i * s, right, top + i * s, line)
        text.color = Color.BLACK
        text.textAlign = Paint.Align.LEFT
        if (isTreble) {
            text.textSize = s * 4f
            c.drawText("𝄞", left + s * 0.4f, top + 4 * s, text) // 𝄞 on G line
        } else {
            text.textSize = s * 4f
            c.drawText("𝄢", left + s * 0.4f, top + 3.57f * s, text) // 𝄢 on F line
        }
    }

    private fun drawNote(c: Canvas, n: Note, x: Float, color: Int) {
        val y = yOf(n)
        val tr = onTreble(n)
        val topLine = if (tr) 38 else 26
        val botLine = if (tr) 30 else 18
        line.color = color
        // ledger lines
        var st = botLine - 2
        while (st >= n.step) { ledger(c, x, n, st); st -= 2 }
        st = topLine + 2
        while (st <= n.step) { ledger(c, x, n, st); st += 2 }
        // head
        fill.color = color
        c.save()
        c.rotate(-20f, x, y)
        c.drawOval(RectF(x - s * 0.66f, y - s * 0.46f, x + s * 0.66f, y + s * 0.46f), fill)
        c.restore()
        // stem
        line.strokeWidth = max(2f, s * 0.1f)
        val mid = if (tr) 34 else 22
        if (n.step < mid) c.drawLine(x + s * 0.6f, y - s * 0.15f, x + s * 0.6f, y - s * 3.5f, line)
        else c.drawLine(x - s * 0.6f, y + s * 0.15f, x - s * 0.6f, y + s * 3.5f, line)
        line.strokeWidth = max(2f, s * 0.08f)
        // accidental
        if (n.acc != 0) {
            text.color = color
            text.textAlign = Paint.Align.CENTER
            text.textSize = s * if (n.acc > 0) 2.8f else 3.2f
            val ty = y + text.textSize * (if (n.acc > 0) 0.19f else 0.12f)
            c.drawText(if (n.acc > 0) "♯" else "♭", x - s * 1.8f, ty, text)
        }
        line.color = Color.BLACK
    }

    private fun ledger(c: Canvas, x: Float, n: Note, step: Int) {
        val y = yOf(n) + (n.step - step) * s / 2
        c.drawLine(x - s * 1.1f, y, x + s * 1.1f, y, line)
    }
}
