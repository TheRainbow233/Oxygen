package org.oxygen.event

import org.oxygen.annotations.EventTarget
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

object EventManager {

    private val REGISTRY =
        ConcurrentHashMap<Class<out Event>, CopyOnWriteArrayList<Data>>()

    @JvmStatic
    fun register(obj: Any) {
        var type: Class<*>? = obj.javaClass
        while (type != null && type != Any::class.java) {
            for (method in type.declaredMethods) {
                val annotation = method.getAnnotation(EventTarget::class.java) ?: continue
                if (method.parameterTypes.size != 1) continue

                val eventType = method.parameterTypes[0]
                if (!Event::class.java.isAssignableFrom(eventType)) continue

                @Suppress("UNCHECKED_CAST")
                val eventClass = eventType as Class<out Event>

                method.isAccessible = true
                val data = Data(obj, method, annotation.priority)

                val list = REGISTRY.computeIfAbsent(eventClass) { CopyOnWriteArrayList() }
                if (list.none { it == data }) {
                    list.add(data)
                    list.sortBy { it.priority.value }
                }
            }
            type = type.superclass
        }
    }

    @JvmStatic
    fun unregister(obj: Any) {
        REGISTRY.values.forEach { list ->
            list.removeIf { data -> data.source === obj }
        }
    }

    @JvmStatic
    fun get(eventClass: Class<out Event>): CopyOnWriteArrayList<Data>? =
        REGISTRY[eventClass]
}
