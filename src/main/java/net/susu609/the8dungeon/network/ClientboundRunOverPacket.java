package net.susu609.the8dungeon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.susu609.the8dungeon.client.gui.RunOverClientHandler;
import net.susu609.the8dungeon.dungeon.DungeonView;
import net.susu609.the8dungeon.dungeon.RoomState;
import net.susu609.the8dungeon.relic.RelicItem;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * Summary of a finished run. Runes are not included: the client already has its own list.
 */
public record ClientboundRunOverPacket(
        Component cause, int floor, int cleared,
        int total,
        boolean won, int ticks, int kills,
        List<ItemStack> relics) {

    /**
     * A lost run.
     */
    public ClientboundRunOverPacket(
            Component cause, int floor,
            int cleared, int total) {
        this(cause, floor, cleared, total,
                false, 0, 0, List.of());
    }

    public ClientboundRunOverPacket(FriendlyByteBuf buf) {
        this(buf.readComponent(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readVarInt(),
                buf.readVarInt(), buf.readList(
                        FriendlyByteBuf::readItem));
    }

    /**
     * The Relics are those the player still
     * carries. The start room is cleared
     * from the beginning, so it is left out
     * of both counts.
     */
    public static ClientboundRunOverPacket of(
            DungeonView view, Player player) {
        int start = view.layout().start().id();
        int cleared = (int) view.layout().rooms().stream()
                .filter(r -> r.id() != start && view.data().state(r.id()) == RoomState.CLEARED).count();
        return new ClientboundRunOverPacket(view.data().runOverCause(),
                view.data().floor(),
                cleared,
                view.layout().rooms().size() -
                        1, view.data().won(),
                view.data().runTicks(),
                view.data().kills(),
                relicsOf(player));
    }

    private static List<ItemStack> relicsOf(
            Player player) {
        Inventory inventory =
                player.getInventory();
        return IntStream.range(0,
                        inventory.getContainerSize())
                .mapToObj(inventory::getItem)
                .filter(stack -> stack.getItem() instanceof RelicItem)
                .map(ItemStack::copy).toList();
    }

    public static void encode(ClientboundRunOverPacket packet, FriendlyByteBuf buf) {
        buf.writeComponent(packet.cause());
        buf.writeVarInt(packet.floor());
        buf.writeVarInt(packet.cleared());
        buf.writeVarInt(packet.total());
        buf.writeBoolean(packet.won());
        buf.writeVarInt(packet.ticks());
        buf.writeVarInt(packet.kills());
        buf.writeCollection(packet.relics(),
                FriendlyByteBuf::writeItem);
    }

    public static void handle(ClientboundRunOverPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        if (ctx.getDirection() == NetworkDirection.PLAY_TO_CLIENT)
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> RunOverClientHandler.open(packet)));
        ctx.setPacketHandled(true);
    }
}
