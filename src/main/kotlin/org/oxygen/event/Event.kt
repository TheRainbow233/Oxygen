package org.oxygen.event

import java.lang.reflect.InvocationTargetException

abstract class Event {

    var isCancelled = false

    fun call() {
        isCancelled = false
        val listeners = EventManager.get(this.javaClass) ?: return
        val snapshot = listeners.toTypedArray()
        for (data in snapshot) {
            // A listener may unregister another handler during dispatch (e.g. sub-mode switching);
            // handlers removed that way must not receive the current event anymore.
            if (!listeners.contains(data)) continue
            try {
                data.target.invoke(data.source, this)
            } catch (e: InvocationTargetException) {
                e.cause?.printStackTrace() ?: e.printStackTrace()
            } catch (e: IllegalAccessException) {
                e.printStackTrace()
            }
        }
    }
}
