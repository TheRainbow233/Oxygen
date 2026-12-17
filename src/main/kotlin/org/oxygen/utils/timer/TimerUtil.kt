package org.oxygen.utils.timer

class TimerUtil {
    private var lastMS: Long

    init {
        this.lastMS = this.currentMS
    }

    private val currentMS: Long
        get() = System.nanoTime() / 1000000L

    fun hasReached(milliseconds: Double): Boolean {
        return (this.currentMS - this.lastMS).toDouble() >= milliseconds
    }

    fun reset() {
        this.lastMS = this.currentMS
    }

    fun delay(delayValue: Double): Boolean {
        return (time - lastMS).toFloat() >= delayValue
    }

    fun sleep(time: Long): Boolean {
        if (Companion.time >= time) {
            reset()
            return true
        }
        return false
    }

    fun hasTimeElapsed(time: Double, reset: Boolean): Boolean {
        if (Companion.time >= time) {
            if (reset) {
                reset()
            }

            return true
        }

        return false
    }

    fun isDelayComplete(delay: Long): Boolean {
        return System.currentTimeMillis() - this.lastMS > delay
    }

    companion object {
        val time: Long
            get() = System.nanoTime() / 1000000L
    }
}
