package net.susu609.the8dungeon.client.post;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.EffectInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.Tags;
import net.susu609.the8dungeon.client.light.DynamicLights;
import net.susu609.the8dungeon.client.light.GlowRegistry;
import net.susu609.the8dungeon.world.level.block.entity.PropEntity;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What the pixel_light shader knows about
 * the world near the camera: solid blocks,
 * lights and mobs.
 * Blocks are read a part per client tick,
 * entities every frame.
 */
final class PixelLightScene {
    private static final int SIZE =
            LightGrid.SIZE;
    private static final int HEIGHT =
            LightGrid.HEIGHT;
    /**
     * Boxes per block: a stair or a wall
     * corner is more than one box.
     */
    private static final int LAYERS = 3;
    /**
     * Below the boxes: one color channel per
     * light with the way from the light to
     * each block.
     */
    private static final int PATH_LAYERS =
            PixelLights.COUNT / 4;
    /**
     * Alpha of a glow box, a shadow box has
     * the number of boxes there.
     * bloom_extract.fsh knows both numbers.
     */
    private static final int GLOW_MARK = 255;
    private static final float MAX_STRENGTH =
            2F;
    /**
     * Smaller shapes (buttons, levers) cast
     * no shadow.
     */
    private static final double MIN_VOLUME =
            0.03;
    private static final List<AABB> NO_SHADOW =
            List.of();
    private static final List<AABB> FULL_BLOCK =
            List.of(new AABB(0, 0, 0, 1, 1, 1));
    /**
     * Lights of the same block this close
     * become one, so a lava pool is a single
     * light.
     */
    private static final double MERGE_DISTANCE =
            3;
    /**
     * A mob model is thinner than its hitbox.
     */
    private static final double BODY_SHRINK =
            0.1;

    private final LightGrid grid =
            new LightGrid();
    private final PixelLights lights =
            new PixelLights();
    /**
     * Light blocks found by the scan that is
     * running.
     */
    private final List<Cluster> clusters =
            new ArrayList<>();
    private DynamicTexture blocks;
    /**
     * Where the blocks of the uploaded
     * texture are, grid.origin() already
     * belongs to the running scan.
     */
    private BlockPos shownOrigin =
            BlockPos.ZERO;
    private boolean lit;
    private int step;
    private ClientLevel scannedLevel;
    private VisualQuality scannedQuality;

    /**
     * A light block has no shadow boxes: its
     * second layer holds the glowing part,
     * the third its color and strength.
     */
    private static void writeCell(
            NativeImage image, int column,
            int y, List<AABB> boxes,
            @Nullable GlowRegistry.Glow glow) {
        for (int i = 0; i < LAYERS; i++) {
            image.setPixelRGBA(column,
                    y + i * HEIGHT,
                    i < boxes.size() ?
                            encode(boxes.get(i),
                                    boxes.size()) :
                            0);
        }
        if (glow == null) return;
        image.setPixelRGBA(column, y + HEIGHT,
                encode(glow.box(), GLOW_MARK));
        image.setPixelRGBA(column,
                y + 2 * HEIGHT,
                FastColor.ABGR32.color(
                        channel(glow.strength() /
                                MAX_STRENGTH),
                        channel(glow.color().z),
                        channel(glow.color().y),
                        channel(glow.color().x)));
    }

    private static int channel(double value) {
        return Mth.clamp(
                (int) Math.round(value * 255),
                0, 255);
    }

    private static Vec3 middle(BlockPos pos,
                               GlowRegistry.Glow glow) {
        return Vec3.atLowerCornerOf(pos)
                .add(glow.box().getCenter());
    }

    private static void addHeldLights(
            ClientLevel level,
            List<PixelLights.Source> sources) {
        for (Entity entity :
                level.entitiesForRendering()) {
            int light = DynamicLights.luminance(
                    entity);
            if (light <= 0) continue;
            Vec3 pos = PixelLights.heldLight(
                    entity, 1F);
            sources.add(new PixelLights.Source(
                    entity, pos,
                    BlockPos.containing(pos),
                    light,
                    DynamicLights.color(entity),
                    entity));
        }
    }

