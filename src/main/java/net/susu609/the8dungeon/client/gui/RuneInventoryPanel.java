package net.susu609.the8dungeon.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.susu609.the8dungeon.rune.ClientRuneState;
import net.susu609.the8dungeon.world.item.RuneItem;

import java.util.List;

/**
 * Vẽ THÊM một cột Rune bên trái màn hình
 * inventory vanilla (không thay screen
 * vanilla).
 * Vị trí theo getGuiLeft() nên tự dịch khi
 * mở sách công thức. Rê chuột -> tooltip.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        value = Dist.CLIENT)
public final class RuneInventoryPanel {
    private static final int SLOT = 18, MAX = 8;

    private RuneInventoryPanel() {
    }

    @SubscribeEvent
    public static void onRender(
            ScreenEvent.Render.Post e) {
        if (!(e.getScreen() instanceof InventoryScreen s))
            return;
        List<String> runes =
                ClientRuneState.runes;
        if (runes.isEmpty()) return;
        GuiGraphics g = e.getGuiGraphics();
        int x = s.getGuiLeft() - SLOT - 4, y0 =
                s.getGuiTop() + 4;
        int shown = Math.min(MAX, runes.size());
        g.fill(x - 2, y0 - 2, x + SLOT,
                y0 + shown * SLOT,
                0xAA101018);      // nền mờ
        ItemStack hovered = null;
        for (int i = 0; i < shown; i++) {
            int y = y0 + i * SLOT;
            ItemStack stack = RuneItem.of(
                    ModItemsRegistry.RUNE.get(),
                    runes.get(i));
            g.renderItem(stack, x, y);
            if (e.getMouseX() >= x &&
                    e.getMouseX() < x + 16 &&
                    e.getMouseY() >= y &&
                    e.getMouseY() < y + 16) {
                g.fill(x, y, x + 16, y + 16,
                        0x40FFFFFF);
                hovered = stack;
            }
        }
        if (runes.size() > MAX)
            g.drawString(s.getMinecraft().font,
                    "+" + (runes.size() - MAX),
                    x, y0 + shown * SLOT + 2,
                    0xFFF2CE78);
        if (hovered != null)
            g.renderTooltip(
                    s.getMinecraft().font,
                    hovered, e.getMouseX(),
                    e.getMouseY());
    }
}
