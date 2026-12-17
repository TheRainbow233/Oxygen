package org.oxygen.utils.timer

class TimeHelper {
    var lastMs: Long = 0L

    fun reset() {
        this.lastMs = System.currentTimeMillis()
    }

    fun delay(nextDelay: Long): Boolean {
        return System.currentTimeMillis() - lastMs >= nextDelay
    }

    fun delay(nextDelay: Float, reset: Boolean): Boolean {
        if (System.currentTimeMillis() - lastMs >= nextDelay) {
            if (reset) {
                this.reset()
            }
            return true
        }
        return false
    }

    fun isDelayComplete(valueState: Double): Boolean {
        return System.currentTimeMillis() - lastMs >= valueState
    }

    val elapsedTime: Long
        get() = System.currentTimeMillis() - this.lastMs
}

