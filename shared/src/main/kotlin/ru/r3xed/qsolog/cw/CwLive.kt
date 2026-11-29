package ru.r3xed.qsolog.cw

import ru.r3xed.qsolog.morse.MorseCode

/**
 * The live line of the telegraph (GitHub #13, like N1MM's Ctrl+K): what is typed goes on the air letter by letter at
 * the set speed. [text] is the line as shown: its first [sent] characters are out, the rest wait. Backspace takes back
 * a letter that has not gone yet. Not thread-safe: the UI thread only.
 */
class CwLiveLine(private val sender: () -> CwSender?) {
    var text: String = ""
        private set

    /** Characters of [text] already on the air. */
    fun sent(): Int = (text.length - (sender()?.typedWaiting() ?: 0)).coerceIn(0, text.length)

    /** The line is now [new] (the screen keyboard's field): the added letters go out, the removed waiting ones are taken back. */
    fun input(new: String) {
        when (val c = change(text, new)) {
            is Change.Add -> add(c.text)
            is Change.Back -> back(c.n)
            null -> Unit
        }
    }

    /** A key of an external keyboard: one character, or Backspace ([back]). */
    fun key(ch: Char) = add(clean(ch.toString()))

    fun back(n: Int = 1) {
        val s = sender() ?: return
        val k = s.untype(n)
        text = text.dropLast(k)
    }

    /** The line closed: typed letters still waiting are dropped (a message sent by F1–F8 is left alone). */
    fun clear() {
        sender()?.let { s -> if (s.typedWaiting() > 0) s.stop() }
        text = ""
    }

    private fun add(t: String) {
        if (t.isEmpty()) return
        val s = sender() ?: return
        s.type(t)
        text += t
        // A long line keeps its end: the sent part at the start goes.
        if (text.length > MAX) text = text.drop(minOf(sent(), text.length - KEEP))
    }

    sealed interface Change {
        data class Add(val text: String) : Change
        data class Back(val n: Int) : Change
    }

    companion object {
        private const val MAX = 120
        private const val KEEP = 80

        /** What the line takes: the characters Morse has, and spaces, in capitals. */
        fun clean(s: String): String = s.uppercase().filter { it == ' ' || MorseCode.code(it) != null }

        /** The field went from [old] to [new]: letters added at the end, or taken back from it; an edit inside — null. */
        fun change(old: String, new: String): Change? {
            val n = clean(new)
            return when {
                n == old -> null
                n.startsWith(old) -> Change.Add(n.substring(old.length))
                old.startsWith(n) -> Change.Back(old.length - n.length)
                else -> null
            }
        }
    }
}
