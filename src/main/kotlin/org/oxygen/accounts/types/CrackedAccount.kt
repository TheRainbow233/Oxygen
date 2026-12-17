package org.oxygen.accounts.types

import org.oxygen.accounts.Account
import org.oxygen.accounts.AccountType
import org.oxygen.utils.Lang
import java.util.UUID

class CrackedAccount(name: String) : Account<CrackedAccount>(AccountType.Cracked, name) {

    override val displayName: String
        get() = cache.username.ifEmpty { name }

    override fun fetchInfo(): Boolean {
        val trimmed = name.trim()
        if (!USERNAME_REGEX.matches(trimmed)) {
            lastError = Lang.tr("account.error.cracked_username")
            return false
        }
        name = trimmed
        val uuid = UUID.nameUUIDFromBytes("OfflinePlayer:$trimmed".toByteArray(Charsets.UTF_8))
        cache.username = trimmed
        cache.uuid = uuid.toString()
        verified = true
        lastError = null
        return true
    }

    override fun login(): Boolean {
        if (cache.username.isBlank() || cache.uuid.isBlank()) {
            if (!fetchInfo()) return false
        }
        return super.login()
    }

    override fun equals(other: Any?): Boolean {
        return other is CrackedAccount && other.displayName.equals(displayName, ignoreCase = true)
    }

    override fun hashCode(): Int = displayName.lowercase().hashCode()

    companion object {
        val USERNAME_REGEX = Regex("^[A-Za-z0-9_]{3,16}$")
    }
}
