package net.susu609.the8dungeon.client.post;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.BlendMode;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.susu609.the8dungeon.Susu609Mod;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * GPU side of VisualEffects. Bright pixels
 * are blurred by shrinking and growing the
 * image:
 * screen -> 1/2 -> 1/4 -> 1/8 -> 1/16 ->
 * 1/32 -> 1/16 -> 1/8 -> 1/4 -> 1/2, then
 * mixed with the screen once.
 * Pixel light is calculated at a smaller
 * size too and mixed in by the same last
 * pass. VisualQuality sets the sizes.
 * Vanilla's PostChain cannot do this, its
 * targets are full screen or a fixed size.
 * Render thread only.
 */
final class PostEffectChain {
    private final List<RenderTarget> targets =
            new ArrayList<>();
    private final List<PostPass> passes =
            new ArrayList<>();
    private final PixelLightScene scene;
    private final Runnable resized;
    private RenderTarget output;
    /**
     * Null while bloom is off.
     */
    @Nullable
    private PostPass extract;
    /**
     * Writes to the same image as extract,
     * the blur after it is shared.
     */
    @Nullable
    private PostPass handExtract;
    @Nullable
    private PostPass handComposite;
    private final List<PostPass> blur =
            new ArrayList<>();
    private PostPass composite;
    /**
     * Null while pixel light is off.
     */
    private PostPass light;
    /**
     * What the targets were built for.
     */
    private VisualQuality quality;
    private int width;
    private int height;
    /**
     * A broken shader is logged once and
     * skipped, it must not crash the game.
     */
    private boolean failed;

    /**
     * @param resized called when the window
     *                has another size
     */
    PostEffectChain(PixelLightScene scene,
                    Runnable resized) {
        this.scene = scene;
        this.resized = resized;
    }

    /**
     * Color only: later world rendering may
     * still need the depth of the main target.
     */
    private static void copyColor(
            RenderTarget from,
            RenderTarget to) {
        GlStateManager._glBindFramebuffer(
                GL30.GL_READ_FRAMEBUFFER,
                from.frameBufferId);
        GlStateManager._glBindFramebuffer(
                GL30.GL_DRAW_FRAMEBUFFER,
                to.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0,
                from.width, from.height, 0, 0,
                to.width, to.height,
                GL11.GL_COLOR_BUFFER_BIT,
                GL11.GL_NEAREST);
        GlStateManager._glBindFramebuffer(
                GL30.GL_FRAMEBUFFER, 0);
    }

    void render(Minecraft mc,
                RenderLevelStageEvent event,
                float bloom, float grading,
                float pixelLight,
                VisualQuality wanted) {
        RenderTarget main =
                mc.getMainRenderTarget();
        boolean lit = pixelLight > 0F &&
                scene.isReady();
        if (!prepare(mc.getResourceManager(),
                main, lit,
                bloom > 0F && wanted.glow,
                wanted)) return;
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        composite.getEffect()
                .safeGetUniform("Bloom")
                .set(extract == null ? 0F :
                        bloom);
        composite.getEffect()
                .safeGetUniform("Grading")
                .set(quality.glow ? grading :
                        0F);
        composite.getEffect()
                .safeGetUniform("PixelLight")
                .set(light == null ? 0F : 1F);
        if (extract != null) scene.uploadGlow(
                extract.getEffect(), mc,
                event.getCamera(),
                event.getProjectionMatrix(),
                event.getPartialTick());
        if (light != null) {
            composite.getEffect()
                    .safeGetUniform(
                            "LightScale")
                    .set((float) quality.lightScale);
            light.getEffect().safeGetUniform(
                            "LightScale")
                    .set((float) quality.lightScale);
            scene.uploadView(
                    composite.getEffect(),
                    event.getCamera(),
                    event.getProjectionMatrix());
            scene.upload(light.getEffect(), mc,
                    event.getCamera(),
                    event.getProjectionMatrix(),
                    event.getPartialTick(),
                    pixelLight,
                    quality.bodies);
        }
        for (PostPass pass : passes)
            pass.process(0F);
        copyColor(output, main);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        main.bindWrite(true);
    }

    /**
     * The hands are drawn after render, so
     * their glow is blurred on its own.
     */
    void renderHands(RenderTarget main,
                     float bloom) {
        if (handExtract == null) return;
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        HandGlow.upload(
                handExtract.getEffect());
        HandGlow.upload(
                handComposite.getEffect());
        handComposite.getEffect()
                .safeGetUniform("Bloom")
                .set(bloom);
        handExtract.process(0F);
        for (PostPass pass : blur)
            pass.process(0F);
        handComposite.process(0F);
        copyColor(output, main);
        // The game skips a blend it applied last.
        // Without this the first HUD shader
        // would replace the blend of the
        // vignette with its own.
        new BlendMode(GL11.GL_SRC_ALPHA,
                GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL14.GL_FUNC_ADD).apply();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        main.bindWrite(true);
    }

    /**
     * False when bloom is off or its shader
     * is broken.
     */
    boolean hasBloom() {
        return handExtract != null;
    }

    /**
     * False when pixel light is off or its
     * shader is broken.
     */
    boolean hasPixelLight() {
        return light != null;
    }

    /**
     * Forgets a failure too, so a fixed
     * resource pack works after a reload.
     */
    void reset() {
        close();
        failed = false;
    }

    void close() {
        passes.forEach(PostPass::close);
        if (handExtract != null)
            handExtract.close();
        if (handComposite != null)
            handComposite.close();
        targets.forEach(
                RenderTarget::destroyBuffers);
        passes.clear();
        blur.clear();
        targets.clear();
        output = null;
        extract = null;
        handExtract = null;
        handComposite = null;
        composite = null;
        light = null;
    }

