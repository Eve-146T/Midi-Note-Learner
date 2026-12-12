package dev.prxmi.notes

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.random.Random

private val GREEN = Color.rgb(40, 190, 80)
private val YELLOW = Color.rgb(255, 200, 0)
private val BLUE = Color.rgb(30, 140, 255)
private val OFF = Color.rgb(215, 215, 215)
private val GRAY_NOTE = Color.rgb(175, 175, 175)

class MainActivity : Activity() {
    private lateinit var store: Store
    private lateinit var midi: Midi
    private var midiName: String? = null
    private var midiLabel: TextView? = null
    private var practice: Practice? = null

    private val dp get() = resources.displayMetrics.density

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        store = Store(this)
        midi = Midi(this) { name -> midiName = name; updateMidiLabel() }
        midi.onNote = { practice?.onNote(it) }
        val perms = if (android.os.Build.VERSION.SDK_INT >= 31)
            arrayOf(android.Manifest.permission.BLUETOOTH_SCAN, android.Manifest.permission.BLUETOOTH_CONNECT)
        else arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)
        if (perms.any { checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED })
            requestPermissions(perms, 1)
        showMenu()
    }

    override fun onRequestPermissionsResult(code: Int, p: Array<out String>, r: IntArray) = midi.updateScan()

    override fun onPause() {
        midi.setActive(false)
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        midi.setActive(true)
        window.insetsController?.apply {
            hide(WindowInsets.Type.systemBars())
            systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onDestroy() {
        midi.close()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val p = practice
        if (p != null) p.finish() else super.onBackPressed()
    }

    // ---------- helpers ----------

    private fun bigButton(label: String, color: Int, sp: Float = 30f, onClick: (RaisedButton) -> Unit) =
        RaisedButton(this).apply {
            this.label = label
            this.color = color
            textSp = sp
            setOnClickListener { onClick(this) }
        }

    private fun toggle(label: String, color: Int, get: () -> Boolean, set: (Boolean) -> Unit) =
        bigButton(label, if (get()) color else OFF, 26f) {
            set(!get())
            it.color = if (get()) color else OFF
        }

    private fun lp(w: Int, h: Int, weight: Float = 0f, m: Int = 6) =
        LinearLayout.LayoutParams(w, h, weight).apply { val px = (m * dp).toInt(); setMargins(px, px, px, px) }

    private fun updateMidiLabel() {
        midiLabel?.apply {
            text = midiName ?: "no MIDI"
            setTextColor(if (midiName != null) GREEN else Color.rgb(235, 60, 50))
        }
    }

    // ---------- menu ----------

    private fun showMenu() {
        practice = null
        val frame = FrameLayout(this).apply { setBackgroundColor(Color.WHITE) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val pad = (16 * dp).toInt(); setPadding(pad, pad, pad, (40 * dp).toInt())
        }
        frame.addView(root, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        val leftCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(leftCol, lp(0, MATCH_PARENT, 3f))

        // range
        leftCol.addView(RangeSlider(this).apply {
            lo = WHITE_KEYS.indexOf(store.min).coerceAtLeast(0)
            hi = WHITE_KEYS.indexOf(store.max).coerceAtLeast(lo)
            onChange = { l, h -> store.min = WHITE_KEYS[l]; store.max = WHITE_KEYS[h] }
        }, lp(MATCH_PARENT, (120 * dp).toInt()))

        // toggles
        val toggles = LinearLayout(this).apply { isBaselineAligned = false }
        val h = (84 * dp).toInt()
        toggles.addView(toggle("♯", BLUE, { store.sharps }, { store.sharps = it }), lp(0, h, 1f))
        toggles.addView(toggle("♭", BLUE, { store.flats }, { store.flats = it }), lp(0, h, 1f))
        toggles.addView(toggle("Note Name", YELLOW, { store.showName }, { store.showName = it }), lp(0, h, 1.9f))
        toggles.addView(toggle("Time", YELLOW, { store.showTime }, { store.showTime = it }), lp(0, h, 1.3f))
        toggles.addView(toggle("◦●◦", YELLOW, { store.preview }, { store.preview = it }), lp(0, h, 1.3f))
        leftCol.addView(toggles, lp(MATCH_PARENT, WRAP_CONTENT))

        // progress
        val sessions = store.sessions()
        leftCol.addView(StatsView(this).apply { this.sessions = sessions }, lp(MATCH_PARENT, 0, 1f, 10))
        leftCol.addView(TextView(this).apply {
            textSize = 18f
            setTextColor(Color.DKGRAY)
            text = summary(sessions)
        }, lp(MATCH_PARENT, WRAP_CONTENT))

        // start
        root.addView(RaisedButton(this).apply {
            color = GREEN; icon = "play"
            setOnClickListener { startPractice() }
        }, lp(0, MATCH_PARENT, 1.1f, 10))

        // midi status, bottom center
        midiLabel = TextView(this).apply { textSize = 18f; gravity = Gravity.CENTER }
        updateMidiLabel()
        frame.addView(midiLabel, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            .apply { bottomMargin = (10 * dp).toInt() })

        setContentView(frame)
    }

    private fun summary(sessions: List<Session>): String {
        if (sessions.isEmpty()) return ""
        val last = sessions.last()
        val total = sessions.sumOf { it.notes }
        val slow = pool().sortedByDescending { store.noteMs(key(it)) }
            .filter { store.noteMs(key(it)) > 0 }.take(4)
            .joinToString("  ") { it.name + it.octave }
        return "last: ${last.notes} · %.1f s · ${last.acc}%%    total: $total".format(last.avgMs / 1000f) +
            if (slow.isNotEmpty()) "    slowest: $slow" else ""
    }

    // ---------- practice ----------

    private fun key(n: Note) = n.name + n.octave

    private fun pool(): List<Note> = (store.min..store.max).flatMap { m ->
        when {
            isWhite(m) -> listOf(natural(m))
            else -> listOfNotNull(if (store.sharps) sharp(m) else null, if (store.flats) flat(m) else null)
        }
    }

    private fun startPractice() {
        val p = pool()
        if (p.isEmpty()) return
        practice = Practice(p)
    }

    inner class Practice(private val pool: List<Note>) {
        private val root = FrameLayout(this@MainActivity).apply { setBackgroundColor(Color.WHITE) }
        private val staff = StaffView(this@MainActivity).apply { setRange(store.min, store.max) }
        private val counter = TextView(this@MainActivity).apply {
            textSize = 30f; setTextColor(Color.GRAY); typeface = Typeface.MONOSPACE
        }
        private val name = TextView(this@MainActivity).apply {
            textSize = 64f; setTextColor(BLUE); typeface = Typeface.DEFAULT_BOLD
        }
        private val time = TextView(this@MainActivity).apply { textSize = 34f; setTextColor(Color.DKGRAY) }

        private val prev = ArrayDeque<Note>()
        private var cur: Note
        private val next = ArrayDeque<Note>()
        private var shownAt = 0L
        private var wrongHere = false
        private var done = 0
        private var firstTry = 0
        private var totalMs = 0L
        private val showPreview = store.preview
        private val clearWrong = Runnable { staff.wrong = null }
        private val clearFlash = Runnable { flashGreen = false; root.setBackgroundColor(Color.WHITE); render() }
        private var flashGreen = false

        init {
            val m = (12 * dp).toInt()
            root.addView(staff, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            root.addView(counter, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP or Gravity.START)
                .apply { setMargins(m * 2, m, m, m) })
            root.addView(bigButton("Done", YELLOW, 26f) { finish() },
                FrameLayout.LayoutParams((150 * dp).toInt(), (80 * dp).toInt(), Gravity.TOP or Gravity.END)
                    .apply { setMargins(m, m, m, m) })
            root.addView(name, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.END)
                .apply { setMargins(m, m, m * 3, m) })
            root.addView(time, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.START)
                .apply { setMargins(m * 2, m, m, m * 2) })
            name.visibility = if (store.showName) View.VISIBLE else View.GONE
            time.visibility = if (store.showTime) View.VISIBLE else View.GONE
            cur = pick(null)
            next.add(pick(cur))
            setContentView(root)
            render()
            shownAt = SystemClock.uptimeMillis()
        }

        private fun pick(avoid: Note?): Note {
            val cands = if (pool.size > 1) pool.filter { it.midi != avoid?.midi } else pool
            val w = cands.map { n ->
                val ms = store.noteMs(key(n))
                (if (ms == 0) 4000 else ms) / 1000.0 + 4 * store.noteErr(key(n))
            }
            var r = Random.nextDouble() * w.sum()
            for (i in cands.indices) { r -= w[i]; if (r <= 0) return cands[i] }
            return cands.last()
        }

        private fun render() {
            counter.text = "%04d".format(done)
            name.text = cur.name
            staff.items = if (showPreview) buildList {
                prev.forEachIndexed { i, n ->
                    val c = if (flashGreen && i == prev.size - 1) GREEN else GRAY_NOTE
                    add(StaffView.Item(n, c, (2 - prev.size + i) * 0.26f))
                }
                add(StaffView.Item(cur, Color.BLACK, 0.52f))
                next.forEach { add(StaffView.Item(it, GRAY_NOTE, 0.84f)) }
            } else listOf(StaffView.Item(cur, Color.BLACK, 0.4f))
            staff.wrongSlot = if (showPreview) 0.52f else 0.4f
        }

        fun onNote(m: Int) {
            val now = SystemClock.uptimeMillis()
            if (m != cur.midi) {
                wrongHere = true
                staff.wrong = spell(m, cur.acc < 0)
                root.setBackgroundColor(Color.rgb(255, 225, 225))
                root.removeCallbacks(clearWrong); root.removeCallbacks(clearFlash)
                root.postDelayed(clearWrong, 900)
                root.postDelayed(clearFlash, 250)
                return
            }
            val ms = (now - shownAt).toInt()
            store.recordNote(key(cur), ms, wrongHere)
            done++; totalMs += ms
            if (!wrongHere) firstTry++
            wrongHere = false
            time.text = "%.1f s".format(ms / 1000f)
            prev.addLast(cur); while (prev.size > 2) prev.removeFirst()
            cur = next.removeFirst()
            next.addLast(pick(cur))
            staff.wrong = null
            flashGreen = true
            root.setBackgroundColor(if (showPreview) Color.WHITE else Color.rgb(220, 250, 225))
            root.removeCallbacks(clearFlash)
            root.postDelayed(clearFlash, 250)
            render()
            shownAt = now
        }

        fun finish() {
            if (done > 0) store.addSession(
                Session(System.currentTimeMillis(), done, (totalMs / done).toInt(), firstTry * 100 / done)
            )
            showMenu()
        }
    }
}
