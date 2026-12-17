package org.oxygen.event.events

import org.oxygen.event.Event

class StepEvent(val stepType: StepType, var stepHeight: Double) : Event() {

    enum class StepType {
        PRE,
        POST
    }

}
