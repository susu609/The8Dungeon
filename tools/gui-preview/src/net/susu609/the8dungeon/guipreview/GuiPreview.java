package net.susu609.the8dungeon.guipreview;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.client.gui.screens.CharacterScreen;
import net.susu609.the8dungeon.client.gui.screens.RunOverScreen;
import net.susu609.the8dungeon.client.gui.screens.ShopSellScreen;
import net.susu609.the8dungeon.network.ClientboundRunOverPacket;
import net.susu609.the8dungeon.relic.RelicItem;
import net.susu609.the8dungeon.rune.ClientRuneState;
import net.susu609.the8dungeon.rune.RuneDefinition;
import net.susu609.the8dungeon.rune.RuneRegistry;
import net.susu609.the8dungeon.world.inventory.ShopSellMenu;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Dev-only harness (never in the mod jar): opens
 * screens with fake data, saves one PNG per
 * (screen, GUI scale) and quits. Active only when
 * the run sets -Dsusu609.guiPreview.out.
 */
@Mod.EventBusSubscriber(modid = "susu609",
        value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class GuiPreview {
    private static final Logger LOG =
            LoggerFactory.getLogger("GuiPreview");
    private static final String OUT =
            System.getProperty("susu609.guiPreview.out");
    /** Frames to let a screen settle before capture. */
    private static final int SETTLE = 4;

    /** Cursor in GUI coordinates, or null = off-screen. */
    private interface Cursor {
        int[] at(Screen s);
    }

    private record Shot(String name,
                        Supplier<Screen> make,
                        Consumer<Screen> setup,
                        Cursor cursor) {
    }

    private static final List<Shot> SHOTS =
            new ArrayList<>();
    private static List<int[]> plan;
    private static int step = -1, wait;
    private static boolean started;

    private GuiPreview() {
    }

    // ---------------- fake screens ----------------

    private static Screen character() {
        return new CharacterScreen(null, c -> {
        });
    }

    private static Screen runOver(boolean won) {
        ClientRuneState.runes = RuneRegistry.all().stream()
                .limit(5).map(RuneDefinition::id).toList();
        return new RunOverScreen(won
                ? new ClientboundRunOverPacket(
                Component.empty(), 1, 7, 8, true,
                17 * 60 * 20 + 840, 23,
                RelicItem.all().stream().limit(3)
                        .map(ItemStack::new).toList())
                : new ClientboundRunOverPacket(
                Component.literal("Steve was slain by Grave Knight"),
                1, 6, 8));
    }

    private static ShopSellScreen shop(boolean empty) {
        Inventory inv = new Inventory(null);
        inv.selected = 8;
        if (!empty) {
            ItemStack[] stacks = {
                    new ItemStack(Items.ROTTEN_FLESH, 37),
                    new ItemStack(Items.BONE, 2),
                    new ItemStack(Items.STRING, 1),
                    new ItemStack(Items.GUNPOWDER, 12),
                    new ItemStack(Items.SLIME_BALL, 5),
                    new ItemStack(Items.FLINT, 9),
                    new ItemStack(Items.IRON_NUGGET, 64),
                    new ItemStack(Items.IRON_SWORD),
                    new ItemStack(Items.LEATHER_CHESTPLATE),
                    new ItemStack(Items.BOW),
                    new ItemStack(Items.TORCH, 16),
                    new ItemStack(Items.BONE, 20),
            };
            for (int i = 0; i < stacks.length; i++)
                inv.items.set(9 + i, stacks[i]);
        }
        ShopSellMenu menu = new ShopSellMenu(0, inv,
                (Entity) null);
        return new ShopSellScreen(menu, inv,
                Component.literal("Thương nhân"));
    }

    /** Fills the box like the ALL button. */
    private static void moveAll(Screen s) {
        ((ShopSellScreen) s).getMenu()
                .clickMenuButton(null, ShopSellMenu.ALL);
    }

    private static void pressTab(Screen s, int index) {
        int i = 0;
        for (GuiEventListener l : List.copyOf(s.children()))
            if (l.getClass().getSimpleName()
                    .equals("TabButton") && i++ == index)
                ((AbstractButton) l).onPress();
    }

    /** Cursor over menu slot i. */
    private static Cursor slot(int i) {
        return s -> {
            ShopSellScreen sc = (ShopSellScreen) s;
            var sl = sc.getMenu().slots.get(i);
            return new int[]{sc.getGuiLeft() + sl.x + 8,
                    sc.getGuiTop() + sl.y + 8};
        };
    }

    static {
        Consumer<Screen> none = s -> {
        };
        SHOTS.add(new Shot("character-class",
                GuiPreview::character, none, null));
        SHOTS.add(new Shot("character-equipment",
                GuiPreview::character,
                s -> pressTab(s, 1), null));
        SHOTS.add(new Shot("character-traits",
                GuiPreview::character,
                s -> pressTab(s, 2), null));
        SHOTS.add(new Shot("run-won",
                () -> runOver(true), none, null));
        SHOTS.add(new Shot("run-lost",
                () -> runOver(false), none, null));
        SHOTS.add(new Shot("shop-sell",
                () -> shop(false),
                GuiPreview::moveAll, null));
        SHOTS.add(new Shot("shop-sell-tooltip",
                () -> shop(false), none,
                slot(ShopSellMenu.SIZE + 3)));
        SHOTS.add(new Shot("shop-sell-empty",
                () -> shop(true), none, null));
    }

    // ---------------- driver ----------------

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (OUT == null || e.phase != TickEvent.Phase.END
                || started) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getOverlay() != null || mc.screen == null)
            return;
        started = true;
        plan = new ArrayList<>();
        for (int scale = 1; scale <= 4; scale++)
            for (int i = 0; i < SHOTS.size(); i++)
                plan.add(new int[]{i, scale});
        next(mc);
    }

    private static void next(Minecraft mc) {
        step++;
        if (step >= plan.size()) {
            LOG.info("GuiPreview: done, {} shots in {}",
                    plan.size(), OUT);
            mc.stop();
            return;
        }
        Shot shot = SHOTS.get(plan.get(step)[0]);
        int scale = plan.get(step)[1];
        mc.options.guiScale().set(scale);
        mc.resizeDisplay();
        Screen s = shot.make().get();
        // Container screens tick against
        // mc.player, which a title-screen client
        // lacks: host them without ticking.
        mc.setScreen(s instanceof ShopSellScreen
                ? new Host(s) : s);
        shot.setup().accept(s);
        double gs = mc.getWindow().getGuiScale();
        int[] at = shot.cursor() == null ? null
                : shot.cursor().at(s);
        setMouse(mc.mouseHandler,
                at == null ? -100 : at[0] * gs + gs / 2,
                at == null ? -100 : at[1] * gs + gs / 2);
        wait = SETTLE;
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent e) {
        if (OUT == null || e.phase != TickEvent.Phase.END
                || step < 0 || step >= plan.size()) return;
        if (--wait > 0) return;
        Minecraft mc = Minecraft.getInstance();
        Shot shot = SHOTS.get(plan.get(step)[0]);
        int scale = plan.get(step)[1];
        File dir = new File(OUT);
        dir.mkdirs();
        File f = new File(dir, shot.name() + "-gui"
                + scale + ".png");
        try (NativeImage img = Screenshot.takeScreenshot(
                mc.getMainRenderTarget())) {
            img.writeToFile(f);
            LOG.info("GuiPreview: wrote {}", f);
        } catch (Exception ex) {
            LOG.error("GuiPreview: capture failed", ex);
        }
        next(mc);
    }

    /** Forwards layout and drawing, never tick(). */
    private static final class Host extends Screen {
        private final Screen inner;

        Host(Screen inner) {
            super(inner.getTitle());
            this.inner = inner;
        }

        @Override
        protected void init() {
            inner.init(minecraft, width, height);
        }

        @Override
        public void render(net.minecraft.client.gui
                                   .GuiGraphics g, int mx,
                           int my, float pt) {
            inner.render(g, mx, my, pt);
        }
    }

    private static void setMouse(MouseHandler m, double x,
                                 double y) {
        try {
            Field fx = MouseHandler.class
                    .getDeclaredField("xpos");
            Field fy = MouseHandler.class
                    .getDeclaredField("ypos");
            fx.setAccessible(true);
            fy.setAccessible(true);
            fx.setDouble(m, x);
            fy.setDouble(m, y);
        } catch (ReflectiveOperationException ex) {
            LOG.warn("GuiPreview: cannot move mouse", ex);
        }
    }
}
