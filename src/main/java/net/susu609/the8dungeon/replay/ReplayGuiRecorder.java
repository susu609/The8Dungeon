package net.susu609.the8dungeon.replay;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.network.ClientboundReplayGuiPacket.Gui;
import net.susu609.the8dungeon.network.ClientboundReplayGuiPacket.Kind;

import java.util.List;

/**
 * While Replay Mod records, notes what this
 * player carries and which screen is open.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        value = Dist.CLIENT)
public final class ReplayGuiRecorder {
    private static Object recording;
    private static ReplayGuiLog log;

    private ReplayGuiRecorder() {
    }

    @SubscribeEvent
    public static void onClientTick(
            TickEvent.ClientTickEvent event) {
        if (event.phase !=
                TickEvent.Phase.END ||
                !ReplayView.isInstalled())
            return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null ||
                mc.isPaused() ||
                ReplayView.isActive()) return;
        if (!findRecording()) return;
        log.update(mc.player.getInventory(),
                open(mc.screen));
    }

    /**
     * False while nothing is recorded. A new
     * recording starts a new log.
     */
    private static boolean findRecording() {
        Object now =
                ReplayModBridge.recording();
        if (now != recording) log =
                new ReplayGuiLog(
                        ReplayModBridge::record);
        recording = now;
        return now != null;
    }

    private static Gui open(Screen screen) {
        if (screen == null) return Gui.CLOSED;
        if (!(screen instanceof AbstractContainerScreen<?> container))
            return new Gui(Kind.SCREEN,
                    screen.getClass()
                            .getSimpleName(),
                    screen.getTitle(),
                    List.of(), ItemStack.EMPTY);
        ItemStack carried = container.getMenu()
                .getCarried();
        // Survival and creative inventory:
        // their menus have no type.
        if (screen instanceof EffectRenderingInventoryScreen)
            return new Gui(Kind.INVENTORY, "",
                    screen.getTitle(),
                    List.of(), carried);
        return new Gui(Kind.MENU,
                String.valueOf(
                        ForgeRegistries.MENU_TYPES.getKey(
                                container.getMenu()
                                        .getType())),
                screen.getTitle(),
                container.getMenu().slots.stream()
                        .map(Slot::getItem)
                        .toList(), carried);
    }
}
