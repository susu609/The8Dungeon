package net.susu609.the8dungeon.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.client.gui.screens.RunOverScreen;
import net.susu609.the8dungeon.network.ClientboundRunOverPacket;

@Mod.EventBusSubscriber(modid = Susu609Mod.MODID, value = Dist.CLIENT)
public final class RunOverClientHandler {

    private RunOverClientHandler() {
    }

    public static void open(ClientboundRunOverPacket packet) {
        // Respawn, login and dimension change resend the summary: keep the screen that is already open.
        if (Minecraft.getInstance().screen instanceof RunOverScreen) return;
        Minecraft.getInstance().setScreen(new RunOverScreen(packet));
    }

    /** The vanilla death packet arrives right after ours and would cover the screen with Respawn. */
    @SubscribeEvent
    public static void onOpen(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof DeathScreen && event.getCurrentScreen() instanceof RunOverScreen)
            event.setCanceled(true);
    }
}
