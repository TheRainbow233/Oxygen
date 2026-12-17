package org.oxygen.module.modules.client

import java.util.concurrent.CopyOnWriteArrayList

object Notification {

    enum class NotificationType { INFO, SUCCESS, WARN, ERROR }

    data class Entry(
        val type: NotificationType,
        val title: String,
        val content: String,
        val createdAt: Long
    )

    const val MAX_STACK = 4
    const val DURATION_MS = 1500L
    const val ENTER_MS = 180L

    private val entries = CopyOnWriteArrayList<Entry>()

    @JvmStatic
    fun push(type: NotificationType, title: String, content: String) {
        val now = System.currentTimeMillis()
        prune(now)
        entries.add(Entry(type, title, content, now))
        while (entries.size > MAX_STACK) {
            entries.removeAt(0)
        }
    }

    @JvmStatic
    fun info(title: String, content: String) = push(NotificationType.INFO, title, content)

    @JvmStatic
    fun success(title: String, content: String) = push(NotificationType.SUCCESS, title, content)

    @JvmStatic
    fun warn(title: String, content: String) = push(NotificationType.WARN, title, content)

    @JvmStatic
    fun error(title: String, content: String) = push(NotificationType.ERROR, title, content)

    @JvmStatic
    fun clear() {
        entries.clear()
    }

    @JvmStatic
    fun activeEntries(now: Long = System.currentTimeMillis()): List<Entry> {
        prune(now)
        return entries.toList()
    }

    private fun prune(now: Long) {
        entries.removeAll { now - it.createdAt >= DURATION_MS }
    }
}
