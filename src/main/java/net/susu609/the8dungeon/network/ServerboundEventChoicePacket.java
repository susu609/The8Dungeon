package net.susu609.the8dungeon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkEvent;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.world.level.block.entity.event.EventPropEntity;

import java.util.function.Supplier;

@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        bus = Mod.EventBusSubscriber.Bus.MOD
)
public record ServerboundEventChoicePacket(
        int entityId,
        String choiceId
) {

    public ServerboundEventChoicePacket(
            FriendlyByteBuf buf) {
        this(
                buf.readVarInt(),
                buf.readUtf(64)
        );
    }

    public static void encode(
            ServerboundEventChoicePacket packet,
            FriendlyByteBuf buf) {

        buf.writeVarInt(packet.entityId());
        buf.writeUtf(packet.choiceId(), 64);
    }

    public static void handle(
            ServerboundEventChoicePacket packet,
            Supplier<NetworkEvent.Context> supplier) {

        NetworkEvent.Context ctx =
                supplier.get();

        ctx.enqueueWork(() -> {

            ServerPlayer player =
                    ctx.getSender();

            if (player == null) return;

            Entity entity = player.serverLevel()
                    .getEntity(
                            packet.entityId());

            if (entity instanceof EventPropEntity event) {

                if (!player.hasLineOfSight(
                        event)) return;

                event.resolveChoice(
                        player,
                        packet.choiceId()
                );
            }
        });

        ctx.setPacketHandled(true);
    }

    @SubscribeEvent
    public static void registerMessage(
            FMLCommonSetupEvent event) {

        Susu609Mod.addNetworkMessage(
                ServerboundEventChoicePacket.class,
                ServerboundEventChoicePacket::encode,
                ServerboundEventChoicePacket::new,
                ServerboundEventChoicePacket::handle
        );
    }
}