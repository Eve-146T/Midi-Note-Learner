package dev.prxmi.notes

/** A written note: midi pitch + how it is spelled. acc: -1 flat, 0 natural, +1 sharp. */
data class Note(val midi: Int, val letter: Int, val acc: Int) {
    val octave get() = (midi - acc) / 12 - 1
    /** Diatonic step: C0 = 0, D0 = 1 ... middle C (C4) = 28. */
    val step get() = octave * 7 + letter
    val name get() = LETTERS[letter] + when (acc) { 1 -> "♯"; -1 -> "♭"; else -> "" }
}

val LETTERS = arrayOf("C", "D", "E", "F", "G", "A", "B")
private val WHITE_PC = intArrayOf(0, 2, 4, 5, 7, 9, 11)

fun isWhite(midi: Int) = (midi % 12) in WHITE_PC

fun natural(midi: Int) = Note(midi, WHITE_PC.indexOf(midi % 12), 0)

fun sharp(midi: Int) = Note(midi, WHITE_PC.indexOf((midi - 1) % 12), 1)

fun flat(midi: Int) = Note(midi, WHITE_PC.indexOf((midi + 1) % 12), -1)

/** Default spelling for display (e.g. a wrongly played key). */
fun spell(midi: Int, preferFlat: Boolean = false) =
    if (isWhite(midi)) natural(midi) else if (preferFlat) flat(midi) else sharp(midi)

fun label(midi: Int) = natural(midi).let { it.name + it.octave }

/** White keys of an 88-key piano, used as slider stops. */
val WHITE_KEYS = (21..108).filter { isWhite(it) }
