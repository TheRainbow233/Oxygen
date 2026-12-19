package org.oxygen.module.modules.player

import org.oxygen.annotations.EventTarget
import org.oxygen.annotations.ModuleInfo
import org.oxygen.event.events.ClickMouseEvent
import org.oxygen.event.events.UpdateEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.module.setting.BooleanValue
import org.oxygen.module.setting.ModeValue
import org.oxygen.module.setting.NumberValue
import org.oxygen.utils.ChestStealerUtils
import org.oxygen.utils.InventoryActionLock
import org.oxygen.utils.other.ServerUtils
import net.minecraft.block.BlockChest
import net.minecraft.block.BlockEnderChest
import net.minecraft.client.gui.inventory.GuiChest
import net.minecraft.inventory.ContainerChest
import net.minecraft.network.play.client.C0DPacketCloseWindow
import net.minecraft.util.MovingObjectPosition

@ModuleInfo(name = "ChestStealer", category = Category.Player)
class ChestStealer : Module() {

    private val mode by setting(ModeValue("Mode", "GUI", arrayOf("GUI", "Silent")))
    private val delay by setting(NumberValue("Delay", 80.0, 0.0, 1000.0, 10.0))
    private val onlyNeeded by setting(BooleanValue("OnlyNeeded", true))

    val lootDelay: Double
        get() = delay

    val smartEnabled: Boolean
        get() = onlyNeeded

    private var suppressNextGui = false
    private var suppressAt = 0L
    private var silentContainer: ContainerChest? = null

    override fun onEnable() {
        suppressNextGui = false
        silentContainer = null
    }

    override fun onDisable() {
        closeSilent()
        InventoryActionLock.clearOwner(this)
    }

    private fun isSilentMode(): Boolean = mode.equals("Silent", true)

    @EventTarget
    fun onClick(event: ClickMouseEvent) {
        if (!isSilentMode() || event.button != 1) return
        val hit = mc.objectMouseOver ?: return
        if (hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return
        val block = mc.theWorld?.getBlockState(hit.blockPos)?.block ?: return
        if (block is BlockChest || block is BlockEnderChest) {
            suppressNextGui = true
            suppressAt = System.currentTimeMillis()
        }
    }

    @EventTarget
    private fun onUpdate(event: UpdateEvent) {
        displayName = mode
        if (ServerUtils.isServerLobby()) return
        val player = this.player ?: return

        if (isSilentMode()) {
            if (suppressNextGui && System.currentTimeMillis() - suppressAt > 2000L) {
                suppressNextGui = false
            }
            if (ChestAura.isLootingActive() && silentContainer == null) {
                suppressNextGui = false
                return
            }
            val existing = silentContainer
            if (existing != null) {
                if (!ChestStealerUtils.loot(existing, player) && ChestStealerUtils.shouldClose(existing)) {
                    closeSilent()
                }
                return
            }
            if (suppressNextGui) {
                if (mc.currentScreen is GuiChest) {
                    val container = player.openContainer
                    if (container is ContainerChest) {
                        silentContainer = container
                        suppressNextGui = false
                        mc.displayGuiScreen(null)
                    } else {
                        suppressNextGui = false
                    }
                }
            }
            return
        }

        closeSilent()
        if (ChestAura.isLootingActive()) return
        val container = player.openContainer
        if (container !is ContainerChest) return
        ChestStealerUtils.loot(container, player)
        if (ChestStealerUtils.shouldClose(container)) {
            player.closeScreen()
        }
    }

    private fun closeSilent() {
        val container = silentContainer
        val player = this.player
        if (container != null && player != null) {
            try {
                mc.netHandler.addToSendQueue(C0DPacketCloseWindow(container.windowId))
            } catch (_: Throwable) {
            }
            player.openContainer = player.inventoryContainer
        }
        silentContainer = null
        suppressNextGui = false
    }
}
