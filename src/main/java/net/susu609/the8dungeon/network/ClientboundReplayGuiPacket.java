package net.susu609.the8dungeon.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Written into recordings, never sent by a
 * server: what the recording player carries
 * and which
 * screen is open. Replay Mod drops the
 * vanilla packets about both.
 */
public record ClientboundReplayGuiPacket(
        int selected, List<ItemStack> inventory,
        Gui gui) {
    private static @Nullable ClientboundReplayGuiPacket
            snapshot;

    public ClientboundReplayGuiPacket(
            FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readList(
                        FriendlyByteBuf::readItem),
                new Gui(buf.readEnum(
                        Kind.class),
                        buf.readUtf(),
                        buf.readComponent(),
                        buf.readList(
                                FriendlyByteBuf::readItem),
                        buf.readItem()));
    }

    public static ClientboundReplayGuiPacket of(
            Inventory inventory, Gui gui) {
        List<ItemStack> items =
                new ArrayList<>();
        for (int i = 0;
             i < inventory.getContainerSize();
             i++)
            items.add(inventory.getItem(i));
        return new ClientboundReplayGuiPacket(
                inventory.selected, items, gui);
    }

    /**
     * The newest one of the replay; null in
     * recordings made before this packet.
     */
    public static @Nullable ClientboundReplayGuiPacket snapshot() {
        return snapshot;
    }

    public static void clear() {
        snapshot = null;
    }

    public static void encode(
            ClientboundReplayGuiPacket packet,
            FriendlyByteBuf buf) {
        buf.writeVarInt(packet.selected);
        buf.writeCollection(packet.inventory,
                FriendlyByteBuf::writeItem);
        buf.writeEnum(packet.gui.kind);
        buf.writeUtf(packet.gui.name);
        buf.writeComponent(packet.gui.title);
        buf.writeCollection(packet.gui.slots,
                FriendlyByteBuf::writeItem);
        buf.writeItem(packet.gui.carried);
    }

    public static void handle(
            ClientboundReplayGuiPacket packet,
            Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx =
                supplier.get();
        ctx.enqueueWork(
                () -> snapshot = packet);
        ctx.setPacketHandled(true);
    }

    public enum Kind {
        /**
         * No screen.
         */
        NONE,
        /**
         * The inventory of the player.
         */
        INVENTORY,
        /**
         * A container; its name is the id of
         * the menu type.
         */
        MENU,
        /**
         * Any other screen; its name is the
         * simple name of the class.
         */
        SCREEN
    }

    /**
     * @param slots items of every slot of a
     *              MENU, else empty
     */
    public record Gui(Kind kind, String name,
                      Component title,
                      List<ItemStack> slots,
                      ItemStack carried) {
        public static final Gui CLOSED =
                new Gui(Kind.NONE, "",
                        CommonComponents.EMPTY,
                        List.of(),
                        ItemStack.EMPTY);
    }
}
