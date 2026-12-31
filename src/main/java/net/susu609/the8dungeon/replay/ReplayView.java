package net.susu609.the8dungeon.replay;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;

/**
 * Keeps the screens of this mod closed while a recording of Replay Mod is watched.
 * A replay repeats the packets that opened them, and Replay Mod only stops vanilla screens.
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID, value = Dist.CLIENT)
public final class ReplayView {
    private static final String MOD_PACKAGE = "net.susu609.the8dungeon.";

    private ReplayView() {
    }

    /** The camera of Replay Mod has a negative entity id, a real player never has. */
    public static boolean isActive() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.getId() < 0;
    }

    /** LOWEST: runs after InventoryScreenHook has swapped the screen. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onOpen(ScreenEvent.Opening event) {
        if (isActive() && isBlocked(event.getNewScreen())) event.setCanceled(true);
    }

    /** The title screen must still open when the replay is closed. */
    private static boolean isBlocked(Screen screen) {
        return !(screen instanceof TitleScreen)
                && screen.getClass().getName().startsWith(MOD_PACKAGE);
    }
}
