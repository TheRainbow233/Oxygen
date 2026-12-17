package org.oxygen.event.events

import org.oxygen.event.Event
import net.minecraft.client.gui.ScaledResolution

class Render2DEvent(val sr: ScaledResolution, val partialTicks: Float) : Event()