package org.oxygen.event.events

import org.oxygen.event.Event

class MotionEvent(
    val motionType: MotionType,
    var yaw: Float,
    var pitch: Float,
    var isGround: Boolean,
    var x: Double,
    var y: Double,
    var z: Double
) : Event() {
    enum class MotionType {
        PRE,
        POST
    }
}
