package org.oxygen.injection.interfaces;

import net.minecraft.network.Packet;

public interface INetworkManager {
    void sendPacketNoEvent(Packet p);

}
