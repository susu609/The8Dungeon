package net.susu609.the8dungeon.client.light;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.client.effect.ClientEffectStacks;
import net.susu609.the8dungeon.client.particle.BurnVisuals;
import net.susu609.the8dungeon.init.ModMobEffectsRegistry;

/**
 * Client-only dynamic light for entities
 * (held light items, dropped
 * light items). The source position is
 * interpolated with partialTick
 * and kept as doubles; block light is only
 * raised, never lowered, so
 * static (vanilla) light sources keep
 * working exactly as before.
 * <p>
 * Read path: ModLevelRenderer ->
 * {@link #blockLight(BlockPos)}, called
 * from chunk-mesh worker threads, so the
 * source list is an immutable
 * array swapped through a volatile field.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        value = Dist.CLIENT)
public final class DynamicLights {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue
            ENABLED;
    public static final ForgeConfigSpec.IntValue
            UPDATE_INTERVAL_MS;
    /**
     * Ignore movements smaller than this
     * (blocks).
     */
    private static final double EPSILON = 0.05;
    private static final Vec3 BURN_COLOR =
            new Vec3(1, 0.65, 0.35);
    private static final Source[] NONE =
            new Source[0];
    private static volatile Source[] active =
            NONE;
    private static Int2ObjectOpenHashMap<Source>
            last =
            new Int2ObjectOpenHashMap<>();
    private static long lastUpdateMs;
    /** Level the cached sources belong to. */
    private static ClientLevel trackedLevel;

    static {
        ForgeConfigSpec.Builder b =
                new ForgeConfigSpec.Builder();
        b.push("dynamicLight");
        ENABLED = b.comment(
                        "Light from entities " +
                                "holding " +
                                "light items")
                .define("enabled", true);
        UPDATE_INTERVAL_MS = b.comment(
                        "Minimum time between" +
                                " dynamic " +
                                "light " +
                                "updates (ms)")
                .defineInRange(
                        "updateIntervalMs", 25,
                        1, 1000);
        b.pop();
        SPEC = b.build();
    }
    private DynamicLights() {
    }

    /**
     * Extra block light at pos, 0 when no
     * dynamic source reaches it.
     */
    public static int blockLight(BlockPos pos) {
        Source[] sources = active;
        int best = 0;
        for (Source s : sources) {
            int l = DynamicLightMath.lightAt(
                    s.x, s.y, s.z, s.lum,
                    pos.getX(), pos.getY(),
                    pos.getZ());
            if (l > best) {
                best = l;
                if (best >= 15) {
                    break;
                }
            }
        }
        return best;
    }

    @SubscribeEvent
    public static void onRenderTick(
            TickEvent.RenderTickEvent event) {
        if (event.phase !=
                TickEvent.Phase.START) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != trackedLevel) {
            // World unloaded or dimension
            // changed: old sections are gone,
            // so drop state without dirtying.
            reset();
            trackedLevel = level;
        }
        if (level == null) {
            return;
        }
        if (!ENABLED.get()) {
            if (!last.isEmpty()) {
                clear(mc.levelRenderer);
            }
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastUpdateMs <
                UPDATE_INTERVAL_MS.get()) {
            return;
        }
        lastUpdateMs = now;
        update(level, mc.levelRenderer,
                event.renderTickTime);
    }

    private static void update(
            ClientLevel level, LevelRenderer lr,
            float partialTick) {
        Int2ObjectOpenHashMap<Source> next =
                new Int2ObjectOpenHashMap<>();
        for (Entity e :
                level.entitiesForRendering()) {
            int lum = luminance(e);
            if (lum <= 0) {
                continue;
            }
            Source s = new Source(
                    DynamicLightMath.lerp(
                            partialTick, e.xo,
                            e.getX()),
                    DynamicLightMath.lerp(
                            partialTick, e.yo,
                            e.getY())
                            + e.getEyeHeight() *
                            0.5,
                    DynamicLightMath.lerp(
                            partialTick, e.zo,
                            e.getZ()),
                    lum);
            next.put(e.getId(), s);
        }
        boolean any = false;
        for (Int2ObjectOpenHashMap.Entry<Source> en
                : next.int2ObjectEntrySet()) {
            Source old =
                    last.get(en.getIntKey());
            Source s = en.getValue();
            if (old == null ||
                    DynamicLightMath.changed(
                            old.x, old.y,
                            old.z, old.lum, s.x,
                            s.y, s.z, s.lum,
                            EPSILON)) {
                any = true;
                break;
            }
        }
        if (!any) {
            for (int id : last.keySet()) {
                if (!next.containsKey(id)) {
                    any = true;
                    break;
                }
            }
        }
        if (!any) {
            return; // nothing moved: keep
            // meshes, no relight
        }
        active = next.values().toArray(NONE);
        // Dirty only sections touched by a
        // changed source (old and new).
        for (Int2ObjectOpenHashMap.Entry<Source> en
                : next.int2ObjectEntrySet()) {
            Source old =
                    last.remove(en.getIntKey());
            Source s = en.getValue();
            if (old != null &&
                    !DynamicLightMath.changed(
                            old.x, old.y,
                            old.z, old.lum, s.x,
                            s.y, s.z, s.lum,
                            EPSILON)) {
                continue;
            }
            markDirty(lr, s);
            if (old != null) {
                markDirty(lr, old);
            }
        }
        for (Source gone : last.values()) {
            markDirty(lr, gone);
        }
        last = next;
    }

    /**
     * Client world unload (disconnect,
     * dimension change, shutdown): forget
     * all sources of that world.
     */
    @SubscribeEvent
    public static void onLevelUnload(
            LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            reset();
            trackedLevel = null;
        }
    }

    /**
     * Drops cached light state only; never
     * touches render sections.
     */
    private static void reset() {
        active = NONE;
        last = new Int2ObjectOpenHashMap<>();
        lastUpdateMs = 0;
    }

    /**
     * Gameplay removal: drop sources and
     * re-mesh the sections they lit.
     */
    private static void clear(
            LevelRenderer lr) {
        Int2ObjectOpenHashMap<Source> old =
                last;
        reset();
        for (Source s : old.values()) {
            markDirty(lr, s);
        }
    }

    private static void markDirty(
            LevelRenderer lr, Source s) {
        if (!((DynamicLightRenderer) lr)
                .susu609$sectionsReady()) {
            return; // no ViewArea yet/anymore
        }
        int x0 =
                DynamicLightMath.minSection(s.x,
                        s.lum);
        int x1 =
                DynamicLightMath.maxSection(s.x,
                        s.lum);
        int y0 =
                DynamicLightMath.minSection(s.y,
                        s.lum);
        int y1 =
                DynamicLightMath.maxSection(s.y,
                        s.lum);
        int z0 =
                DynamicLightMath.minSection(s.z,
                        s.lum);
        int z1 =
                DynamicLightMath.maxSection(s.z,
                        s.lum);
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    lr.setSectionDirty(x, y, z);
                }
            }
        }
    }

    /**
     * Light emitted by what the entity holds
     * or is (dropped item).
     */
    public static int luminance(Entity e) {
        if (e instanceof ItemEntity item) {
            return itemLight(item.getItem());
        }
        if (e instanceof LivingEntity living) {
            int held = Math.max(itemLight(
                            living.getMainHandItem()),
                    itemLight(
                            living.getOffhandItem()));
            // Burn glow: brightest source wins
            int burn = BurnVisuals.lightLevel(
                    ClientEffectStacks.get(
                            living,
                            ModMobEffectsRegistry
                                    .BURN.get()));
            return Math.max(held, burn);
        }
        return 0;
    }

    /**
     * Light level of a held or dropped item,
     * 0 = none.
     */
    public static int itemLight(
            ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        Block block =
                Block.byItem(stack.getItem());
        return Math.max(
                block.defaultBlockState()
                        .getLightEmission(),
                GlowRegistry.itemGlow(stack)
                        .light());
    }

    /**
     * Color of the light in luminance(e),
     * 0..1 per channel.
     */
    public static Vec3 color(Entity e) {
        if (e instanceof ItemEntity item) {
            return GlowRegistry.itemGlow(
                    item.getItem()).color();
        }
        if (!(e instanceof LivingEntity living)) {
            return BURN_COLOR;
        }
        ItemStack main =
                living.getMainHandItem();
        ItemStack off = living.getOffhandItem();
        ItemStack held =
                itemLight(main) >=
                        itemLight(off)
                        ? main : off;
        return luminance(e) > itemLight(held)
                ? BURN_COLOR
                : GlowRegistry.itemGlow(held)
                .color();
    }

    private record Source(double x, double y,
                          double z, int lum) {
    }
}
