package net.susu609.the8dungeon.client.gui;

import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;

/**
 * "[Right click] to interact" at the place of
 * the action bar. Messages of the game there,
 * such as "not enough gold", go first.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        value = Dist.CLIENT)
public final class InteractHint {
    private static final Component TEXT =
            Component.translatable(
                    "gui.susu609.interact");
    /**
     * Same height as the vanilla action bar.
     */
    private static final int BOTTOM = 72;
    /**
     * Vanilla shows a message for 3 seconds.
     */
    private static final int MESSAGE_MILLIS =
            3000;
    private static final int WHITE = 0xFFFFFF;
    private static long freeAt;

    private InteractHint() {
    }

    @SubscribeEvent
    public static void onSystemMessage(
            ClientChatReceivedEvent.System event) {
        if (event.isOverlay()) freeAt =
                Util.getMillis() +
                        MESSAGE_MILLIS;
    }

    static void draw(GuiGraphics graphics,
                     Font font) {
        if (Util.getMillis() < freeAt) return;
        graphics.drawCenteredString(font, TEXT,
                graphics.guiWidth() / 2,
                graphics.guiHeight() - BOTTOM,
                WHITE);
    }
}
