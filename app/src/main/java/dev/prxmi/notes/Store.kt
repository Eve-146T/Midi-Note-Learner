package dev.prxmi.notes

import android.content.Context

data class Session(val time: Long, val notes: Int, val avgMs: Int, val acc: Int)

/** Settings, per-note learning state and session history in SharedPreferences. */
class Store(ctx: Context) {
    private val p = ctx.getSharedPreferences("s", Context.MODE_PRIVATE)

    var min by IntPref("min", 60)
    var max by IntPref("max", 84)
    var sharps by BoolPref("sharps", false)
    var flats by BoolPref("flats", false)
    var showName by BoolPref("name", false)
    var showTime by BoolPref("time", false)
    var preview by BoolPref("preview", true)

    /** Exponential moving average of answer time (ms) for a written note; 0 = never seen. */
    fun noteMs(key: String) = p.getInt("ms$key", 0)
    fun noteErr(key: String) = p.getFloat("err$key", 0f)

    fun recordNote(key: String, ms: Int, wrong: Boolean) {
        val old = noteMs(key)
        val ms2 = if (old == 0) ms else (old * 0.7 + ms * 0.3).toInt()
        val err = noteErr(key) * 0.7f + (if (wrong) 0.3f else 0f)
        p.edit().putInt("ms$key", ms2).putFloat("err$key", err).apply()
    }

    fun sessions(): List<Session> = p.getString("sessions", "")!!
        .split(";").filter { it.isNotBlank() }
        .map { it.split(",").let { f -> Session(f[0].toLong(), f[1].toInt(), f[2].toInt(), f[3].toInt()) } }

    fun addSession(s: Session) {
        val all = (sessions() + s).takeLast(200)
        p.edit().putString("sessions", all.joinToString(";") { "${it.time},${it.notes},${it.avgMs},${it.acc}" }).apply()
    }

    private inner class IntPref(val k: String, val d: Int) {
        operator fun getValue(t: Any, pr: Any) = p.getInt(k, d)
        operator fun setValue(t: Any, pr: Any, v: Int) = p.edit().putInt(k, v).apply()
    }

    private inner class BoolPref(val k: String, val d: Boolean) {
        operator fun getValue(t: Any, pr: Any) = p.getBoolean(k, d)
        operator fun setValue(t: Any, pr: Any, v: Boolean) = p.edit().putBoolean(k, v).apply()
    }
}
