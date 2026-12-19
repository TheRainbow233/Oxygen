package org.oxygen.module.setting

import org.apache.logging.log4j.LogManager
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

abstract class Setting<V>(
    val name: String,
    protected var defaultValue: V,
    val visible: Visibility? = null,
    var onChanged: ((V) -> Unit)? = null
) : ReadWriteProperty<Any?, V> {

    @FunctionalInterface
    fun interface Visibility {
        fun check(): Boolean
    }

    private val extraVisible = CopyOnWriteArrayList<Visibility>()

    fun addVisibility(visibility: Visibility) {
        extraVisible.add(visibility)
    }

    protected abstract fun readValue(): V

    protected abstract fun writeValue(value: V)

    protected open fun isValid(value: V): Boolean {
        return true
    }

    fun accepts(value: V): Boolean {
        return isValid(value)
    }

    protected fun checkedValue(value: V): V {
        if (isValid(value)) {
            return value
        }
        LOGGER.warn("[Setting] $name 收到非法值 '$value'，已重置为默认值 '$defaultValue'")
        return defaultValue
    }

    protected fun fireChanged(value: V) {
        onChanged?.invoke(value)
    }

    fun isVisible(): Boolean {
        if (visible != null && !visible.check()) return false
        for (extra in extraVisible) {
            if (!extra.check()) return false
        }
        return true
    }

    fun reset() {
        writeValue(defaultValue)
    }

    override fun getValue(thisRef: Any?, property: KProperty<*>): V {
        return readValue()
    }

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: V) {
        writeValue(value)
    }

    fun getBooleanValue(): BooleanValue? {
        return this as? BooleanValue
    }

    fun getNumberValue(): NumberValue? {
        return this as? NumberValue
    }

    fun getModeValue(): ModeValue? {
        return if (this is ModeValue) {
            this
        } else null
    }

    fun getTextValue(): TextSetting? = this as? TextSetting

    fun getColorValue(): ColorSetting? = this as? ColorSetting

    fun getItemValue(): ItemSetting? = this as? ItemSetting

    fun getListValue(): ListValue? = this as? ListValue

    private companion object {
        val LOGGER = LogManager.getLogger("Oxygen")
    }
}
