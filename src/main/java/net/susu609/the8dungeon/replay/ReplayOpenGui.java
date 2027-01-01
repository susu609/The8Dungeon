package net.susu609.the8dungeon.replay;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import net.susu609.the8dungeon.client.gui.screens.ModInventoryScreen;
import net.susu609.the8dungeon.network.ClientboundReplayGuiPacket;
import net.susu609.the8dungeon.network.ClientboundReplayGuiPacket.Gui;
import net.susu609.the8dungeon.network.ClientboundReplayGuiPacket.Kind;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws the screen the recorded player had
 * open, or the inventory if none was. It is
 * the real screen
 * class, filled with the recorded items, but
 * it is never opened: nothing in it can be
 * clicked.
 */
final class ReplayOpenGui {
    /**
     * Small windows shrink the screen, but
     * not below this.
     */
    private static final float MIN_SCALE =
            0.25F;
    private static final int WIDEST = 264;
            // shop: goods and sell box
    private static final int HIGHEST = 212;
            // end of a run

    /**
     * Screens of this mod that the replay
     * wanted to open, by simple class name.
     */
    private static final Map<String, Screen>
            BLOCKED = new HashMap<>();

    private static @Nullable ClientboundReplayGuiPacket
            shown;
    private static @Nullable LocalPlayer owner;
    private static Screen screen;

    private ReplayOpenGui() {
    }

    static void keep(Screen blocked) {
        BLOCKED.put(blocked.getClass()
                .getSimpleName(), blocked);
        shown = null;
    }

    static void clear() {
        BLOCKED.clear();
        shown = null;
        owner = null;
        screen = null;
    }

    /**
     * What is open, in words.
     */
    static Component caption() {
        ClientboundReplayGuiPacket now =
                ClientboundReplayGuiPacket.snapshot();
        String key =
                "screen.susu609.replay.player.";
        if (now == null)
            return Component.translatable(
                    key + "old");
        if (now.gui().kind() == Kind.NONE)
            return Component.translatable(
                    key + "closed");
        return Component.translatable(
                key + "open",
                now.gui().title());
    }

    static void render(GuiGraphics g,
                       Player player, int x,
                       int y, int w, int h,
                       int mouseX, int mouseY,
                       float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        ClientboundReplayGuiPacket now =
                ClientboundReplayGuiPacket.snapshot();
        if (screen == null || now != shown ||
                owner != mc.player) {
            shown = now;
            owner = mc.player;
            screen = create(mc, player,
                    now == null ? Gui.CLOSED :
                            now.gui());
        }
        fillInventory(mc.player, player,
                now);   // each time: Replay
        // Mod changes the hands
        int tall =
                screen instanceof AbstractContainerScreen<?> container ?
                        container.getYSize() +
                                2 : HIGHEST;
        float scale = Mth.clamp(
                Math.min(w / (float) WIDEST,
                        h / (float) tall),
                MIN_SCALE, 1);
        int width = Math.round(w / scale),
                height = Math.round(h / scale);
        if (screen.width != width ||
                screen.height != height)
            screen.init(mc, width, height);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        screen.render(g,
                (int) ((mouseX - x) / scale),
                (int) ((mouseY - y) / scale),
                partialTick);
        g.pose().popPose();
    }

    /**
     * The screens read the items of the
     * viewer, who has none of their own.
     */
    private static void fillInventory(
            LocalPlayer viewer, Player player,
            @Nullable ClientboundReplayGuiPacket now) {
        var inventory = viewer.getInventory();
        List<ItemStack> items = now == null ?
                player.getInventory().items :
                now.inventory();
        for (int i = 0; i <
                Math.min(items.size(),
                        inventory.getContainerSize());
             i++)
            inventory.setItem(i,
                    items.get(i).copy());
        if (now != null)
            inventory.selected = now.selected();
    }

    private static Screen create(Minecraft mc,
                                 Player player,
                                 Gui gui) {
        Screen found = switch (gui.kind()) {
            case MENU -> container(mc, gui);
            case SCREEN ->
                    BLOCKED.get(gui.name());
            default -> null;
        };
        if (found == null) found =
                ModInventoryScreen.ofReplay(
                        mc.player, player);
        if (found instanceof AbstractContainerScreen<?> container)
            fillMenu(container.getMenu(), gui);
        found.width =
                0;   // so that it is laid
        // out for the place it is drawn at
        return found;
    }

    private static void fillMenu(
            AbstractContainerMenu menu,
            Gui gui) {
        for (int i = 0; i <
                Math.min(menu.slots.size(),
                        gui.slots().size());
             i++)
            menu.getSlot(i)
                    .set(gui.slots().get(i)
                            .copy());
        menu.setCarried(gui.carried().copy());
    }

    /**
     * Menus of mods need data of their own,
     * so only the screen that the replay
     * made will do.
     */
    private static @Nullable Screen container(
            Minecraft mc, Gui gui) {
        ResourceLocation id =
                ResourceLocation.tryParse(
                        gui.name());
        MenuType<?> type = id == null ? null :
                ForgeRegistries.MENU_TYPES.getValue(
                        id);
        if (type == null) return null;
        for (Screen blocked : BLOCKED.values())
            if (blocked instanceof AbstractContainerScreen<?> container &&
                    container.getMenu()
                            .getType() == type)
                return blocked;
        return id.getNamespace()
                .equals(ResourceLocation.DEFAULT_NAMESPACE) ?
                vanilla(mc, type, gui.title()) :
                null;
    }

    private static <T extends AbstractContainerMenu> @Nullable Screen vanilla(
            Minecraft mc, MenuType<T> type,
            Component title) {
        return MenuScreens.getScreenFactory(
                        type, mc, 0, title)
                .map(factory -> create(mc, type,
                        title, factory))
                .orElse(null);
    }

    private static <T extends AbstractContainerMenu> Screen create(
            Minecraft mc, MenuType<T> type,
            Component title,
            MenuScreens.ScreenConstructor<T,
                    ?> factory) {
        return factory.create(type.create(0,
                        mc.player.getInventory()),
                mc.player.getInventory(),
                title);
    }
}