    private boolean prepare(
            ResourceManager resources,
            RenderTarget main, boolean lit,
            boolean glowing,
            VisualQuality wanted) {
        if (failed) return false;
        if (composite != null &&
                lit == (light != null) &&
                glowing == (extract != null) &&
                quality == wanted
                && width == main.width &&
                height == main.height)
            return true;
        close();
        quality = wanted;
        if (width != main.width ||
                height != main.height)
            resized.run();
        width = main.width;
        height = main.height;
        try {
            build(resources, main, lit,
                    glowing);
            return true;
        } catch (IOException |
                 RuntimeException error) {
            Susu609Mod.LOGGER.error(
                    "Visual effects are off, " +
                            "their shaders " +
                            "could not be " +
                            "loaded",
                    error);
            close();
            failed = true;
            return false;
        }
    }

    private void build(
            ResourceManager resources,
            RenderTarget main, boolean lit,
            boolean glowing)
            throws IOException {
        RenderTarget blurred = glowing ?
                buildBloom(resources, main) :
                null;
        output = target(1);
        RenderTarget lightTarget = lit ?
                buildLight(resources, main) :
                null;
        PostPass last = pass(resources,
                "visual_composite", main,
                output);
        if (blurred != null) {
            buildHands(resources, main,
                    blurred);
            last.addAuxAsset("BloomSampler",
                    blurred::getColorTextureId,
                    blurred.width,
                    blurred.height);
        }
        if (lightTarget != null) {
            last.addAuxAsset("DepthSampler",
                    main::getDepthTextureId,
                    width, height);
            last.addAuxAsset("LightSampler",
                    lightTarget::getColorTextureId,
                    lightTarget.width,
                    lightTarget.height);
        }
        composite = last;
    }

    private RenderTarget buildBloom(
            ResourceManager resources,
            RenderTarget main)
            throws IOException {
        RenderTarget[] down = new RenderTarget[
                quality.bloomEnd -
                        VisualQuality.BLOOM_START +
                        1];
        for (int i = 0; i < down.length; i++) {
            down[i] = target(1 <<
                    (VisualQuality.BLOOM_START +
                            i));
            PostPass pass = pass(resources,
                    i == 0 ? "bloom_extract" :
                            "bloom_down",
                    i == 0 ? main : down[i - 1],
                    down[i]);
            if (i == 0) extract = pass;
        }
        extract.addAuxAsset("DepthSampler",
                main::getDepthTextureId,
                main.width, main.height);
        extract.addAuxAsset("BlockSampler",
                scene::blockTexture, 1, 1);
        RenderTarget blurred =
                down[down.length - 1];
        for (int i = down.length - 2; i >= 0;
             i--) {
            RenderTarget up = target(1 <<
                    (VisualQuality.BLOOM_START +
                            i));
            pass(resources, "bloom_up", blurred,
                    up)
                    .addAuxAsset(
                            "DetailSampler",
                            down[i]::getColorTextureId,
                            up.width,
                            up.height);
            blurred = up;
        }
        // Everything so far but extract.
        blur.addAll(passes.subList(1,
                passes.size()));
        return blurred;
    }

    /**
     * Not in passes: render does not run
     * these two.
     */
    private void buildHands(
            ResourceManager resources,
            RenderTarget main,
            RenderTarget blurred)
            throws IOException {
        handExtract = newPass(resources,
                "hand_extract", main,
                extract.outTarget);
        handComposite = newPass(resources,
                "hand_composite", main, output);
        for (PostPass pass : List.of(
                handExtract, handComposite))
            pass.addAuxAsset("DepthSampler",
                    main::getDepthTextureId,
                    width, height);
        handComposite.addAuxAsset(
                "BloomSampler",
                blurred::getColorTextureId,
                blurred.width, blurred.height);
    }

    /**
     * Half size is a quarter of the rays.
     * The composite finds the matching light
     * pixel again.
     */
    private RenderTarget buildLight(
            ResourceManager resources,
            RenderTarget main)
            throws IOException {
        RenderTarget result =
                target(quality.lightScale);
        light = pass(resources, "pixel_light",
                main, result);
        light.addAuxAsset("DepthSampler",
                main::getDepthTextureId, width,
                height);
        light.addAuxAsset("BlockSampler",
                scene::blockTexture, 1, 1);
        return result;
    }

    /**
     * @param divisor 1 = the full screen, 2
     *                = half its width and
     *                height
     */
    private RenderTarget target(int divisor) {
        RenderTarget target = new TextureTarget(
                Math.max(1, width / divisor),
                Math.max(1, height / divisor),
                false, Minecraft.ON_OSX);
        targets.add(target);
        target.setFilterMode(GL11.GL_LINEAR);
        return target;
    }

    private PostPass pass(
            ResourceManager resources,
            String shader, RenderTarget in,
            RenderTarget out)
            throws IOException {
        PostPass pass = newPass(resources,
                shader, in, out);
        passes.add(pass);
        return pass;
    }

    private static PostPass newPass(
            ResourceManager resources,
            String shader, RenderTarget in,
            RenderTarget out)
            throws IOException {
        PostPass pass = new PostPass(resources,
                Susu609Mod.MODID + ":" + shader,
                in, out);
        pass.setOrthoMatrix(
                new Matrix4f().setOrtho(0F,
                        out.width, 0F,
                        out.height, 0.1F,
                        1000F));
        return pass;
    }
}
