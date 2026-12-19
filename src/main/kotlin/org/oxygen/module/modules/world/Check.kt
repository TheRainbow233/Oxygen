package org.oxygen.module.modules.world

import org.oxygen.annotations.EventTarget
import org.oxygen.event.events.UpdateEvent
import org.oxygen.module.Category
import org.oxygen.module.Module
import org.oxygen.annotations.ModuleInfo
import org.oxygen.module.setting.BooleanValue

@ModuleInfo(name = "Check", category = Category.World)
class Check: Module() {

    companion object {
        @JvmStatic
        val serverLobby = BooleanValue("ServerLobby", false)
    }

    init {
        setting(serverLobby)
    }

    @EventTarget
    fun onEvent(event: UpdateEvent) {

    }
}