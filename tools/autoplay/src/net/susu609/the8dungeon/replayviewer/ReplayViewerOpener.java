package net.susu609.the8dungeon.replayviewer;

import com.replaymod.replay.ReplayModReplay;
import com.replaymod.replay.gui.screen.GuiReplayViewer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Opens the replay list once the title screen is there: the title screen of the mod has no
 * button for it. Exists only in the replayViewer run.
 */
@Mod.EventBusSubscriber(modid = "susu609", value = Dist.CLIENT)
public final class ReplayViewerOpener {
    private static boolean opened;

    private ReplayViewerOpener() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (opened || event.phase != TickEvent.Phase.END || mc.getOverlay() != null
                || !(mc.screen instanceof TitleScreen)) return;
        opened = true;
        new GuiReplayViewer(ReplayModReplay.instance).display();
    }
}
