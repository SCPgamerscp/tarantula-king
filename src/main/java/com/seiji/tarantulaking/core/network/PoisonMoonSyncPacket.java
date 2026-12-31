package com.seiji.tarantulaking.core.network;

import com.seiji.tarantulaking.client.PoisonMoonClientHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class PoisonMoonSyncPacket {
    private final boolean poisonMoonActive;
    private final int bossEntityId;

    public PoisonMoonSyncPacket(boolean poisonMoonActive, int bossEntityId) {
        this.poisonMoonActive = poisonMoonActive;
        this.bossEntityId = bossEntityId;
    }

    public static void encode(PoisonMoonSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.poisonMoonActive);
        buf.writeInt(msg.bossEntityId);
    }

    public static PoisonMoonSyncPacket decode(FriendlyByteBuf buf) {
        return new PoisonMoonSyncPacket(buf.readBoolean(), buf.readInt());
    }

    public static void handle(PoisonMoonSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        PoisonMoonClientHandler.updateState(msg.poisonMoonActive, msg.bossEntityId))
        );
        ctx.get().setPacketHandled(true);
    }
}
