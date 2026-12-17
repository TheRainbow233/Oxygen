package org.oxygen.gui.clickgui.flat

import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Keyboard

internal class FlatTextBuffer(
    private val maxLength: Int,
    private val read: () -> String,
    private val write: (String) -> Unit
) {

    var caret: Int = 0
        private set

    enum class Result { CONSUMED, ESCAPE, ENTER, NOT_HANDLED }

    fun moveCaretToEnd() {
        caret = read().length
    }

    fun setCaret(index: Int) {
        caret = index.coerceIn(0, read().length)
    }

    fun handleKey(typedChar: Char, keyCode: Int): Result {
        val text = read()
        caret = caret.coerceIn(0, text.length)
        val ctrl = Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL)
        if (ctrl) {
            return when (keyCode) {
                Keyboard.KEY_V -> {
                    insert(pasteText(), text)
                    Result.CONSUMED
                }
                Keyboard.KEY_C, Keyboard.KEY_X -> Result.CONSUMED
                Keyboard.KEY_A -> {
                    caret = text.length
                    Result.CONSUMED
                }
                else -> Result.NOT_HANDLED
            }
        }
        return when (keyCode) {
            Keyboard.KEY_ESCAPE -> Result.ESCAPE
            Keyboard.KEY_RETURN, Keyboard.KEY_NUMPADENTER -> Result.ENTER
            Keyboard.KEY_BACK -> {
                if (caret > 0) {
                    write(text.removeRange(caret - 1, caret))
                    caret--
                }
                Result.CONSUMED
            }
            Keyboard.KEY_DELETE -> {
                if (caret < text.length) {
                    write(text.removeRange(caret, caret + 1))
                }
                Result.CONSUMED
            }
            Keyboard.KEY_LEFT -> {
                if (caret > 0) caret--
                Result.CONSUMED
            }
            Keyboard.KEY_RIGHT -> {
                if (caret < text.length) caret++
                Result.CONSUMED
            }
            Keyboard.KEY_HOME -> {
                caret = 0
                Result.CONSUMED
            }
            Keyboard.KEY_END -> {
                caret = text.length
                Result.CONSUMED
            }
            else -> {
                if (typedChar >= ' ' && typedChar != '\u007f') {
                    insert(typedChar.toString(), text)
                    Result.CONSUMED
                } else {
                    Result.NOT_HANDLED
                }
            }
        }
    }

    private fun insert(raw: String, text: String) {
        val room = maxLength - text.length
        if (room <= 0) return
        val filtered = buildString {
            for (ch in raw) {
                if (ch >= ' ' && ch != '\u007f') append(ch)
            }
        }.take(room)
        if (filtered.isEmpty()) return
        val next = text.substring(0, caret) + filtered + text.substring(caret)
        write(next)
        caret += filtered.length
    }

    private fun pasteText(): String {
        return try {
            GuiScreen.getClipboardString() ?: ""
        } catch (_: Throwable) {
            ""
        }
    }
}
