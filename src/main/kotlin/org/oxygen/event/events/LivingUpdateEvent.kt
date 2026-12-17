package org.oxygen.event.events

import org.oxygen.event.Event
import net.minecraft.entity.Entity

class LivingUpdateEvent(val entity: Entity) : Event()