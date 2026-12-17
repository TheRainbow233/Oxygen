package org.oxygen.utils

import net.minecraft.client.Minecraft
import net.minecraft.util.ChatComponentText

object Message {
    fun tellPlayer(title: String, vararg text: String) {
        val player = MinecraftWrapper.player
        if (text.size > 1) {
            for (s in text) {
                if (player != null) {
                    player.addChatComponentMessage(
                        ChatComponentText("\u00a7a\u00a7l[$title] \u00a7e$s")
                    )
                } else {
                    println("[$title] $s")
                }
            }
        } else {
            if (player != null) {
                player.addChatComponentMessage(
                    ChatComponentText("\u00a7a\u00a7l[" + title + "] " + "\u00a7e" + text[0])
                )
            } else {
                println("[" + title + "] " + text[0])
            }
        }
    }
}
