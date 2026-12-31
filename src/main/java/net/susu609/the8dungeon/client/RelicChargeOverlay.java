package net.susu609.the8dungeon.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterItemDecorationsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.relic.RelicCharge;
import net.susu609.the8dungeon.relic.RelicItem;

/** The vanilla cooldown overlay in green: covers the share of rooms a Relic still misses. */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RelicChargeOverlay {
    private static final int COLOR = 0x9646DC50;
    private static final int SLOT = 16;

    private RelicChargeOverlay() {
    }

    @SubscribeEvent
    public static void onRegisterDecorations(RegisterItemDecorationsEvent event) {
        for (RelicItem relic : RelicItem.all())
            if (relic.rooms() > 0) event.register(relic, RelicChargeOverlay::render);
    }

    private static boolean render(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        int left = RelicCharge.roomsLeft(stack);
        if (left <= 0) return false;
        float missing = left / (float) ((RelicItem) stack.getItem()).rooms();
        // Same rectangle as GuiGraphics.renderItemDecorations.
        int top = y + Mth.floor(SLOT * (1 - missing));
        graphics.fill(RenderType.guiOverlay(), x, top, x + SLOT, top + Mth.ceil(SLOT * missing), COLOR);
        return false;
    }
}
