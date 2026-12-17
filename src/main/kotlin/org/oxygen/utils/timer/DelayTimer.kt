package org.oxygen.utils.timer

class DelayTimer {
    private var prevTime: Long = 0

    constructor() {
        this.reset()
    }

    constructor(def: Long) {
        this.prevTime = System.currentTimeMillis() - def
    }

    fun hasPassed(milli: Double): Boolean {
        return System.currentTimeMillis() - this.prevTime >= milli
    }

    fun reset() {
        this.prevTime = System.currentTimeMillis()
    }

    val passed: Long
        get() = System.currentTimeMillis() - this.prevTime

    fun reset(def: Long) {
        this.prevTime = System.currentTimeMillis() - def
    }

    fun isDelayComplete(d: Double): Boolean {
        return this.hasPassed(d)
    }
}
