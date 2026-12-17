package org.oxygen.event

import java.lang.reflect.Method
import java.util.Objects

class Data(val source: Any, val target: Method, val priority: EventPriority) {

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Data) return false
        return source === other.source &&
                target.name == other.target.name &&
                target.parameterTypes.contentEquals(other.target.parameterTypes)
    }

    override fun hashCode(): Int =
        Objects.hash(source, target.name, target.parameterTypes.contentHashCode())
}
