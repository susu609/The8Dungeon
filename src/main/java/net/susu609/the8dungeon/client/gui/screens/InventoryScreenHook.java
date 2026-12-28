package net.susu609.the8dungeon.client.gui.screens;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;

/**
 * Opens ModInventoryScreen in place of the
 * vanilla
 * survival inventory. Creative keeps its own
 * screen:
 * the vanilla one switches to it by itself.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        value = Dist.CLIENT)
public final class InventoryScreenHook {
    private InventoryScreenHook() {
    }

    @SubscribeEvent
    public static void onOpen(
            ScreenEvent.Opening event) {
        Minecraft mc = Minecraft.getInstance();
        if (!(event.getNewScreen() instanceof InventoryScreen))
            return;
        if (mc.player == null ||
                mc.gameMode == null ||
                mc.gameMode.hasInfiniteItems())
            return;
        event.setNewScreen(
                new ModInventoryScreen(
                        mc.player));
    }
}
