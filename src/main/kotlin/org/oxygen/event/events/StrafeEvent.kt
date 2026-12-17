package org.oxygen.event.events

import org.oxygen.event.Event

class StrafeEvent(val strafe: Float, val forward: Float, val friction: Float) : Event()
