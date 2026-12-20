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
    private static final int SIZE = 256;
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
        TextureTarget target = null;

        modelView.pushPose();
        try {
            modelView.setIdentity();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.setShaderFogStart(1000.0F);
            RenderSystem.setShaderFogEnd(1001.0F);
            Lighting.setupForEntityInInventory();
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
        // Keep the small spider visibly smaller than its normal variant.
        float half = Math.max(0.5F, span * 0.62F * frameScale);
        EntityRenderer<? super Entity> renderer = mc.getEntityRenderDispatcher().getRenderer(entity);
        for (int attempt = 0; attempt < 3; attempt++, half *= 1.5F) {
            target.setClearColor(0, 0, 0, 0);
            target.clear(Minecraft.ON_OSX);
            target.bindWrite(true);
            RenderSystem.setProjectionMatrix(
                    new Matrix4f().setOrtho(-half, half, -half, half, -100, 100),
                    VertexSorting.ORTHOGRAPHIC_Z);
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            PoseStack pose = new PoseStack();
            pose.mulPose(Axis.XP.rotationDegrees(PITCH));
            pose.mulPose(Axis.YP.rotationDegrees(YAW));
            pose.translate(0, -entity.getBbHeight() * 0.5F, 0);

            // Call the actual renderer (including armor, held items, eyes,
            // and custom models) without dispatcher shadows or debug hitboxes.
            renderer.render(entity, 0.0F, 0.0F, pose, buffers, LightTexture.FULL_BRIGHT);
            buffers.endBatch();

            target.bindRead();
            try (NativeImage image = new NativeImage(SIZE, SIZE, true)) {
                image.downloadTexture(0, false);
                image.flipY();
                if (fits(image)) {
                    image.writeToFile(path);
                    return;
                }
            } finally {
                target.unbindRead();
            }
        }
        throw new IOException("Blank or clipped entity sprite: " + path);
    }

    private static boolean fits(NativeImage image) {
        boolean visible = false;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if ((image.getPixelRGBA(x, y) >>> 24) == 0) continue;
                visible = true;
                if (x < 4 || y < 4 || x >= SIZE - 4 || y >= SIZE - 4) return false;
            }
        }
        return visible;
    }
}
