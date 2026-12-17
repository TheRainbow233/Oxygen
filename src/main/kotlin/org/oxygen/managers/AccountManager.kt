package org.oxygen.managers

import org.oxygen.Oxygen
import org.oxygen.accounts.Account
import org.oxygen.accounts.AccountType
import org.oxygen.accounts.types.CrackedAccount
import org.oxygen.accounts.types.SessionAccount
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.minecraft.client.Minecraft
import net.minecraft.util.Session
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

object AccountManager {

    private val accounts = CopyOnWriteArrayList<Account<*>>()
    private val gson = GsonBuilder().setPrettyPrinting().create()

    @Volatile
    private var sessionAccount: Account<*>? = null

    @Volatile
    var current: Account<*>? = null
        private set

    @Volatile
    private var storedCurrentKey: String? = null

    @Volatile
    private var loaded: Boolean = false

    private val configFile: File
        get() = FileManager.file("Accounts.json")

    fun load() {
        if (loaded) return
        loaded = true
        accounts.clear()
        sessionAccount = null
        current = null
        storedCurrentKey = null
        val file = configFile
        if (file.isFile) {
            try {
                val text = FileManager.readText(file)
                val root = if (text != null) JsonParser().parse(text).asJsonObject else JsonObject()
                val array = root.getAsJsonArray("accounts")
                if (array != null) {
                    for (element in array) {
                        try {
                            if (!element.isJsonObject) continue
                            val account = Account.fromJson(element.asJsonObject)
                            if (account.type == AccountType.Cracked && account.cache.username.isBlank()) {
                                account.fetchInfo()
                            }
                            if (accounts.none { it == account }) {
                                accounts.add(account)
                            }
                        } catch (e: Exception) {
                            Oxygen.logger.warn("[AccountManager] 跳过损坏的账户记录: ${e.message}")
                        }
                    }
                }
                storedCurrentKey = root.get("current")?.asString
                if (!storedCurrentKey.isNullOrBlank()) {
                    current = accounts.firstOrNull { it.identityKey() == storedCurrentKey }
                }
            } catch (e: Exception) {
                Oxygen.logger.warn("[AccountManager] 读取 Accounts.json 失败: ${e.message}")
            }
        }
        syncFromSession()
    }

    private fun syncFromSession() {
        val mc = runCatching { Minecraft.getMinecraft() }.getOrNull() ?: return
        val session = runCatching { mc.session }.getOrNull() ?: return
        val username = runCatching { session.username }.getOrNull()?.trim().orEmpty()
        if (username.isEmpty()) return
        val token = runCatching { session.token }.getOrNull()?.trim().orEmpty()
        val sessionUuid = runCatching { Account.normalizeUuid(session.playerID.orEmpty()) }.getOrDefault("")
        val uuidValid = sessionUuid.length == 36 && sessionUuid.any { it != '0' && it != '-' }
        val legacy = token.isEmpty() || token == "0" || runCatching { session.sessionType == Session.Type.LEGACY }.getOrDefault(false)

        if (legacy) {
            val matched = accounts.firstOrNull {
                it.type == AccountType.Cracked && it.displayName.equals(username, ignoreCase = true)
            }
            if (matched != null) {
                sessionAccount = null
                current = matched
                return
            }
            val account = CrackedAccount(username)
            account.fetchInfo()
            if (uuidValid) account.cache.uuid = sessionUuid
            sessionAccount = account
            current = account
            return
        }

        val matched = accounts.firstOrNull {
            if (it.type == AccountType.Cracked) return@firstOrNull false
            if (uuidValid && it.cache.uuid.equals(sessionUuid, ignoreCase = true)) return@firstOrNull true
            it.cache.username.equals(username, ignoreCase = true) && it.cache.uuid.isBlank()
        }
        if (matched != null) {
            if (!matched.cache.username.equals(username) || (uuidValid && !matched.cache.uuid.equals(sessionUuid, ignoreCase = true))) {
                matched.cache.username = username
                if (uuidValid) matched.cache.uuid = sessionUuid
            }
            sessionAccount = null
            current = matched
            return
        }

        val account = SessionAccount(token)
        account.cache.username = username
        if (uuidValid) account.cache.uuid = sessionUuid
        account.verified = true
        account.lastError = null
        sessionAccount = account
        current = account
    }

    fun save() {
        synchronized(this) {
            try {
                val root = JsonObject()
                root.addProperty("version", 1)
                storedCurrentKey?.let { root.addProperty("current", it) }
                val array = JsonArray()
                for (account in accounts) {
                    val obj = JsonObject()
                    account.write(obj)
                    array.add(obj)
                }
                root.add("accounts", array)
                FileManager.writeText(configFile, gson.toJson(root))
            } catch (e: Exception) {
                Oxygen.logger.warn("[AccountManager] 保存 Accounts.json 失败: ${e.message}")
            }
        }
    }

    fun add(account: Account<*>) {
        val transient = sessionAccount
        if (transient != null && (transient == account || transient.identityKey() == account.identityKey())) {
            sessionAccount = null
            if (current === transient) {
                current = account
                storedCurrentKey = account.identityKey()
            }
        }
        if (accounts.none { it == account }) {
            accounts.add(account)
        }
        save()
    }

    fun exists(account: Account<*>): Boolean = accounts.contains(account)

    fun remove(account: Account<*>): Boolean {
        val removed = accounts.remove(account)
        if (removed) {
            if (current === account) {
                current = null
                storedCurrentKey = null
            }
            save()
        }
        return removed
    }

    fun setCurrent(account: Account<*>?) {
        if (account != null && account === sessionAccount) {
            current = account
            return
        }
        sessionAccount = null
        current = account
        storedCurrentKey = account?.identityKey()
        save()
    }

    fun size(): Int = accounts.size + if (sessionAccount != null) 1 else 0

    fun isEmpty(): Boolean = size() == 0

    fun get(index: Int): Account<*> {
        val transient = sessionAccount
        if (transient != null) {
            if (index == 0) return transient
            return accounts[index - 1]
        }
        return accounts[index]
    }

    fun getAll(): List<Account<*>> {
        val list = ArrayList<Account<*>>()
        sessionAccount?.let { list.add(it) }
        list.addAll(accounts)
        return list
    }

    fun getAccounts(): List<Account<*>> = getAll()

    fun replaceAll(accounts: List<Account<*>?>?) {
        this.accounts.clear()
        sessionAccount = null
        if (accounts != null) {
            for (account in accounts) {
                if (account != null) this.accounts.add(account)
            }
        }
        if (current != null && !this.accounts.contains(current)) {
            current = null
            storedCurrentKey = null
        }
        save()
    }

    fun reload() {
        loaded = false
        load()
    }
}
