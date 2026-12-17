package org.oxygen.gui.accounts

import org.oxygen.utils.MinecraftWrapper

import org.oxygen.accounts.Account
import org.oxygen.accounts.AccountExecutor
import org.oxygen.managers.AccountManager
import org.oxygen.accounts.AccountType
import org.oxygen.accounts.HeadTextures
import org.oxygen.accounts.MicrosoftLogin
import org.oxygen.accounts.types.CrackedAccount
import org.oxygen.accounts.types.MicrosoftAccount
import org.oxygen.accounts.types.SessionAccount
import org.oxygen.accounts.types.TheAlteningAccount
import org.oxygen.gui.clickgui.flat.FlatTextBuffer
import org.oxygen.gui.clickgui.flat.FlatUi
import org.oxygen.gui.clickgui.flat.scaleAlpha
import org.oxygen.gui.clickgui.flat.withAlphaInt
import org.oxygen.gui.mainmenu.MainMenu
import org.oxygen.module.modules.client.Notification
import org.oxygen.utils.Lang
import org.oxygen.utils.render.RenderUtil
import net.minecraft.client.audio.PositionedSoundRecord
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.util.ResourceLocation
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class AccountsScreen(private val parent: GuiScreen? = null) : GuiScreen() {

    private val ui = FlatUi()

    private var lastFrameMs = 0L
    private var nowMs = 0L
    private var dt = 0.016f
    private var openProgress = 0f
    private var mouseVX = -1f
    private var mouseVY = -1f

    private enum class Mode { LIST, FORM, MICROSOFT_WAIT }

    private enum class SortMode(val labelKey: String) {
        ADDED("accounts.sort.added"),
        NAME("accounts.sort.name"),
        TYPE("accounts.sort.type");

        val label: String get() = Lang.tr(labelKey)

        fun next(): SortMode = values()[(ordinal + 1) % values().size]
    }

    private data class Hit(val x: Float, val y: Float, val w: Float, val h: Float, val action: () -> Unit) {
        fun contains(px: Float, py: Float): Boolean = px >= x && px <= x + w && py >= y && py <= y + h
    }

    private data class MetaPart(val text: String, val color: Int, val icon: String? = null)

    private val hits = ArrayList<Hit>()

    private var mode = Mode.LIST
    private var sortMode = SortMode.ADDED

    private var searchText = ""
    private val searchBuffer = FlatTextBuffer(64, { searchText }, { searchText = it })
    private var searchFocused = false
    private var searchRect: FloatArray? = null

    private var formType = AccountType.Cracked
    private var formText = ""
    private var formError: String? = null
    private var formBusy = false
    private var showToken = false
    private var fieldFocused = false
    private var fieldRect: FloatArray? = null
    private val fieldBuffer = FlatTextBuffer(8192, { formText }, { formText = it })
    private var formGeneration = 0

    private var msDeviceCode: MicrosoftLogin.DeviceCode? = null
    private var msError: String? = null
    private var msGenerating = false
    private var msGeneration = 0

    private var scroll = 0f
    private var scrollTarget = 0f
    private var maxScroll = 0f

    private var busyAccount: Account<*>? = null
    private var loginGeneration = 0
    private var confirmDelete: Account<*>? = null
    private var confirmUntil = 0L

    private var toastText: String? = null
    private var toastError = false
    private var toastStart = 0L
    private var toastUntil = 0L

    override fun initGui() {
        super.initGui()
        val sr = ScaledResolution(mc)
        ui.update(sr)
        AccountManager.load()
        for (account in AccountManager.getAccounts()) {
            if (account.type == AccountType.Cracked && account.cache.username.isBlank()) {
                account.fetchInfo()
            }
            account.cache.loadHead(account.type != AccountType.Cracked)
        }
        openProgress = 0f
        lastFrameMs = 0L
        mode = Mode.LIST
        searchFocused = false
        fieldFocused = false
        searchText = ""
        searchBuffer.setCaret(0)
        scroll = 0f
        scrollTarget = 0f
        busyAccount = null
        confirmDelete = null
        toastText = null
        Keyboard.enableRepeatEvents(true)
    }

    override fun onGuiClosed() {
        Keyboard.enableRepeatEvents(false)
        cancelMicrosoftFlow(false)
        confirmDelete = null
        super.onGuiClosed()
    }

    private fun playClick() {
        mc.soundHandler.playSound(PositionedSoundRecord.create(ResourceLocation("gui.button.press"), 1.0f))
    }

    private fun showToast(text: String, error: Boolean) {
        toastText = text
        toastError = error
        toastStart = System.currentTimeMillis()
        toastUntil = toastStart + 2400L
    }

    private fun filteredAccounts(): List<Account<*>> {
        val query = searchText.trim().lowercase()
        val list = AccountManager.getAccounts().filter { account ->
            if (query.isEmpty()) return@filter true
            account.displayName.lowercase().contains(query) ||
                    account.type.name.lowercase().contains(query) ||
                    account.type.displayName.lowercase().contains(query)
        }
        return when (sortMode) {
            SortMode.ADDED -> list
            SortMode.NAME -> list.sortedBy { it.displayName.lowercase() }
            SortMode.TYPE -> list.sortedBy { it.type.ordinal }
        }
    }

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        val sr = ScaledResolution(mc)
        ui.update(sr)
        mouseVX = ui.toVirtualX(mouseX.toFloat())
        mouseVY = ui.toVirtualY(mouseY.toFloat())

        val current = System.currentTimeMillis()
        dt = if (lastFrameMs == 0L) 0.016f else ((current - lastFrameMs).coerceIn(0L, 50L) / 1000f)
        lastFrameMs = current
        nowMs = current
        openProgress = (openProgress + dt / 0.18f).coerceAtMost(1f)
        if (confirmDelete != null && nowMs > confirmUntil) confirmDelete = null
        if (toastText != null && nowMs > toastUntil) toastText = null

        hits.clear()
        searchRect = null
        fieldRect = null

        RenderUtil.renderImage(MainMenu.Resource.getFlatBackground(), 0, 0, sr.scaledWidth, sr.scaledHeight)

        GlStateManager.pushMatrix()
        GlStateManager.translate(ui.originX, ui.originY, 0f)
        GlStateManager.scale(ui.scale, ui.scale, 1f)
        GlStateManager.disableDepth()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        try {
            drawTopBar()
            val slide = (1f - easeOutCubic(openProgress)) * 8f
            GlStateManager.pushMatrix()
            GlStateManager.translate(0f, slide, 0f)
            drawPanel()
            GlStateManager.popMatrix()
            drawToast()
        } finally {
            ui.clearScissor()
            GlStateManager.color(1f, 1f, 1f, 1f)
            GlStateManager.enableDepth()
            GlStateManager.popMatrix()
        }
        super.drawScreen(mouseX, mouseY, partialTicks)
    }

    private fun drawTopBar() {
        val text = "ACCOUNT MANAGER · 1.8.9"
        val tracking = 2.7f
        val textW = ui.textWidth(17, text, tracking)
        val pillX = 42f
        val pillY = 36f
        val pillH = 52f
        val pillW = 24f + 9f + 12f + textW + 24f
        ui.drawSoftShadow(pillX, pillY, pillW, pillH, 26f, 0x122246, 0.10f, 3f, 1.5f)
        ui.drawRoundedRect(pillX, pillY, pillW, pillH, 26f, PANEL_BG)
        ui.drawRoundedOutline(pillX, pillY, pillW, pillH, 26f, 0xD9FFFFFF.toInt(), 1f)
        val cy = pillY + pillH / 2f
        ui.drawCircle(pillX + 24f + 4.5f, cy, 4.5f, ACCENT)
        ui.drawText(17, text, pillX + 24f + 9f + 12f, cy, 0xFF657795.toInt(), tracking)

        val bx = 1920f - 42f - 62f
        val by = 32f
        val hovered = hovered(bx, by, 62f, 62f)
        ui.drawSoftShadow(bx, by, 62f, 62f, 31f, 0x122246, 0.10f + if (hovered) 0.08f else 0f, 4f, 1.5f)
        ui.drawRoundedRect(bx, by, 62f, 62f, 31f, if (hovered) 0xFFE7EEFF.toInt() else PANEL_BG)
        ui.drawRoundedOutline(bx, by, 62f, 62f, 31f, if (hovered) 0x806B8AF6.toInt() else 0xD9FFFFFF.toInt(), 1f)
        ui.drawIcon(38, ICON_BACK, bx + 31f, by + 31f, if (hovered) ACCENT else 0xFF50628A.toInt())
        hit(bx, by, 62f, 62f) { goBack() }
    }

    private fun drawPanel() {
        val px = PANEL_X
        val py = PANEL_Y
        val pw = PANEL_W
        val ph = PANEL_H
        ui.drawSoftShadow(px, py, pw, ph, 44f, 0x2C447A, 0.16f, 18f, 6f, 8)
        ui.drawRoundedRect(px, py, pw, ph, 44f, PANEL_BG)
        ui.drawRoundedOutline(px, py, pw, ph, 44f, 0xD9FFFFFF.toInt(), 1.5f)

        val contentX = px + 44f
        val contentRight = px + pw - 44f

        ui.drawRoundedRect(contentX, py + 38f, 6f, 40f, 3f, ACCENT)
        ui.drawText(40, Lang.tr("accounts.title"), contentX + 22f, py + 58f, INK, 1.2f)
        ui.drawText(13, "ACCOUNTS", contentX + 22f, py + 102f, MUTED, 3.6f)

        drawCurrentChip(contentRight, py + 38f)

        val dividerY = py + 138f
        ui.drawHorizontalGradient(
            contentX, dividerY, pw - 88f, 1f,
            0x387B89A8, 0x107B89A8
        )

        when (mode) {
            Mode.LIST -> {
                drawToolbar(contentX, contentRight)
                drawList(contentX, contentRight)
                drawAddBar(contentX, contentRight)
            }
            Mode.FORM -> drawForm(contentX, contentRight)
            Mode.MICROSOFT_WAIT -> drawMicrosoftWait(contentX, contentRight)
        }
    }

    private fun drawCurrentChip(right: Float, y: Float) {
        val current = AccountManager.current
        val name = current?.displayName ?: mc.session.username
        val currentLabel = Lang.tr("accounts.current")
        val nameW = ui.textWidth(18, name)
        val labelW = ui.textWidth(12, currentLabel, 1.2f)
        val textW = max(nameW, labelW)
        val chipW = 10f + 44f + 12f + textW + 18f
        val chipX = right - chipW
        val chipH = 62f
        ui.drawRoundedRect(chipX, y, chipW, chipH, 22f, 0xFFEDF3FF.toInt())
        ui.drawRoundedOutline(chipX, y, chipW, chipH, 22f, 0x386C8AF7, 1f)
        val tex = current?.cache?.getHeadTexture(name) ?: HeadTextures.defaultHead(name)
        drawHeadTexture(tex, chipX + 10f, y + 9f, 44f)
        ui.drawRoundedOutline(chipX + 10f, y + 9f, 44f, 44f, 14f, 0x1A34425F, 1f)
        ui.drawText(12, currentLabel, chipX + 66f, y + 21f, MUTED, 1.2f)
        ui.drawText(18, ui.fitText(18, name, textW), chipX + 66f, y + 42f, INK)
    }

    private fun drawToolbar(contentX: Float, contentRight: Float) {
        val toolbarY = PANEL_Y + 156f
        val toolbarH = 56f
        val centerY = toolbarY + toolbarH / 2f
        val filtered = filteredAccounts()

        val sortLabel = sortMode.label
        val sortW = 20f + 24f + 9f + ui.textWidth(17, sortLabel) + 8f + 16f + 20f
        val countText = if (searchText.isBlank()) {
            Lang.tr("accounts.count", AccountManager.size())
        } else {
            Lang.tr("accounts.count.filtered", filtered.size, AccountManager.size())
        }
        val countW = ui.textWidth(16, countText) + 12f
        val searchX = contentX
        val searchY = toolbarY
        val searchW = (contentRight - contentX) - countW - sortW - 28f
        searchRect = floatArrayOf(searchX, searchY, searchW, toolbarH)

        ui.drawRoundedRect(searchX, searchY, searchW, toolbarH, 28f, SURFACE)
        ui.drawRoundedOutline(
            searchX, searchY, searchW, toolbarH, 28f,
            if (searchFocused) 0xB36C8AF6.toInt() else 0x286C8AF7,
            if (searchFocused) 1.5f else 1f
        )
        ui.drawIcon(28, ICON_SEARCH, searchX + 34f, centerY, 0xFF7C8DB0.toInt())

        val textX = searchX + 60f
        val maxTextW = searchW - 88f
        val display = if (searchText.isEmpty()) Lang.tr("accounts.search.placeholder") else ui.fitText(19, searchText, maxTextW)
        val textColor = if (searchText.isEmpty()) 0xFF8D9AB5.toInt() else INK
        ui.drawText(19, display, textX, centerY, textColor)
        if (searchFocused && blinkOn()) {
            val caretX = textX + ui.textWidth(19, display) + 2f
            ui.drawRect(caretX, centerY - 11f, 2f, 22f, ACCENT)
        }
        hit(searchX, searchY, searchW, toolbarH) {
            searchFocused = true
            fieldFocused = false
            searchBuffer.moveCaretToEnd()
        }

        ui.drawTextRight(16, countText, contentRight - sortW - 14f, centerY, MUTED)

        val sortX = contentRight - sortW
        val sortHover = hovered(sortX, toolbarY, sortW, toolbarH)
        ui.drawRoundedRect(sortX, toolbarY, sortW, toolbarH, 28f, if (sortHover) 0xFFE7EEFF.toInt() else SURFACE)
        ui.drawRoundedOutline(sortX, toolbarY, sortW, toolbarH, 28f, if (sortHover) 0x806C8AF6.toInt() else 0x286C8AF7, 1f)
        ui.drawIcon(24, ICON_SORT, sortX + 32f, centerY, 0xFF5F79D8.toInt())
        ui.drawText(17, sortLabel, sortX + 50f, centerY, INK2)
        ui.drawIcon(18, ICON_CHEVRON, sortX + sortW - 24f, centerY, 0xFF9AA7C2.toInt())
        hit(sortX, toolbarY, sortW, toolbarH) {
            sortMode = sortMode.next()
            scroll = 0f
            scrollTarget = 0f
        }
    }

    private fun drawList(contentX: Float, contentRight: Float) {
        val viewportX = contentX
        val viewportY = PANEL_Y + 230f
        val viewportW = contentRight - contentX
        val viewportH = 484f
        val filtered = filteredAccounts()
        val contentH = if (filtered.isEmpty()) 0f else filtered.size * (ROW_H + ROW_GAP) - ROW_GAP
        maxScroll = max(0f, contentH - viewportH)
        scrollTarget = scrollTarget.coerceIn(0f, maxScroll)
        scroll = scroll.coerceIn(0f, maxScroll)

        if (filtered.isEmpty()) {
            drawEmptyState(viewportX, viewportY, viewportW, viewportH, AccountManager.size() > 0)
            return
        }

        ui.enableScissor(viewportX, viewportY, viewportW, viewportH)
        try {
            for (i in filtered.indices) {
                val rowY = viewportY - scroll + i * (ROW_H + ROW_GAP)
                if (rowY + ROW_H < viewportY - 1f) continue
                if (rowY > viewportY + viewportH + 1f) break
                drawAccountRow(filtered[i], viewportX, rowY, viewportW, ROW_H)
            }
        } finally {
            ui.disableScissor()
        }

        if (maxScroll > 0.01f) {
            val trackX = contentRight + 8f
            val trackY = viewportY + 4f
            val trackW = 6f
            val trackH = viewportH - 8f
            ui.drawRoundedRect(trackX, trackY, trackW, trackH, 3f, 0x1F7B89A8)
            val thumbH = max(60f, trackH * viewportH / contentH)
            val thumbY = trackY + (trackH - thumbH) * (scroll / maxScroll)
            ui.drawRoundedRect(trackX, thumbY, trackW, thumbH, 3f, 0x6B6C8AF6)
        }
    }

    private fun drawEmptyState(x: Float, y: Float, w: Float, h: Float, filtered: Boolean) {
        val icon = if (filtered) ICON_SEARCH else ICON_ACCOUNT
        val title = Lang.tr(if (filtered) "accounts.empty.no_match" else "accounts.empty.none")
        val hint = Lang.tr(if (filtered) "accounts.empty.no_match_hint" else "accounts.empty.none_hint")
        val cx = x + w / 2f
        val cy = y + h / 2f
        ui.drawCircle(cx, cy - 78f, 40f, 0xFFE7EEFF.toInt())
        ui.drawIcon(46, icon, cx, cy - 78f, 0x806B8AF6.toInt())
        ui.drawTextCentered(26, title, cx, cy - 4f, INK)
        ui.drawTextCentered(17, hint, cx, cy + 32f, MUTED)
    }

    private fun drawAccountRow(account: Account<*>, x: Float, y: Float, w: Float, h: Float) {
        val isCurrent = AccountManager.current === account
        val isBusy = busyAccount === account
        val anyBusy = busyAccount != null
        val rowHover = hovered(x, y, w, h)
        val confirming = confirmDelete === account && nowMs <= confirmUntil

        hit(x, y, w, h) {
            if (mode == Mode.LIST && !anyBusy && !isCurrent) startLogin(account)
        }

        if (isCurrent) {
            ui.drawSoftShadow(x, y, w, h, 26f, 0x4864BE, 0.08f, 6f, 2f, 4)
            ui.drawRoundedHorizontalGradient(
                x, y, w, h, 26f,
                intArrayOf(0xF2E7EFFF.toInt(), 0xF2F0F5FF.toInt())
            )
            ui.drawRoundedOutline(x, y, w, h, 26f, 0x616C8AF7, 1f)
            ui.drawRoundedRect(x + 1f, y + 22f, 5f, h - 44f, 2.5f, ACCENT)
        } else if (rowHover && !anyBusy) {
            ui.drawSoftShadow(x, y, w, h, 26f, 0x4864BE, 0.12f, 8f, 2f, 5)
            ui.drawRoundedRect(x, y, w, h, 26f, 0xFFFFFFFF.toInt())
            ui.drawRoundedOutline(x, y, w, h, 26f, 0x6B6C8AF6, 1f)
        } else {
            ui.drawRoundedRect(x, y, w, h, 26f, 0xA8FFFFFF.toInt())
            ui.drawRoundedOutline(x, y, w, h, 26f, 0xE6FFFFFF.toInt(), 1f)
        }

        val ax = x + 18f
        val ay = y + 17f
        val head = account.cache.getHeadTexture(account.displayName)
        drawHeadTexture(head, ax, ay, 54f)
        ui.drawRoundedOutline(ax, ay, 54f, 54f, 17f, 0x1A34425F, 1f)

        val textX = ax + 54f + 16f
        val nameColor = if (isCurrent) 0xFF2F4BB8.toInt() else INK
        val currentLabel = Lang.tr("accounts.current")
        val badgeW = if (isCurrent) 41f + ui.textWidth(13, currentLabel) else 0f
        val maxNameW = max(80f, (x + w - 230f) - textX - if (isCurrent) badgeW + 10f else 0f)
        val nameText = ui.fitText(23, account.displayName, maxNameW)
        val drawnNameW = ui.textWidth(23, nameText)
        ui.drawText(23, nameText, textX, y + 33f, nameColor)
        if (isCurrent) {
            val badgeX = textX + drawnNameW + 10f
            val badgeY = y + 21f
            ui.drawRoundedRect(badgeX, badgeY, badgeW, 24f, 12f, 0xFFDFE9FF.toInt())
            ui.drawIcon(16, ICON_CHECK, badgeX + 18f, badgeY + 12f, 0xFF4A66D8.toInt())
            ui.drawText(13, currentLabel, badgeX + 31f, badgeY + 12f, 0xFF4A66D8.toInt())
        }

        val metaY = y + 58f
        ui.drawCircle(textX + 4f, metaY, 4f, typeColor(account.type))
        val typeLabel = account.type.displayName
        ui.drawText(15, typeLabel, textX + 16f, metaY, 0xFF8996B2.toInt())
        var cursor = textX + 16f + ui.textWidth(15, typeLabel)
        val parts = metaParts(account, isCurrent, isBusy)
        for (part in parts) {
            val sepW = ui.textWidth(15, "·")
            ui.drawText(15, "·", cursor + 4f, metaY, 0xFFC2CBDD.toInt())
            cursor += 8f + sepW + 4f
            if (part.icon != null) {
                ui.drawIcon(16, part.icon, cursor + 8f, metaY, part.color)
                cursor += 18f
            }
            val partText = ui.fitText(15, part.text, max(40f, (x + w - 240f) - cursor))
            ui.drawText(15, partText, cursor, metaY, part.color)
            cursor += ui.textWidth(15, partText)
        }

        val deleteX = x + w - 20f - 44f
        val actionY = y + 22f
        val deleteHover = hovered(deleteX, actionY, 44f, 44f)
        val deleteIconColor = when {
            isCurrent -> 0xFFB8C3D9.toInt()
            deleteHover -> WHITE
            else -> 0xFF7E8DAB.toInt()
        }
        if (confirming) {
            val label = Lang.tr("accounts.confirm_delete")
            val confirmW = 11f + 21f + 6f + ui.textWidth(15, label) + 16f
            val bx = deleteX + 44f - confirmW
            ui.drawRoundedRect(bx, actionY, confirmW, 44f, 22f, 0xFFE57366.toInt())
            ui.drawIcon(21, ICON_TRASH, bx + 11f + 10.5f, actionY + 22f, WHITE)
            ui.drawText(15, label, bx + 11f + 21f + 6f, actionY + 22f, WHITE)
            hit(bx, actionY, confirmW, 44f) { onDeleteClick(account) }
        } else {
            val dbg = when {
                isCurrent -> 0xFFF3F6FC.toInt()
                deleteHover -> 0xFFE57366.toInt()
                else -> 0xFFEEF3FB.toInt()
            }
            ui.drawCircle(deleteX + 22f, actionY + 22f, 22f, dbg)
            ui.drawIcon(23, ICON_TRASH, deleteX + 22f, actionY + 22f, deleteIconColor)
            hit(deleteX, actionY, 44f, 44f) { onDeleteClick(account) }
        }

        val loginText = Lang.tr(if (isCurrent) "accounts.signed_in" else "accounts.sign_in")
        val loginIcon = if (isCurrent) ICON_CHECK else ICON_LOGIN
        val loginW = if (isCurrent) {
            18f + 21f + 7f + ui.textWidth(16, loginText) + 18f
        } else {
            15f + 22f + 8f + ui.textWidth(16, loginText) + 20f
        }
        val loginX = deleteX - 10f - loginW
        val loginBg = if (isCurrent) {
            0x246C8AF7
        } else if (anyBusy && !isBusy) {
            0x806B8AF6.toInt()
        } else {
            ACCENT
        }
        if (!isCurrent) {
            ui.drawSoftShadow(loginX, actionY, loginW, 44f, 22f, 0x506EE8, 0.18f, 5f, 1.5f, 4)
        }
        ui.drawRoundedRect(loginX, actionY, loginW, 44f, 22f, loginBg)
        val loginFg = if (isCurrent) 0xFF4A66D8.toInt() else WHITE
        if (isBusy) {
            drawSpinner(loginX + 26f, actionY + 22f, loginFg)
            ui.drawText(16, Lang.tr("accounts.checking"), loginX + 40f, actionY + 22f, loginFg)
        } else {
            val iconX = if (isCurrent) loginX + 18f + 10.5f else loginX + 15f + 11f
            ui.drawIcon(if (isCurrent) 21 else 22, loginIcon, iconX, actionY + 22f, loginFg)
            val textX2 = if (isCurrent) loginX + 18f + 21f + 7f else loginX + 15f + 22f + 8f
            ui.drawText(16, loginText, textX2, actionY + 22f, loginFg)
        }
        hit(loginX, actionY, loginW, 44f) {
            if (mode == Mode.LIST && !anyBusy && !isCurrent) startLogin(account)
        }
    }

    private fun metaParts(account: Account<*>, isCurrent: Boolean, isBusy: Boolean): List<MetaPart> {
        val parts = ArrayList<MetaPart>()
        if (isBusy) {
            parts.add(MetaPart(Lang.tr("accounts.meta.checking"), ACCENT))
            return parts
        }
        if (account.type == AccountType.Cracked) {
            parts.add(MetaPart(Lang.tr("accounts.meta.local_session"), MUTED))
            return parts
        }
        val error = account.lastError
        if (!account.verified && !error.isNullOrBlank()) {
            parts.add(MetaPart(error, ERR_COLOR, ICON_WARN))
            return parts
        }
        if (account.cache.username.isBlank()) {
            parts.add(MetaPart(Lang.tr("accounts.meta.unverified"), WARN_COLOR))
            return parts
        }
        when (account.type) {
            AccountType.Session -> {
                parts.add(MetaPart(Lang.tr("accounts.meta.session_token"), MUTED))
                if (account.verified) parts.add(MetaPart(Lang.tr("accounts.meta.valid"), OK_COLOR, ICON_CHECK))
                else parts.add(MetaPart(Lang.tr("accounts.meta.saved"), MUTED))
            }
            AccountType.Microsoft -> {
                parts.add(MetaPart(Lang.tr("accounts.meta.refresh_valid"), MUTED))
                if (account.verified) parts.add(MetaPart(Lang.tr("accounts.meta.ready"), OK_COLOR, ICON_CHECK))
                else parts.add(MetaPart(Lang.tr("accounts.meta.saved"), MUTED))
            }
            AccountType.TheAltening -> {
                parts.add(MetaPart(Lang.tr("accounts.meta.token_valid"), MUTED))
                if (account.verified) parts.add(MetaPart(Lang.tr("accounts.meta.ready"), OK_COLOR, ICON_CHECK))
                else parts.add(MetaPart(Lang.tr("accounts.meta.saved"), MUTED))
            }
            else -> {}
        }
        if (error != null && account.verified) {
            parts.add(MetaPart(error, WARN_COLOR, ICON_WARN))
        }
        return parts
    }

    private fun typeColor(type: AccountType): Int = when (type) {
        AccountType.Cracked -> 0xFF7F93B8.toInt()
        AccountType.Microsoft -> 0xFF4F9DF7.toInt()
        AccountType.Session -> 0xFF9B7BF0.toInt()
        AccountType.TheAltening -> 0xFF2FBFA8.toInt()
    }

    private fun drawAddBar(contentX: Float, contentRight: Float) {
        val y = PANEL_Y + PANEL_H - 24f - 64f
        val totalW = contentRight - contentX
        val gap = 14f
        val btnW = (totalW - gap * 3f) / 4f
        val items = arrayOf(
            Triple(AccountType.Cracked, Lang.tr("accounts.add.cracked"), ICON_PERSON),
            Triple(AccountType.Microsoft, Lang.tr("accounts.add.microsoft"), ICON_ADD),
            Triple(AccountType.Session, Lang.tr("accounts.add.session"), ICON_KEY),
            Triple(AccountType.TheAltening, Lang.tr("accounts.add.thealtening"), ICON_LOCK)
        )
        for (i in items.indices) {
            val (type, label, glyph) = items[i]
            val bx = contentX + i * (btnW + gap)
            val hover = hovered(bx, y, btnW, 64f) && busyAccount == null
            ui.drawRoundedRect(bx, y, btnW, 64f, 22f, if (hover) ACCENT else 0xEBEEF3FB.toInt())
            ui.drawRoundedOutline(bx, y, btnW, 64f, 22f, if (hover) ACCENT else 0xE6FFFFFF.toInt(), 1f)
            if (hover) {
                ui.drawSoftShadow(bx, y, btnW, 64f, 22f, 0x506EE8, 0.20f, 8f, 2f, 5)
            }
            val labelW = ui.textWidth(19, label)
            val contentW = 34f + 11f + labelW
            val startX = bx + (btnW - contentW) / 2f
            val cy = y + 32f
            ui.drawCircle(startX + 17f, cy, 17f, if (hover) 0x38FFFFFF else 0xFFE2EBFF.toInt())
            ui.drawIcon(22, glyph, startX + 17f, cy, if (hover) WHITE else 0xFF4F6FE8.toInt())
            ui.drawText(19, label, startX + 45f, cy, if (hover) WHITE else 0xFF3F5077.toInt())
            hit(bx, y, btnW, 64f) {
                if (busyAccount == null) startAdd(type)
            }
        }
    }

    private fun drawForm(contentX: Float, contentRight: Float) {
        val title = Lang.tr("accounts.form.title", formType.displayName)
        ui.drawText(26, title, contentX, PANEL_Y + 186f, INK)

        val fieldX = contentX
        val fieldY = PANEL_Y + 216f
        val fieldW = contentRight - contentX
        val fieldH = 60f
        fieldRect = floatArrayOf(fieldX, fieldY, fieldW, fieldH)

        ui.drawRoundedRect(fieldX, fieldY, fieldW, fieldH, 24f, SURFACE)
        ui.drawRoundedOutline(
            fieldX, fieldY, fieldW, fieldH, 24f,
            when {
                formError != null -> 0xB3D4695D.toInt()
                fieldFocused -> 0xB36C8AF6.toInt()
                else -> 0x286C8AF7
            },
            if (fieldFocused) 1.5f else 1f
        )
        hit(fieldX, fieldY, fieldW, fieldH) {
            if (!formBusy) {
                fieldFocused = true
                searchFocused = false
                fieldBuffer.moveCaretToEnd()
            }
        }

        val tokenType = formType != AccountType.Cracked
        val reserveRight = if (tokenType) 60f else 0f
        val textX = fieldX + 24f
        val maxTextW = fieldW - 48f - reserveRight
        val centerY = fieldY + fieldH / 2f
        val placeholder = when (formType) {
            AccountType.Cracked -> Lang.tr("accounts.form.placeholder.cracked")
            AccountType.Session -> Lang.tr("accounts.form.placeholder.session")
            AccountType.TheAltening -> Lang.tr("accounts.form.placeholder.thealtening")
            else -> ""
        }
        val rawDisplay = when {
            formText.isEmpty() -> placeholder
            tokenType && !showToken -> "•".repeat(formText.length.coerceAtMost(160))
            else -> formText
        }
        val display = if (formText.isEmpty()) ui.fitText(19, rawDisplay, maxTextW) else fitTextTail(19, rawDisplay, maxTextW)
        ui.drawText(19, display, textX, centerY, if (formText.isEmpty()) 0xFF8D9AB5.toInt() else INK)
        if (fieldFocused && !formBusy && blinkOn()) {
            val caretX = textX + ui.textWidth(19, display) + 2f
            ui.drawRect(caretX, centerY - 12f, 2f, 24f, ACCENT)
        }

        if (tokenType) {
            val eyeX = fieldX + fieldW - 52f
            val eyeHover = hovered(eyeX, fieldY + 8f, 44f, 44f)
            ui.drawIcon(24, if (showToken) ICON_EYE else ICON_EYE_OFF, eyeX + 22f, centerY, if (eyeHover) INK2 else MUTED)
            hit(eyeX, fieldY + 8f, 44f, 44f) { showToken = !showToken }
        }

        val hintY = fieldY + fieldH + 30f
        if (formError != null) {
            ui.drawIcon(18, ICON_WARN, fieldX + 10f, hintY, ERR_COLOR)
            ui.drawText(16, formError!!, fieldX + 26f, hintY, ERR_COLOR)
        } else {
            val hint = Lang.tr(if (tokenType) "accounts.form.hint.token" else "accounts.form.hint.cracked")
            ui.drawText(16, hint, fieldX + 2f, hintY, MUTED)
        }

        val buttonY = PANEL_Y + PANEL_H - 24f - 56f
        val cancelW = 150f
        val cancelHover = hovered(contentX, buttonY, cancelW, 56f)
        ui.drawRoundedRect(contentX, buttonY, cancelW, 56f, 28f, if (cancelHover) 0xFFE7EEFF.toInt() else 0x99FFFFFF.toInt())
        ui.drawRoundedOutline(contentX, buttonY, cancelW, 56f, 28f, if (cancelHover) 0x806C8AF6.toInt() else 0xFFD5DEEE.toInt(), 1f)
        ui.drawTextCentered(18, Lang.tr("accounts.button.cancel"), contentX + cancelW / 2f, buttonY + 28f, INK2)
        hit(contentX, buttonY, cancelW, 56f) { cancelForm() }

        val addX = contentX + cancelW + 14f
        val addW = 190f
        val addBg = if (formBusy) 0x806B8AF6.toInt() else ACCENT
        if (!formBusy) ui.drawSoftShadow(addX, buttonY, addW, 56f, 28f, 0x506EE8, 0.20f, 8f, 2f, 5)
        ui.drawRoundedRect(addX, buttonY, addW, 56f, 28f, addBg)
        if (formBusy) {
            drawSpinner(addX + 42f, buttonY + 28f, WHITE)
            ui.drawText(18, Lang.tr("accounts.checking"), addX + 58f, buttonY + 28f, WHITE)
        } else {
            ui.drawTextCentered(18, Lang.tr("accounts.button.add"), addX + addW / 2f, buttonY + 28f, WHITE)
        }
        hit(addX, buttonY, addW, 56f) { if (!formBusy) submitForm() }
    }

    private fun drawMicrosoftWait(contentX: Float, contentRight: Float) {
        val cx = (contentX + contentRight) / 2f
        ui.drawText(26, Lang.tr("accounts.ms.title"), contentX, PANEL_Y + 186f, INK)

        val error = msError
        val code = msDeviceCode
        if (error != null) {
            ui.drawCircle(cx, PANEL_Y + 340f, 38f, 0xFFFDECEA.toInt())
            ui.drawIcon(42, ICON_WARN, cx, PANEL_Y + 340f, ERR_COLOR)
            ui.drawTextCentered(21, error, cx, PANEL_Y + 410f, ERR_COLOR)
            ui.drawTextCentered(16, Lang.tr("accounts.ms.retry_hint"), cx, PANEL_Y + 444f, MUTED)
        } else if (code == null) {
            drawSpinner(cx, PANEL_Y + 380f, ACCENT, 10f)
            ui.drawTextCentered(20, Lang.tr("accounts.ms.requesting"), cx, PANEL_Y + 430f, INK2)
        } else {
            ui.drawTextCentered(19, Lang.tr("accounts.ms.open_browser"), cx, PANEL_Y + 300f, MUTED)
            ui.drawTextCentered(24, "microsoft.com/link", cx, PANEL_Y + 336f, ACCENT_DEEP)
            ui.drawTextCentered(17, Lang.tr("accounts.ms.enter_code"), cx, PANEL_Y + 376f, MUTED)

            val codeW = max(360f, ui.textWidth(46, code.userCode, 4f) + 80f)
            val codeX = cx - codeW / 2f
            val codeY = PANEL_Y + 404f
            ui.drawRoundedRect(codeX, codeY, codeW, 96f, 26f, SURFACE)
            ui.drawRoundedOutline(codeX, codeY, codeW, 96f, 26f, 0x386C8AF7, 1f)
            ui.drawTextCentered(46, code.userCode, cx, codeY + 48f, INK, 4f)

            val copyLabel = Lang.tr("accounts.button.copy_code")
            val copyW = 16f + 21f + 7f + ui.textWidth(16, copyLabel) + 18f
            val copyX = cx - copyW / 2f
            val copyY = codeY + 116f
            val copyHover = hovered(copyX, copyY, copyW, 44f)
            ui.drawRoundedRect(copyX, copyY, copyW, 44f, 22f, if (copyHover) ACCENT_DEEP else ACCENT)
            ui.drawIcon(21, ICON_COPY, copyX + 16f + 10.5f, copyY + 22f, WHITE)
            ui.drawText(16, copyLabel, copyX + 16f + 21f + 7f, copyY + 22f, WHITE)
            hit(copyX, copyY, copyW, 44f) {
                setClipboardString(code.userCode)
                showToast(Lang.tr("accounts.ms.copied"), false)
            }

            drawSpinner(cx - 78f, codeY + 202f, ACCENT)
            ui.drawText(17, Lang.tr("accounts.ms.waiting"), cx - 60f, codeY + 202f, MUTED)
        }

        val buttonY = PANEL_Y + PANEL_H - 24f - 56f
        val cancelW = 150f
        val cancelHover = hovered(contentX, buttonY, cancelW, 56f)
        ui.drawRoundedRect(contentX, buttonY, cancelW, 56f, 28f, if (cancelHover) 0xFFE7EEFF.toInt() else 0x99FFFFFF.toInt())
        ui.drawRoundedOutline(contentX, buttonY, cancelW, 56f, 28f, if (cancelHover) 0x806C8AF6.toInt() else 0xFFD5DEEE.toInt(), 1f)
        ui.drawTextCentered(18, Lang.tr("accounts.button.cancel"), contentX + cancelW / 2f, buttonY + 28f, INK2)
        hit(contentX, buttonY, cancelW, 56f) { cancelMicrosoftFlow() }

        if (error != null) {
            val retryX = contentX + cancelW + 14f
            val retryW = 190f
            val retryHover = hovered(retryX, buttonY, retryW, 56f)
            ui.drawRoundedRect(retryX, buttonY, retryW, 56f, 28f, if (retryHover) ACCENT_DEEP else ACCENT)
            ui.drawTextCentered(18, Lang.tr("accounts.button.retry"), retryX + retryW / 2f, buttonY + 28f, WHITE)
            hit(retryX, buttonY, retryW, 56f) { startMicrosoftFlow() }
        }
    }

    private fun drawToast() {
        val text = toastText ?: return
        val total = (toastUntil - toastStart).coerceAtLeast(1L).toFloat()
        val elapsed = (nowMs - toastStart).toFloat() / total
        val fadeIn = (elapsed / 0.12f).coerceIn(0f, 1f)
        val fadeOut = ((1f - elapsed) / 0.2f).coerceIn(0f, 1f)
        val alpha = min(fadeIn, fadeOut)
        if (alpha <= 0.01f) return
        val color = if (toastError) ERR_COLOR else OK_COLOR
        val textW = ui.textWidth(17, text)
        val pillW = 16f + 18f + 8f + textW + 20f
        val pillH = 42f
        val px = 960f - pillW / 2f
        val py = 972f
        ui.drawSoftShadow(px, py, pillW, pillH, 21f, 0x2C447A, 0.12f * alpha, 6f, 2f, 4)
        ui.drawRoundedRect(px, py, pillW, pillH, 21f, scaleAlpha(0xFFF8FBFF.toInt(), alpha))
        ui.drawRoundedOutline(px, py, pillW, pillH, 21f, scaleAlpha(color, alpha * 0.5f), 1f)
        ui.drawIcon(18, if (toastError) ICON_WARN else ICON_CHECK, px + 25f, py + 21f, scaleAlpha(color, alpha))
        ui.drawText(17, text, px + 42f, py + 21f, scaleAlpha(INK, alpha))
    }

    private fun drawHeadTexture(tex: ResourceLocation, x: Float, y: Float, size: Float) {
        GlStateManager.enableTexture2D()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GlStateManager.color(1f, 1f, 1f, 1f)
        mc.renderEngine.bindTexture(tex)
        val tess = Tessellator.getInstance()
        val wr = tess.worldRenderer
        wr.begin(7, DefaultVertexFormats.POSITION_TEX)
        wr.pos(x.toDouble(), (y + size).toDouble(), 0.0).tex(0.0, 1.0).endVertex()
        wr.pos((x + size).toDouble(), (y + size).toDouble(), 0.0).tex(1.0, 1.0).endVertex()
        wr.pos((x + size).toDouble(), y.toDouble(), 0.0).tex(1.0, 0.0).endVertex()
        wr.pos(x.toDouble(), y.toDouble(), 0.0).tex(0.0, 0.0).endVertex()
        tess.draw()
        GlStateManager.color(1f, 1f, 1f, 1f)
    }

    private fun drawSpinner(cx: Float, cy: Float, color: Int, radius: Float = 7f) {
        val phase = ((nowMs % 900L) / 900f * 8f).toInt()
        for (i in 0 until 8) {
            val angle = Math.toRadians((i * 45).toDouble())
            val px = cx + (kotlin.math.cos(angle) * radius).toFloat()
            val py = cy + (kotlin.math.sin(angle) * radius).toFloat()
            val active = (i - phase + 8) % 8
            val alpha = 1f - active / 8f
            ui.drawCircle(px, py, 2.2f, scaleAlpha(color, alpha))
        }
    }

    private fun fitTextTail(baseSize: Int, text: String, maxWidth: Float): String {
        if (text.isEmpty() || maxWidth <= 0f) return ""
        if (ui.textWidth(baseSize, text) <= maxWidth) return text
        var start = 0
        while (start < text.length && ui.textWidth(baseSize, text.substring(start)) > maxWidth) {
            start++
        }
        return if (start == 0) text else "…" + text.substring(start + 1)
    }

    private fun blinkOn(): Boolean = (nowMs % 1000L) < 530L

    private fun easeOutCubic(t: Float): Float {
        val k = t.coerceIn(0f, 1f)
        val inv = 1f - k
        return 1f - inv * inv * inv
    }

    private fun hovered(x: Float, y: Float, w: Float, h: Float): Boolean {
        return mouseVX >= x && mouseVX <= x + w && mouseVY >= y && mouseVY <= y + h
    }

    private fun hit(x: Float, y: Float, w: Float, h: Float, action: () -> Unit) {
        hits.add(Hit(x, y, w, h, action))
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        if (mouseButton != 0) return
        val sr = ScaledResolution(mc)
        ui.update(sr)
        mouseVX = ui.toVirtualX(mouseX.toFloat())
        mouseVY = ui.toVirtualY(mouseY.toFloat())
        for (i in hits.indices.reversed()) {
            val h = hits[i]
            if (h.contains(mouseVX, mouseVY)) {
                playClick()
                h.action()
                return
            }
        }
        if (searchFocused) searchFocused = false
        if (fieldFocused) fieldFocused = false
        super.mouseClicked(mouseX, mouseY, mouseButton)
    }

    override fun keyTyped(typedChar: Char, keyCode: Int) {
        when (mode) {
            Mode.LIST -> {
                if (searchFocused) {
                    when (searchBuffer.handleKey(typedChar, keyCode)) {
                        FlatTextBuffer.Result.ESCAPE -> searchFocused = false
                        FlatTextBuffer.Result.ENTER -> searchFocused = false
                        FlatTextBuffer.Result.CONSUMED -> {
                            scroll = 0f
                            scrollTarget = 0f
                        }
                        FlatTextBuffer.Result.NOT_HANDLED -> {}
                    }
                    return
                }
                if (keyCode == Keyboard.KEY_ESCAPE) {
                    goBack()
                    return
                }
                super.keyTyped(typedChar, keyCode)
            }
            Mode.FORM -> {
                if (formBusy) {
                    if (keyCode == Keyboard.KEY_ESCAPE) cancelForm()
                    return
                }
                when (fieldBuffer.handleKey(typedChar, keyCode)) {
                    FlatTextBuffer.Result.ESCAPE -> cancelForm()
                    FlatTextBuffer.Result.ENTER -> submitForm()
                    else -> {}
                }
            }
            Mode.MICROSOFT_WAIT -> {
                if (keyCode == Keyboard.KEY_ESCAPE) cancelMicrosoftFlow()
            }
        }
    }

    override fun handleMouseInput() {
        super.handleMouseInput()
        val wheel = Mouse.getEventDWheel()
        if (wheel != 0 && mode == Mode.LIST) {
            scrollTarget = (scrollTarget - wheel / 120f * 72f).coerceIn(0f, maxScroll)
        }
    }

    private fun goBack() {
        when (mode) {
            Mode.LIST -> mc.displayGuiScreen(parent ?: MainMenu())
            Mode.FORM -> cancelForm()
            Mode.MICROSOFT_WAIT -> cancelMicrosoftFlow()
        }
    }

    private fun startAdd(type: AccountType) {
        if (type == AccountType.Microsoft) {
            startMicrosoftFlow()
            return
        }
        mode = Mode.FORM
        formType = type
        formText = ""
        formError = null
        formBusy = false
        showToken = false
        fieldFocused = true
        searchFocused = false
        fieldBuffer.setCaret(0)
    }

    private fun cancelForm() {
        formGeneration++
        formBusy = false
        formError = null
        fieldFocused = false
        mode = Mode.LIST
    }

    private fun submitForm() {
        if (formBusy) return
        formError = null
        when (formType) {
            AccountType.Cracked -> {
                val name = formText.trim()
                if (!CrackedAccount.USERNAME_REGEX.matches(name)) {
                    formError = Lang.tr("accounts.error.username")
                    return
                }
                val account = CrackedAccount(name)
                if (!account.fetchInfo()) {
                    formError = account.lastError ?: Lang.tr("accounts.error.create_failed")
                    return
                }
                addAccount(account)
            }
            AccountType.Session, AccountType.TheAltening -> {
                val token = formText.trim()
                if (token.isBlank()) {
                    formError = Lang.tr(if (formType == AccountType.Session) "accounts.error.need_session_token" else "accounts.error.need_altening_token")
                    return
                }
                val account: Account<*> = if (formType == AccountType.Session) {
                    SessionAccount(token)
                } else {
                    TheAlteningAccount(token)
                }
                formBusy = true
                val gen = ++formGeneration
                AccountExecutor.execute {
                    val ok = account.fetchInfo()
                    mc.addScheduledTask {
                        if (gen != formGeneration) return@addScheduledTask
                        formBusy = false
                        if (ok) {
                            addAccount(account)
                        } else {
                            formError = account.lastError ?: Lang.tr("accounts.error.verify_failed")
                        }
                    }
                }
            }
            else -> Unit
        }
    }

    private fun addAccount(account: Account<*>) {
        if (AccountManager.exists(account)) {
            formError = Lang.tr("accounts.error.exists")
            formBusy = false
            return
        }
        AccountManager.add(account)
        account.cache.loadHead(account.type != AccountType.Cracked)
        val name = account.displayName
        formText = ""
        formError = null
        formBusy = false
        fieldFocused = false
        mode = Mode.LIST
        showToast(Lang.tr("accounts.toast.added", name), false)
    }

    private fun startMicrosoftFlow() {
        mode = Mode.MICROSOFT_WAIT
        msDeviceCode = null
        msError = null
        msGenerating = true
        val gen = ++msGeneration
        AccountExecutor.execute {
            try {
                val code = MicrosoftLogin.requestDeviceCode()
                mc.addScheduledTask {
                    if (gen != msGeneration) return@addScheduledTask
                    msDeviceCode = code
                    msGenerating = false
                }
                val data = MicrosoftLogin.pollDeviceLogin(code) { gen != msGeneration }
                if (data == null) return@execute
                mc.addScheduledTask {
                    if (gen != msGeneration) return@addScheduledTask
                    finishMicrosoftAdd(data)
                }
            } catch (e: Exception) {
                mc.addScheduledTask {
                    if (gen != msGeneration) return@addScheduledTask
                    msGenerating = false
                    msError = e.message ?: Lang.tr("accounts.ms.failed")
                }
            }
        }
    }

    private fun finishMicrosoftAdd(data: MicrosoftLogin.LoginData) {
        val account = MicrosoftAccount(data.newRefreshToken)
        account.applyData(data)
        if (AccountManager.exists(account)) {
            msError = Lang.tr("accounts.error.exists")
            return
        }
        AccountManager.add(account)
        account.cache.loadHead(true)
        val ok = Account.applySession(data.username, data.uuid, data.mcToken, "mojang")
        if (ok) {
            AccountManager.setCurrent(account)
            showToast(Lang.tr("accounts.toast.added_and_signed_in", account.displayName), false)
            Notification.success(Lang.tr("accounts.notify.title"), Lang.tr("accounts.notify.switched", account.displayName))
        } else {
            showToast(Lang.tr("accounts.toast.added_switch_failed", account.displayName), true)
        }
        msDeviceCode = null
        msError = null
        mode = Mode.LIST
    }

    private fun cancelMicrosoftFlow(updateMode: Boolean = true) {
        msGeneration++
        msDeviceCode = null
        msError = null
        msGenerating = false
        if (updateMode) mode = Mode.LIST
    }

    private fun startLogin(account: Account<*>) {
        if (busyAccount != null) return
        if (AccountManager.current === account) return
        busyAccount = account
        val gen = ++loginGeneration
        AccountExecutor.execute {
            var ok = false
            var error: String? = null
            try {
                if (account.fetchInfo()) {
                    ok = account.login()
                    if (!ok) error = account.lastError ?: Lang.tr("accounts.toast.login_failed")
                } else {
                    error = account.lastError ?: Lang.tr("accounts.error.verify_failed")
                }
            } catch (e: Exception) {
                error = e.message ?: Lang.tr("accounts.toast.login_failed")
            }
            mc.addScheduledTask {
                if (gen != loginGeneration) return@addScheduledTask
                busyAccount = null
                if (ok) {
                    AccountManager.setCurrent(account)
                    val text = if (MinecraftWrapper.isInWorld) {
                        Lang.tr("accounts.toast.switched_reconnect", account.displayName)
                    } else {
                        Lang.tr("accounts.toast.switched", account.displayName)
                    }
                    showToast(text, false)
                    Notification.success(Lang.tr("accounts.notify.title"), Lang.tr("accounts.notify.switched", account.displayName))
                } else {
                    account.lastError = error ?: Lang.tr("accounts.toast.login_failed")
                    account.verified = false
                    showToast(error ?: Lang.tr("accounts.toast.login_failed"), true)
                    Notification.error(Lang.tr("accounts.notify.title"), error ?: Lang.tr("accounts.toast.login_failed"))
                }
            }
        }
    }

    private fun onDeleteClick(account: Account<*>) {
        if (busyAccount != null) return
        if (AccountManager.current === account) {
            confirmDelete = null
            showToast(Lang.tr("accounts.toast.cannot_delete_current"), true)
            return
        }
        if (confirmDelete === account && nowMs <= confirmUntil) {
            confirmDelete = null
            val name = account.displayName
            if (AccountManager.remove(account)) {
                showToast(Lang.tr("accounts.toast.deleted", name), false)
            }
        } else {
            confirmDelete = account
            confirmUntil = nowMs + 3000L
        }
    }

    companion object {
        private const val PANEL_X = 370f
        private const val PANEL_Y = 118f
        private const val PANEL_W = 1180f
        private const val PANEL_H = 820f
        private const val ROW_H = 88f
        private const val ROW_GAP = 12f

        private const val ACCENT = 0xFF6B8AF6.toInt()
        private const val ACCENT_DEEP = 0xFF4F6FE8.toInt()
        private const val INK = 0xFF34425F.toInt()
        private const val INK2 = 0xFF4C5E86.toInt()
        private const val MUTED = 0xFF8A97B3.toInt()
        private const val SURFACE = 0xFFEEF3FB.toInt()
        private const val PANEL_BG = 0xE6F8FBFF.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val OK_COLOR = 0xFF3A9D7C.toInt()
        private const val WARN_COLOR = 0xFFC98A3A.toInt()
        private const val ERR_COLOR = 0xFFD4695D.toInt()

        private const val ICON_BACK = "\uE5C4"
        private const val ICON_SEARCH = "\uE8B6"
        private const val ICON_SORT = "\uE164"
        private const val ICON_CHEVRON = "\uE5C5"
        private const val ICON_CHECK = "\uE5CA"
        private const val ICON_LOGIN = "\uE85C"
        private const val ICON_TRASH = "\uE872"
        private const val ICON_WARN = "\uE002"
        private const val ICON_PERSON = "\uE7FD"
        private const val ICON_ACCOUNT = "\uF20B"
        private const val ICON_ADD = "\uE145"
        private const val ICON_KEY = "\uE192"
        private const val ICON_LOCK = "\uE897"
        private const val ICON_EYE = "\uE8F4"
        private const val ICON_EYE_OFF = "\uE8F5"
        private const val ICON_COPY = "\uE14D"
    }
}
