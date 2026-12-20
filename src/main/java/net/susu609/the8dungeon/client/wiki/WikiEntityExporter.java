package net.susu609.the8dungeon.client.wiki;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.RoomMob;
import net.susu609.the8dungeon.init.ModEntitiesRegistry;
import net.susu609.the8dungeon.world.entity.GraveKnight;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Development-only Wiki sprite capture using the live game's entity renderers.
 * Preview entities are never added to a level, ticked, or networked.
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class WikiEntityExporter {
    private static final int SIZE = 512;
    private static final int MARGIN = 12;
    private static final int LIGHTMAP_SIZE = 16;
    private static final float FRAME_FILL = 0.84F;
    // Orthographic front-right view: a forward (+Z) face projects to the right.
    private static final float YAW = 45.0F;
    private static final float PITCH = 35.26439F;
    private static final boolean AUTOMATED = !FMLEnvironment.production
            && Boolean.getBoolean("susu609.wikiExport");
    private static final String PREVIEW_WORLD = "WikiEntityPreview";
    private static boolean requested;
    private static boolean worldStarted;
    private static boolean exportStarted;
    private static int readyTicks;

    private WikiEntityExporter() {}

    @SubscribeEvent
    public static void registerCommands(RegisterClientCommandsEvent event) {
        if (FMLEnvironment.production) return;
        event.getDispatcher().register(Commands.literal("wiki_export_entities")
                .executes(context -> {
                    requested = true;
                    return 1;
                }));
    }

    /** Opt-in CI driver. Never open, delete or replace a normal gameplay save. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (!AUTOMATED || event.phase != TickEvent.Phase.END || exportStarted) return;
        Minecraft mc = Minecraft.getInstance();
        if (!worldStarted && mc.getOverlay() == null && mc.screen instanceof TitleScreen) {
            worldStarted = true;
            try {
                if (mc.getLevelSource().levelExists(PREVIEW_WORLD)) {
                    throw new IllegalStateException("Preview world already exists; use a fresh isolated run directory.");
                }
                createPreviewWorld(mc);
            } catch (RuntimeException error) {
                Susu609Mod.LOGGER.error("Cannot start Wiki preview world", error);
                mc.stop();
            }
            return;
        }
        if (worldStarted && mc.level != null && mc.player != null
                && mc.getOverlay() == null && mc.screen == null) {
            if (++readyTicks >= 20) {
                exportStarted = true;
                requested = true;
            }
        } else {
            readyTicks = 0;
        }
    }

    private static void createPreviewWorld(Minecraft mc) {
        // Same world-generation API and void preset as ModTitleScreen.
        LevelSettings settings = new LevelSettings(PREVIEW_WORLD, GameType.CREATIVE,
                false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        WorldOptions options = new WorldOptions(609L, false, false);
        ResourceKey<WorldPreset> presetKey = ResourceKey.create(Registries.WORLD_PRESET,
                ResourceLocation.fromNamespaceAndPath(Susu609Mod.MODID, "void"));
        mc.createWorldOpenFlows().createFreshLevel(PREVIEW_WORLD, settings, options, access -> {
            WorldPreset preset = access.registryOrThrow(Registries.WORLD_PRESET).get(presetKey);
            if (preset == null) throw new IllegalStateException("Missing Wiki preview void preset");
            return WorldPresets.createNormalWorldDimensions(access).replaceOverworldGenerator(
                    access, preset.overworld().orElseThrow().generator());
        });
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (!requested) return;
        requested = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if (mc.options.graphicsMode().get() == GraphicsStatus.FABULOUS) {
            mc.player.displayClientMessage(
                    Component.literal("Wiki export: use Fast or Fancy graphics."), false);
            if (AUTOMATED) mc.stop();
            return;
        }
        // Drain HUD rendering before changing framebuffers.
        event.getGuiGraphics().flush();
        Path directory = mc.gameDirectory.toPath().resolve("wiki-export/entity-icons");
        try {
            int count = exportAll(mc, directory);
            mc.player.displayClientMessage(Component.literal(
                    "Wiki export: " + count + " PNGs in " + directory), false);
            if (AUTOMATED) {
                Files.writeString(directory.getParent().resolve("complete.txt"), Integer.toString(count));
                Susu609Mod.LOGGER.info("Wiki export complete: {} entity PNGs", count);
            }
        } catch (IOException | RuntimeException error) {
            Susu609Mod.LOGGER.error("Wiki entity export failed", error);
            mc.player.displayClientMessage(Component.literal(
                    "Wiki export failed. See latest.log; do not publish partial output."), false);
        } finally {
            if (AUTOMATED) mc.stop();
        }
    }

    private static int exportAll(Minecraft mc, Path directory) throws IOException {
        Files.createDirectories(directory);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        buffers.endBatch();

        Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting sorting = RenderSystem.getVertexSorting();
        PoseStack modelView = RenderSystem.getModelViewStack();
        float[] color = RenderSystem.getShaderColor().clone();
        float fogStart = RenderSystem.getShaderFogStart();
        float fogEnd = RenderSystem.getShaderFogEnd();
        int originalLightSampler = RenderSystem.getShaderTexture(2);
        int lightmapId = 0;
        int wrapS = GL11.GL_REPEAT, wrapT = GL11.GL_REPEAT;
        int minFilter = GL11.GL_LINEAR, magFilter = GL11.GL_LINEAR;
        boolean lightmapSaved = false;
        NativeImage originalLightmap = new NativeImage(LIGHTMAP_SIZE, LIGHTMAP_SIZE, true);
        TextureTarget target = null;

        modelView.pushPose();
        try {
            modelView.setIdentity();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.setShaderFogStart(1000.0F);
            RenderSystem.setShaderFogEnd(1001.0F);

            // FULL_BRIGHT selects the last texel of the live world lightmap,
            // which can still be tinted by effects or dimension lighting.
            // All standard entity RenderTypes bind this same texture, so
            // supply neutral white texels only for the duration of this export.
            mc.gameRenderer.lightTexture().turnOnLightLayer();
            lightmapId = RenderSystem.getShaderTexture(2);
            if (lightmapId <= 0) throw new IOException("Missing game lightmap");
            RenderSystem.bindTexture(lightmapId);
            if (GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH) != LIGHTMAP_SIZE
                    || GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT) != LIGHTMAP_SIZE) {
                throw new IOException("Unexpected game lightmap dimensions");
            }
            wrapS = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S);
            wrapT = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T);
            minFilter = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER);
            magFilter = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER);
            originalLightmap.downloadTexture(0, false);
            lightmapSaved = true;
            try (NativeImage neutral = new NativeImage(LIGHTMAP_SIZE, LIGHTMAP_SIZE, true)) {
                neutral.fillRect(0, 0, LIGHTMAP_SIZE, LIGHTMAP_SIZE, 0xFFFFFFFF);
                neutral.upload(0, 0, 0, 0, 0, LIGHTMAP_SIZE, LIGHTMAP_SIZE,
                        true, false, false, false);
            }
            target = new TextureTarget(SIZE, SIZE, true, Minecraft.ON_OSX);

            int count = 0;
            for (RoomMob variant : RoomMob.values()) {
                Mob mob = variant.type.get().create(mc.level);
                if (mob == null) throw new IOException("Cannot create " + variant);
                prepareMob(variant, mob);
                capture(mc, target, buffers, mob,
                        directory.resolve(variant.name().toLowerCase(Locale.ROOT) + ".png"),
                        variant == RoomMob.SPIDER_SMALL ? 2.0F : 1.0F);
                count++;
            }
            // This event has a dedicated chest renderer. Other event props
            // require a representative block state and are not exported here.
            Entity chest = ModEntitiesRegistry.JAMMED_CHEST.get().create(mc.level);
            if (chest == null) throw new IOException("Cannot create jammed_chest");
            capture(mc, target, buffers, chest, directory.resolve("jammed_chest.png"), 1.0F);
            return count + 1;
        } finally {
            try {
                buffers.endBatch();
            } finally {
                try {
                    if (lightmapSaved) {
                        RenderSystem.bindTexture(lightmapId);
                        originalLightmap.upload(0, 0, 0, 0, 0, LIGHTMAP_SIZE, LIGHTMAP_SIZE,
                                true, false, false, false);
                        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, wrapS);
                        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, wrapT);
                        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, minFilter);
                        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, magFilter);
                    }
                } finally {
                    originalLightmap.close();
                    RenderSystem.setShaderTexture(2, originalLightSampler);
                    if (target != null) target.destroyBuffers();
                    mc.getMainRenderTarget().bindWrite(true);
                    modelView.popPose();
                    RenderSystem.applyModelViewMatrix();
                    RenderSystem.setProjectionMatrix(projection, sorting);
                    RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
                    RenderSystem.setShaderFogStart(fogStart);
                    RenderSystem.setShaderFogEnd(fogEnd);
                    Lighting.setupFor3DItems();
                    RenderSystem.defaultBlendFunc();
                    RenderSystem.disableBlend();
                    RenderSystem.enableDepthTest();
                    RenderSystem.depthMask(true);
                }
            }
        }
    }

    private static void prepareMob(RoomMob variant, Mob mob) {
        // Only visuals: do not invoke the room spawn/AI/stat setup.
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            mob.setItemSlot(slot, ItemStack.EMPTY);
        }
        if (variant == RoomMob.SKELETON_ARCHER) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.ARROW));
        }
        if (mob instanceof GraveKnight knight) knight.equipGear();
        if (mob instanceof Slime slime) slime.setSize(RoomMob.SLIME_SIZE, true);
    }

    private static void capture(Minecraft mc, TextureTarget target,
                                MultiBufferSource.BufferSource buffers,
                                Entity entity, Path path, float frameScale) throws IOException {
        entity.setPos(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        entity.setYRot(0);
        entity.setXRot(0);
        entity.yRotO = 0;
        entity.xRotO = 0;
        if (entity instanceof LivingEntity living) {
            living.yBodyRot = living.yBodyRotO = 0;
            living.yHeadRot = living.yHeadRotO = 0;
        }

        // Fit the rotated bounding box conservatively; project in world units
        // instead of scaling the model (keeps normals and fog predictable).
        float span = Math.max(entity.getBbHeight(), entity.getBbWidth() * 1.414214F)
                + entity.getBbWidth() * 0.82F;
        // Use a conservative first pass and measure the real alpha silhouette
        // (including armor, weapons and effects). Then reframe and render at
        // the final resolution, without resizing or recoloring the PNG.
        float half = Math.max(0.5F, span * 0.62F * frameScale);
        float centerX = 0.0F, centerY = 0.0F;
        float targetSpan = SIZE * FRAME_FILL / frameScale;
        EntityRenderer<? super Entity> renderer = mc.getEntityRenderDispatcher().getRenderer(entity);
        for (int attempt = 0; attempt < 5; attempt++) {
            target.setClearColor(0, 0, 0, 0);
            target.clear(Minecraft.ON_OSX);
            target.bindWrite(true);
            RenderSystem.setProjectionMatrix(
                    new Matrix4f().setOrtho(centerX - half, centerX + half,
                            centerY - half, centerY + half, -100, 100),
                    VertexSorting.ORTHOGRAPHIC_Z);
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            PoseStack pose = new PoseStack();
            pose.mulPose(Axis.XP.rotationDegrees(PITCH));
            pose.mulPose(Axis.YP.rotationDegrees(YAW));
            pose.translate(0, -entity.getBbHeight() * 0.5F, 0);

            // Call the actual renderer (including armor, held items, eyes,
            // and custom models) without dispatcher shadows or debug hitboxes.
            // Camera-space key and fill. Both illuminate the visible faces,
            // with a brighter top and a softer side to preserve depth.
            RenderSystem.setShaderLights(
                    new Vector3f(-0.40F, 0.80F, 0.44F).normalize(),
                    new Vector3f(-0.05F, -0.35F, 0.935F).normalize());
            renderer.render(entity, 0.0F, 0.0F, pose, buffers, LightTexture.FULL_BRIGHT);
            buffers.endBatch();

            target.bindRead();
            try (NativeImage image = new NativeImage(SIZE, SIZE, true)) {
                image.downloadTexture(0, false);
                image.flipY();
                Bounds bounds = bounds(image);
                if (bounds == null) throw new IOException("Blank entity sprite: " + path);
                if (!bounds.fits()) {
                    half *= 1.35F;
                    continue;
                }
                float actualSpan = Math.max(bounds.right - bounds.left, bounds.bottom - bounds.top);
                float offsetX = (bounds.left + bounds.right) * 0.5F - SIZE * 0.5F;
                float offsetY = SIZE * 0.5F - (bounds.top + bounds.bottom) * 0.5F;
                if (Math.abs(actualSpan - targetSpan) <= 8.0F
                        && Math.abs(offsetX) <= 4.0F && Math.abs(offsetY) <= 4.0F) {
                    image.writeToFile(path);
                    return;
                }
                // Translate the camera by the measured screen-space offset;
                // ortho half-extents then determine the exact target coverage.
                float worldPerPixel = 2.0F * half / SIZE;
                centerX += offsetX * worldPerPixel;
                centerY += offsetY * worldPerPixel;
                half *= actualSpan / targetSpan;
            } finally {
                target.unbindRead();
            }
        }
        throw new IOException("Could not frame entity sprite: " + path);
    }

    private record Bounds(int left, int top, int right, int bottom) {
        boolean fits() {
            return left >= MARGIN && top >= MARGIN
                    && right <= SIZE - MARGIN && bottom <= SIZE - MARGIN;
        }
    }

    private static Bounds bounds(NativeImage image) {
        int left = SIZE, top = SIZE, right = 0, bottom = 0;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int pixel = image.getPixelRGBA(x, y);
                if ((pixel >>> 24) == 0) {
                    // Avoid hidden RGB in fully transparent border pixels.
                    if (pixel != 0) image.setPixelRGBA(x, y, 0);
                    continue;
                }
                left = Math.min(left, x);
                top = Math.min(top, y);
                right = Math.max(right, x + 1);
                bottom = Math.max(bottom, y + 1);
            }
        }
        return right == 0 ? null : new Bounds(left, top, right, bottom);
    }
}
