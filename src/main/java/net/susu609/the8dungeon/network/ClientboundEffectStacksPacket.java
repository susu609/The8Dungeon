package net.susu609.the8dungeon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.effect.MobEffect;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.registries.ForgeRegistries;
import net.susu609.the8dungeon.client.effect.ClientEffectStacks;

import java.util.function.Supplier;

/**
 * Server -> client: stack count of one
 * StackingMobEffect on one entity (0 =
 * removed).
 */
public record ClientboundEffectStacksPacket(
        int entityId, MobEffect effect,
        int stacks) {

    public ClientboundEffectStacksPacket(
            FriendlyByteBuf buf) {
        this(buf.readVarInt(),
                buf.readRegistryId(),
                buf.readVarInt());
    }

    public static void encode(
            ClientboundEffectStacksPacket p,
            FriendlyByteBuf buf) {
        buf.writeVarInt(p.entityId);
        buf.writeRegistryId(
                ForgeRegistries.MOB_EFFECTS,
                p.effect);
        buf.writeVarInt(p.stacks);
    }

    public static void handle(
            ClientboundEffectStacksPacket p,
            Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx =
                supplier.get();
        ctx.enqueueWork(
                () -> ClientEffectStacks.set(
                        p.entityId, p.effect,
                        p.stacks));
        ctx.setPacketHandled(true);
    }
}
