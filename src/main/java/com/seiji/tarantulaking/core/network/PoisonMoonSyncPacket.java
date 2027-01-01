package com.seiji.tarantulaking.core.network;

import com.seiji.tarantulaking.client.PoisonMoonClientHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class PoisonMoonSyncPacket {
    private final boolean active;
    private final int bossEntityId;
    private final BossDomainType domainType;

    public PoisonMoonSyncPacket(boolean active, int bossEntityId) {
        this(active, bossEntityId, BossDomainType.POISON_MOON);
    }

    public PoisonMoonSyncPacket(boolean active, int bossEntityId, BossDomainType domainType) {
        this.active = active;
        this.bossEntityId = bossEntityId;
        this.domainType = domainType;
    }

    public static void encode(PoisonMoonSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.active);
        buf.writeInt(msg.bossEntityId);
        buf.writeVarInt(msg.domainType.getId());
    }

    public static PoisonMoonSyncPacket decode(FriendlyByteBuf buf) {
        boolean active = buf.readBoolean();
        int bossId = buf.readInt();
        BossDomainType type = BossDomainType.byId(buf.readVarInt());
        return new PoisonMoonSyncPacket(active, bossId, type);
    }

    public static void handle(PoisonMoonSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        PoisonMoonClientHandler.updateState(msg.active, msg.bossEntityId, msg.domainType))
        );
        ctx.get().setPacketHandled(true);
    }
}
