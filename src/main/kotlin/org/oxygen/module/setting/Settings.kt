package org.oxygen.module.setting

class BooleanValue @JvmOverloads constructor(
    name: String,
    initialValue: Boolean,
    visible: Visibility? = null,
    onChanged: ((Boolean) -> Unit)? = null
) : Setting<Boolean>(name, initialValue, visible, onChanged) {

    var value: Boolean = initialValue
        set(v) {
            val next = checkedValue(v)
            if (field == next) {
                return
            }
            field = next
            fireChanged(next)
        }

    override fun readValue(): Boolean {
        return value
    }

    override fun writeValue(value: Boolean) {
        this.value = value
    }

    fun toggle() {
        value = !value
    }
}

class NumberValue @JvmOverloads constructor(
    name: String,
    initialValue: Double,
    val minValue: Double,
    val maxValue: Double,
    val step: Double,
    visible: Visibility? = null,
    onChanged: ((Double) -> Unit)? = null
) : Setting<Double>(name, initialValue, visible, onChanged) {

    var value: Double = checkedValue(initialValue)
        set(v) {
            val next = checkedValue(v)
            if (field == next) {
                return
            }
            field = next
            fireChanged(next)
        }

    override fun readValue(): Double {
        return value
    }

    override fun writeValue(value: Double) {
        this.value = value
    }

    override fun isValid(value: Double): Boolean {
        if (value.isNaN() || value.isInfinite()) {
            return false
        }
        if (minValue > maxValue) {
            return true
        }
        return value in minValue..maxValue
    }
}

class ModeValue @JvmOverloads constructor(
    name: String,
    initialValue: String,
    options: Array<String> = emptyArray(),
    visible: Visibility? = null,
    onChanged: ((String) -> Unit)? = null
) : Setting<String>(name, initialValue, visible, onChanged) {

    private val modes = ArrayList<String>()

    init {
        modes.addAll(options)
    }

    var value: String = checkedValue(initialValue)
        set(v) {
            val next = canonicalize(checkedValue(v))
            if (field == next) {
                return
            }
            field = next
            fireChanged(next)
        }

    override fun readValue(): String {
        return value
    }

    override fun writeValue(value: String) {
        this.value = value
    }

    override fun isValid(value: String): Boolean {
        if (modes.isEmpty()) {
            return value.equals(defaultValue, ignoreCase = true)
        }
        return modes.any { it.equals(value, ignoreCase = true) }
    }

    private fun canonicalize(value: String): String {
        return modes.firstOrNull { it.equals(value, ignoreCase = true) } ?: value
    }

    fun getOptions(): ArrayList<String> {
        return ArrayList(modes)
    }

    fun addValue(value: String) {
        modes.add(value)
    }

    fun addAllValue(value: ArrayList<String>) {
        modes.addAll(value)
    }

    fun getCurrentModeIndex(): Int {
        var index = 0
        for (s in modes) {
            if (s.equals(value, ignoreCase = true)) {
                return index
            }
            index++
        }
        return index
    }

    fun setMode(name: String): Boolean {
        val matched = modes.firstOrNull { it.equals(name, ignoreCase = true) }
        value = matched ?: name
        return matched != null
    }
}