    private static void addLight(
            List<Cluster> clusters, Block block,
            BlockPos pos, int level,
            GlowRegistry.Glow glow) {
        for (Cluster cluster : clusters) {
            if (cluster.block == block &&
                    cluster.first.closerThan(
                            pos,
                            MERGE_DISTANCE)) {
                cluster.sum = cluster.sum.add(
                        middle(pos, glow));
                cluster.count++;
                return;
            }
        }
        clusters.add(
                new Cluster(block, pos, level,
                        glow));
    }

    private static List<AABB> shadowBoxes(
            BlockState state, ClientLevel level,
            BlockPos pos) {
        if (state.isAir()) return NO_SHADOW;
        if (state.isSolidRender(level, pos))
            return FULL_BLOCK;
        // Plants and torches have no
        // collision, glass lets the light
        // through.
        if (state.is(Tags.Blocks.GLASS) ||
                state.is(
                        Tags.Blocks.GLASS_PANES))
            return NO_SHADOW;
        if (state.getCollisionShape(level, pos)
                .isEmpty()) return NO_SHADOW;
        VoxelShape shape =
                state.getShape(level, pos);
        if (shape.isEmpty()) return NO_SHADOW;
        AABB box = shape.bounds();
        if (box.getXsize() * box.getYsize() *
                box.getZsize() < MIN_VOLUME)
            return NO_SHADOW;
        List<AABB> boxes = shape.toAabbs();
        return boxes.size() <= LAYERS ? boxes :
                List.of(box);
    }

    /**
     * Red, green and blue hold where the box
     * starts and ends on x, y and z, alpha
     * the number of boxes.
     */
    private static int encode(AABB box,
                              int count) {
        return count << 24 |
                span(box.minZ, box.maxZ) << 16 |
                span(box.minY, box.maxY) << 8 |
                span(box.minX, box.maxX);
    }

    /**
     * First and last 1/16 step in 4 bits each.
     */
    private static int span(double min,
                            double max) {
        int first = Mth.clamp(
                (int) Math.floor(min * 16), 0,
                15);
        int last = Mth.clamp(
                (int) Math.ceil(max * 16) - 1,
                first, 15);
        return last << 4 | first;
    }

    /**
     * The sun is not traced, so torches fade
     * out of the effect under an open day sky.
     */
    private static float daylight(
            ClientLevel level, BlockPos pos) {
        float open = level.getBrightness(
                LightLayer.SKY, pos) / 15F;
        // The sky never gets darker than 0.2.
        return open * Mth.clamp(
                (level.getSkyDarken(1F) -
                        0.2F) / 0.8F, 0F, 1F);
    }

    private static List<AABB> bodies(
            ClientLevel level, Vec3 eye,
            float partialTick, int max) {
        List<Entity> near = new ArrayList<>();
        for (Entity entity :
                level.entitiesForRendering()) {
            // Solid entities are chests, the
            // fixed ones are in the grid.
            if ((entity instanceof LivingEntity ||
                    entity.canBeCollidedWith()) &&
                    !isFixedProp(entity) &&
                    !entity.isInvisible() &&
                    !entity.isSpectator()
                    &&
                    entity.distanceToSqr(eye) <
                            SIZE * SIZE / 4.0) {
                near.add(entity);
            }
        }
        near.sort(Comparator.comparingDouble(
                entity -> entity.distanceToSqr(
                        eye)));
        List<AABB> boxes = new ArrayList<>();
        for (Entity entity : near.subList(0,
                Math.min(near.size(), max))) {
            Vec3 moved = entity.getPosition(
                    partialTick).subtract(
                    entity.position());
            double shrink =
                    entity instanceof LivingEntity ?
                            entity.getBbWidth() *
                                    BODY_SHRINK :
                            0;
            boxes.add(entity.getBoundingBox()
                    .move(moved)
                    .inflate(-shrink, 0,
                            -shrink));
        }
        return boxes;
    }

    /**
     * Pedestals and closed gates never move,
     * so they are drawn into the grid like
     * blocks: any shape, and no place taken
     * from the mobs.
     */
    private static boolean isFixedProp(
            Entity entity) {
        return entity instanceof PropEntity &&
                !entity.isPushable() &&
                entity.canBeCollidedWith();
    }

