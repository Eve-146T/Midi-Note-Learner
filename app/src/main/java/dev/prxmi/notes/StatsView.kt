package dev.prxmi.notes

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import kotlin.math.ceil
import kotlin.math.max

/** Bars: average seconds per note for recent sessions, colored by accuracy. */
class StatsView(ctx: Context) : View(ctx) {
    var sessions: List<Session> = emptyList()
        set(v) { field = v.takeLast(40); invalidate() }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dp = ctx.resources.displayMetrics.density

    override fun onDraw(c: Canvas) {
        if (sessions.isEmpty()) return
        val top = ceil(max(1.0, sessions.maxOf { it.avgMs } / 1000.0)).toFloat()
        val labelW = 40 * dp
        p.color = Color.GRAY
        p.textSize = 14 * dp
        c.drawText("${top.toInt()} s", 0f, 14 * dp, p)
        p.strokeWidth = dp
        c.drawLine(labelW, height - 0.5f * dp, width.toFloat(), height - 0.5f * dp, p)
        val slot = (width - labelW) / 40f
        sessions.forEachIndexed { i, s ->
            p.color = when {
                s.acc >= 90 -> Color.rgb(40, 190, 80)
                s.acc >= 70 -> Color.rgb(250, 190, 0)
                else -> Color.rgb(235, 60, 50)
            }
            val h = height * (s.avgMs / 1000f) / top
            val x = labelW + i * slot
            c.drawRect(x + slot * 0.15f, height - h, x + slot * 0.85f, height.toFloat(), p)
        }
    }
}
