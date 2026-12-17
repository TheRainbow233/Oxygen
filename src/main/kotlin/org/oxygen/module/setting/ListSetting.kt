package org.oxygen.module.setting

enum class ListSelectionMode {
    SINGLE,
    MULTIPLE
}

class ListValue @JvmOverloads constructor(
    name: String,
    options: Array<String>,
    val mode: ListSelectionMode = ListSelectionMode.SINGLE,
    defaultSelected: Array<String> = emptyArray(),
    visible: Visibility? = null,
    onChanged: ((List<String>) -> Unit)? = null
) : Setting<List<String>>(name, emptyList(), visible, onChanged) {

    private val optionList: MutableList<String> = ArrayList(options.toList())

    private val initial: List<String> = normalize(defaultSelected.toList())

    var value: List<String> = initial
        set(v) {
            val next = normalize(v)
            if (field == next) {
                return
            }
            field = next
            fireChanged(next)
        }

    init {
        defaultValue = initial
    }

    override fun readValue(): List<String> = value

    override fun writeValue(value: List<String>) {
        this.value = value
    }

    override fun isValid(value: List<String>): Boolean =
        value.all { raw -> optionList.any { it.equals(raw, ignoreCase = true) } }

    private fun normalize(raw: List<String>): List<String> {
        val result = ArrayList<String>()
        for (item in raw) {
            val matched = optionList.firstOrNull { it.equals(item, ignoreCase = true) } ?: continue
            if (result.none { it.equals(matched, ignoreCase = true) }) {
                result.add(matched)
            }
        }
        if (mode == ListSelectionMode.SINGLE && result.size > 1) {
            return listOf(result.first())
        }
        if (mode == ListSelectionMode.SINGLE && result.isEmpty() && optionList.isNotEmpty()) {
            return listOf(optionList.first())
        }
        return result
    }

    @Synchronized
    fun getOptions(): List<String> = ArrayList(optionList)

    @Synchronized
    fun setOptions(newOptions: Collection<String>) {
        val cleaned = ArrayList<String>()
        for (raw in newOptions) {
            val option = raw.trim()
            if (option.isEmpty()) continue
            if (cleaned.none { it.equals(option, ignoreCase = true) }) {
                cleaned.add(option)
            }
        }
        val previous = value
        optionList.clear()
        optionList.addAll(cleaned)
        val valid = previous.filter { sel -> optionList.any { it.equals(sel, ignoreCase = true) } }
        val next: List<String> = if (mode == ListSelectionMode.SINGLE) {
            val matched = valid.firstOrNull()?.let { sel ->
                optionList.firstOrNull { it.equals(sel, ignoreCase = true) }
            } ?: optionList.firstOrNull()
            if (matched != null) listOf(matched) else emptyList()
        } else {
            valid.mapNotNull { sel -> optionList.firstOrNull { it.equals(sel, ignoreCase = true) } }
        }
        if (next != previous) {
            value = next
        }
    }

    @Synchronized
    fun isSelected(option: String): Boolean =
        value.any { it.equals(option, ignoreCase = true) }

    fun selected(): String? = value.firstOrNull()

    @Synchronized
    fun select(option: String) {
        val matched = optionList.firstOrNull { it.equals(option, ignoreCase = true) } ?: return
        if (mode == ListSelectionMode.SINGLE) {
            value = listOf(matched)
            return
        }
        val next = ArrayList(value)
        if (next.any { it.equals(matched, ignoreCase = true) }) {
            next.removeAll { it.equals(matched, ignoreCase = true) }
        } else {
            next.add(matched)
        }
        value = next
    }

    fun setSelected(selected: Collection<String>) {
        value = selected.toList()
    }

    fun clear() {
        if (mode == ListSelectionMode.MULTIPLE) {
            value = emptyList()
        }
    }
}