    /**
     * Cuts a box at the block borders.
     */
    private static void addToCells(
            Map<BlockPos, List<AABB>> cells,
            AABB box) {
        AABB in = box.deflate(1.0E-4);
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        BlockPos.containing(
                                in.minX,
                                in.minY,
                                in.minZ),
                        BlockPos.containing(
                                in.maxX,
                                in.maxY,
                                in.maxZ)))
            cells.computeIfAbsent(
                    pos.immutable(),
                    key -> new ArrayList<>()).add(
                    box.intersect(new AABB(pos))
                            .move(-pos.getX(),
                                    -pos.getY(),
                                    -pos.getZ()));
    }

    private static void uploadBoxes(
            EffectInstance effect,
            List<AABB> boxes, Vec3 base) {
        for (int i = 0; i < boxes.size(); i++) {
            AABB box = boxes.get(i)
                    .move(base.reverse());
            set(effect, "BoxMin" + i,
                    new Vec3(box.minX, box.minY,
                            box.minZ));
            set(effect, "BoxMax" + i,
                    new Vec3(box.maxX, box.maxY,
                            box.maxZ));
        }
    }

    /**
     * Not the light it holds, and not a
     * light that does not reach it.
     */
    private static boolean canShade(AABB box,
                                    Vec3 light,
                                    int level) {
        return !box.inflate(0.1)
                .contains(light) &&
                box.distanceToSqr(light) <
                        level * level;
    }

    /**
     * A uniform holds 4 numbers, so 8 lights
     * need two.
     */
    private static void setPerLight(
            EffectInstance effect, String name,
            float[] values) {
        effect.safeGetUniform(name + "A")
                .set(values[0], values[1],
                        values[2], values[3]);
        effect.safeGetUniform(name + "B")
                .set(values[4], values[5],
                        values[6], values[7]);
    }

    private static void set(
            EffectInstance effect, String name,
            Vec3 value) {
        effect.safeGetUniform(name)
                .set((float) value.x,
                        (float) value.y,
                        (float) value.z);
    }

    void tick(Minecraft mc,
              VisualQuality quality) {
        if (mc.level == null) {
            close();
            return;
        }
        lights.tick();
        BlockPos center =
                mc.gameRenderer.getMainCamera()
                        .getBlockPosition();
        if (blocks != null &&
                scannedLevel == mc.level &&
                scannedQuality == quality) {
            scanStep(center);
            return;
        }
        scannedLevel = mc.level;
        scannedQuality = quality;
        step = 0;
        for (int i = 0;
             i < quality.scanInterval; i++)
            scanStep(
                    center); // the first
        // picture must not wait
    }

    void close() {
        if (blocks != null) blocks.close();
        blocks = null;
        scannedLevel = null;
        clusters.clear();
        lights.clear();
    }

    /**
     * False while there is nothing to draw.
     */
    boolean isReady() {
        return blocks != null;
    }

    /**
     * False when no light is near, or the
     * sun outshines them: then the light
     * shader has nothing to do.
     */
    boolean isLit() {
        return lit;
    }

    int blockTexture() {
        return blocks == null ? 0 :
                blocks.getId();
    }

    void upload(EffectInstance effect,
                Minecraft mc, Camera camera,
                Matrix4fc projection,
                float partialTick,
                float strength,
                int maxBodies) {
        uploadView(effect, camera, projection);
        Vec3 eye = camera.getPosition();
        // Everything is sent relative to the
        // camera's block: floats stay exact
        // far from the world center.
        Vec3 base = Vec3.atLowerCornerOf(
                camera.getBlockPosition());
        float night = 1F - daylight(mc.level,
                camera.getBlockPosition());
        lit = night > 0F && !lights.isEmpty();
        effect.safeGetUniform("Strength")
                .set(strength * night);
        List<AABB> bodies =
                bodies(mc.level, eye,
                        partialTick, maxBodies);
        uploadLights(effect, base, partialTick);
        uploadBoxes(effect, bodies, base);
        uploadMasks(effect, bodies,
                partialTick);
    }

    /**
     * The glowing parts of blocks and
     * dropped items, for the bloom.
     */
    void uploadGlow(EffectInstance effect,
                    Minecraft mc, Camera camera,
                    Matrix4fc projection,
                    float partialTick) {
        uploadView(effect, camera, projection);
        effect.safeGetUniform("HasBlocks")
                .set(isReady() ? 1F : 0F);
        DroppedItemGlow.upload(effect, mc,
                camera.getPosition(),
                Vec3.atLowerCornerOf(
                        camera.getBlockPosition()),
                partialTick);
    }

    /**
     * How to turn a screen pixel into a
     * position relative to the camera's block.
     */
    void uploadView(EffectInstance effect,
                    Camera camera,
                    Matrix4fc projection) {
        Matrix4f toWorld = new Matrix4f(
                RenderSystem.getInverseViewRotationMatrix()).mul(
                new Matrix4f(
                        projection).invert());
        effect.safeGetUniform("ToWorld")
                .set(toWorld);
        Vec3 base = Vec3.atLowerCornerOf(
                camera.getBlockPosition());
        set(effect, "CameraOffset",
                camera.getPosition()
                        .subtract(base));
        set(effect, "GridOrigin",
                Vec3.atLowerCornerOf(
                                shownOrigin)
                        .subtract(base));
    }

    /**
     * One tick of the scan: a slice of the
     * blocks, or after the last slice the
     * lights.
     */
    private void scanStep(BlockPos center) {
        if (blocks == null) blocks =
                new DynamicTexture(SIZE * SIZE,
                        HEIGHT * (LAYERS +
                                PATH_LAYERS),
                        true);
        NativeImage image = blocks.getPixels();
        if (image == null) return;
        if (step == 0) {
            grid.moveTo(center);
            clusters.clear();
        }
        int slices =
                scannedQuality.scanInterval - 1;
        if (step < slices) {
            scanBlocks(scannedLevel, image,
                    SIZE * step / slices,
                    SIZE * (step + 1) / slices);
            step++;
        } else {
            showScan(scannedLevel, image,
                    center);
            step = 0;
        }
    }

    private void showScan(ClientLevel level,
                          NativeImage image,
                          BlockPos center) {
        List<PixelLights.Source> sources =
                new ArrayList<>();
        for (Cluster cluster : clusters)
            sources.add(cluster.source());
        addHeldLights(level, sources);
        lights.choose(grid, sources, center,
                scannedQuality.shadowLights);
        writePaths(image);
        writeProps(level, image);
        blocks.upload();
        shownOrigin = grid.origin();
    }

    /**
     * Fills the grid and the shadow boxes
     * and collects the lights, from one z to
     * before another.
     */
    private void scanBlocks(ClientLevel level,
                            NativeImage image,
                            int fromZ,
                            int toZ) {
        BlockPos.MutableBlockPos pos =
                new BlockPos.MutableBlockPos();
        for (int z = fromZ; z < toZ; z++) {
            for (int x = 0; x < SIZE; x++) {
                for (int y = 0; y < HEIGHT;
                     y++) {
                    pos.setWithOffset(
                            grid.origin(), x, y,
                            z);
                    BlockState state =
                            level.getBlockState(
                                    pos);
                    int light =
                            state.isAir() ? 0 :
                                    state.getLightEmission(
                                            level,
                                            pos);
                    GlowRegistry.Glow glow =
                            light > 0 ?
                                    GlowRegistry.blockGlow(
                                            state,
                                            level,
                                            pos,
                                            light) :
                                    null;
                    if (glow != null)
                        addLight(clusters,
                                state.getBlock(),
                                pos.immutable(),
                                light, glow);
                    List<AABB> boxes =
                            light > 0 ?
                                    NO_SHADOW :
                                    shadowBoxes(
                                            state,
                                            level,
                                            pos);
                    grid.setOpen(
                            LightGrid.index(x,
                                    y, z),
                            boxes !=
                                    FULL_BLOCK);
                    writeCell(image,
                            x + z * SIZE, y,
                            boxes, glow);
                }
            }
        }
    }

    /**
     * After the blocks, which overwrite the
     * props of the last scan.
     */
    private void writeProps(ClientLevel level,
                            NativeImage image) {
        Map<BlockPos, List<AABB>> cells =
                new HashMap<>();
        for (Entity entity :
                level.entitiesForRendering()) {
            if (isFixedProp(entity) &&
                    !entity.isInvisible())
                for (AABB box :
                        ((PropEntity) entity).shapeBoxes())
                    addToCells(cells, box);
        }
        cells.forEach((pos, boxes) -> {
            BlockPos cell = pos.subtract(
                    grid.origin());
            if (grid.index(pos) >= 0 &&
                    level.isEmptyBlock(pos))
                writeCell(image, cell.getX() +
                                cell.getZ() *
                                        SIZE,
                        cell.getY(), boxes,
                        null);
        });
    }

    private void writePaths(NativeImage image) {
        byte[][] paths =
                new byte[PixelLights.COUNT][];
        for (int i = 0; i < paths.length; i++) {
            PixelLights.Slot slot =
                    lights.slot(i);
            paths[i] = slot == null ?
                    new byte[SIZE * SIZE *
                            HEIGHT] :
                    slot.paths();
        }
        for (int layer = 0; layer < PATH_LAYERS;
             layer++) {
            for (int y = 0; y < HEIGHT; y++) {
                for (int column = 0;
                     column < SIZE * SIZE;
                     column++) { // the same
                    // order as LightGrid.index
                    int cell = column +
                            y * SIZE * SIZE;
                    int color = 0;
                    for (int i = 3; i >= 0; i--)
                        color = color << 8 |
                                paths[layer *
                                        4 +
                                        i][cell];
                    image.setPixelRGBA(column,
                            y + (LAYERS +
                                    layer) *
                                    HEIGHT,
                            color);
                }
            }
        }
    }

    private void uploadLights(
            EffectInstance effect, Vec3 base,
            float partialTick) {
        float[] fades =
                new float[PixelLights.COUNT];
        float[] shadows =
                new float[PixelLights.COUNT];
        for (int i = 0; i < fades.length; i++) {
            PixelLights.Slot slot =
                    lights.slot(i);
            Vec3 pos =
                    slot == null ? Vec3.ZERO :
                            slot.position(
                                            partialTick)
                                    .subtract(
                                            base);
            effect.safeGetUniform("Light" + i)
                    .set((float) pos.x,
                            (float) pos.y,
                            (float) pos.z,
                            slot == null ? 0F :
                                    slot.level());
            set(effect, "LightColor" + i,
                    slot == null ? Vec3.ZERO :
                            slot.color());
            fades[i] = slot == null ? 0F :
                    slot.fade();
            shadows[i] = slot == null ? 0F :
                    slot.shadow();
        }
        setPerLight(effect, "Fades", fades);
        setPerLight(effect, "Shadows", shadows);
    }

    private void uploadMasks(
            EffectInstance effect,
            List<AABB> boxes,
            float partialTick) {
        float[] masks =
                new float[PixelLights.COUNT];
        for (int i = 0; i < masks.length; i++) {
            PixelLights.Slot slot =
                    lights.slot(i);
            for (int j = 0; slot != null &&
                    j < boxes.size(); j++) {
                if (canShade(boxes.get(j),
                        slot.position(
                                partialTick),
                        slot.level()))
                    masks[i] += 1 << j;
            }
        }
        setPerLight(effect, "BoxMasks", masks);
    }

    /**
     * Mean position of neighbouring light
     * blocks of one kind.
     */
    private static final class Cluster {
        private final Block block;
        private final BlockPos first;
        private final int level;
        private final Vec3 color;
        private Vec3 sum;
        private int count = 1;

        private Cluster(Block block,
                        BlockPos first,
                        int level,
                        GlowRegistry.Glow glow) {
            this.block = block;
            this.first = first;
            this.level = level;
            this.color = glow.color();
            this.sum = middle(first, glow);
        }

        private PixelLights.Source source() {
            return new PixelLights.Source(first,
                    sum.scale(1.0 / count),
                    first, level, color, null);
        }
    }
}
