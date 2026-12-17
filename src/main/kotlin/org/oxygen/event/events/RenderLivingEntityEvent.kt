package org.oxygen.event.events

import org.oxygen.event.Event
import net.minecraft.entity.EntityLivingBase

class RenderLivingEntityEvent : Event {
    val type: Type
    val entity: EntityLivingBase
    var limbSwing: Float = 0f
    var limbSwingAmount: Float = 0f
    var ageInTicks: Float = 0f
    var rotationYawHead: Float = 0f
    var rotationPitch: Float = 0f
    var rotationChest: Float = 0f
    var offset: Float = 0f

    constructor(
        entity: EntityLivingBase,
        type: Type,
        limbSwing: Float,
        limbSwingAmount: Float,
        ageInTicks: Float,
        rotationYawHead: Float,
        rotationPitch: Float,
        chestRot: Float,
        offset: Float
    ) {
        this.entity = entity
        this.type = type
        this.limbSwing = limbSwing
        this.limbSwingAmount = limbSwingAmount
        this.ageInTicks = ageInTicks
        this.rotationYawHead = rotationYawHead
        this.rotationPitch = rotationPitch
        this.rotationChest = chestRot
        this.offset = offset
    }

    constructor(entity: EntityLivingBase, type: Type) {
        this.entity = entity
        this.type = type
    }

    enum class Type {
        PRE, POST
    }
}
