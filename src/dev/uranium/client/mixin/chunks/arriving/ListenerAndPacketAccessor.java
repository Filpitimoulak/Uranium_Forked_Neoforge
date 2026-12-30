package dev.uranium.client.mixin.chunks.arriving;

import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.network.PacketProcessor$ListenerAndPacket")
public interface ListenerAndPacketAccessor {
   @Accessor("packet")
   Packet<?> uranium$packet();
}
