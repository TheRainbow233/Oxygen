package org.oxygen.gui.chat

import net.minecraft.util.MathHelper

class ChatAnim {

    var value: Float = 0f
        private set

    private var from: Float = 0f
    private var to: Float = 0f
    private var startMs: Long = 0L
    private var durationMs: Int = 0

    fun setTarget(target: Float, duration: Int, now: Long) {
        if (target == to && duration == durationMs) return
        from = value
        to = target
        startMs = now
        durationMs = duration
    }

    fun update(now: Long) {
        if (durationMs <= 0) {
            value = to
            return
        }
        val t = MathHelper.clamp_float((now - startMs) / durationMs.toFloat(), 0f, 1f)
        val inv = 1f - t
        value = from + (to - from) * (1f - inv * inv * inv)
    }

    fun reset() {
        value = 0f
        from = 0f
        to = 0f
        startMs = 0L
        durationMs = 0
    }
}
