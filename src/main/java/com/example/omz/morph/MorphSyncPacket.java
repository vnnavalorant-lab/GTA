package com.example.omz.morph;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/** Servidor -> cliente: "o jogador X esta (ou deixou de estar) transformado em Y". Id vazio = sem morph. */
public record MorphSyncPacket(UUID player, String morph) {
    public static void encode(MorphSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeUUID(msg.player);
        buf.writeUtf(msg.morph, 32);
    }

    public static MorphSyncPacket decode(FriendlyByteBuf buf) {
        return new MorphSyncPacket(buf.readUUID(), buf.readUtf(32));
    }

    public static void handle(MorphSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> MorphManager.setClient(msg.player, msg.morph));
        ctx.get().setPacketHandled(true);
    }
}
