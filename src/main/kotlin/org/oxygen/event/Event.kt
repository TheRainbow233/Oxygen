package org.oxygen.event

import java.lang.reflect.InvocationTargetException

abstract class Event {

    var isCancelled = false

    fun call() {
        isCancelled = false
        val listeners = EventManager.get(this.javaClass) ?: return
        for (data in listeners) {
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
