package org.oxygen.accounts

import org.oxygen.utils.Lang

enum class AccountType {
    Cracked,
    Microsoft,
    Session,
    TheAltening;

    val displayName: String
        get() = Lang.tr("account.type.${name.lowercase()}")

    companion object {
        fun fromName(name: String?): AccountType? =
            values().firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}
