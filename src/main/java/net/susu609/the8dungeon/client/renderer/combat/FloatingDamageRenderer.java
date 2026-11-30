package net.susu609.the8dungeon.client.renderer.combat;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor.ARGB32;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.Locale;

public final class FloatingDamageRenderer {

    public static final float RISE_HEIGHT = 1.4F;
    public static final float SWAY_AMPLITUDE = 0.25F;
    public static final float SWAY_CYCLES = 1.0F;
    public static final float TEXT_SCALE = 0.035F;
    public static final float FADE_START = 0.65F;

    public static final int DAMAGE_COLOR = 0xFF5555;

    private FloatingDamageRenderer() {
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffer, EntityRenderDispatcher dispatcher, Font font, float damage, float age, float lifetime, float height, int sequence) {

        if (lifetime <= 0.0F || damage <= 0.0F) return;
        if (age < 0.0F || age >= lifetime) return;

        float progress = age / lifetime;

        String text = formatDamage(damage);

        float rise = calculateRise(progress);
        float sway = calculateSway(progress, sequence);
        float scale = calculateScale(progress);

        int alpha = calculateAlpha(progress);

        if (alpha < 8) return;

        poseStack.pushPose();

        // Vị trí phía trên entity.
        poseStack.translate(0.0F, height + rise, 0.0F);

        // Luôn hướng về camera.
        poseStack.mulPose(dispatcher.cameraOrientation());

        // Lắc qua trái và phải theo góc nhìn.
        poseStack.translate(sway, 0.0F, 0.0F);

        poseStack.scale(-scale, -scale, scale);

        int textColor = (alpha << 24) | DAMAGE_COLOR;
        int outlineColor = getDarkColor(textColor);

        FormattedCharSequence formattedText = Component.literal(text).getVisualOrderText();

        font.drawInBatch8xOutline(formattedText, -font.width(formattedText) / 2.0F, 0.0F, textColor, outlineColor, poseStack.last().pose(), buffer, LightTexture.FULL_BRIGHT);

        poseStack.popPose();
    }

    private static int getDarkColor(int color) {
        int red = (int) (ARGB32.red(color) * 0.4F);
        int green = (int) (ARGB32.green(color) * 0.4F);
        int blue = (int) (ARGB32.blue(color) * 0.4F);

        return ARGB32.color(ARGB32.alpha(color), red, green, blue);
    }

    private static float calculateRise(float progress) {
        return progress * RISE_HEIGHT;
    }

    private static float calculateSway(float progress, int sequence) {

        float direction = sequence % 2 == 0 ? 1.0F : -1.0F;

        return Mth.sin(progress * Mth.TWO_PI * SWAY_CYCLES) * SWAY_AMPLITUDE * direction;
    }

    private static float calculateScale(float progress) {

        float pop = 1.0F + 0.45F * (float) Math.exp(-progress * 12.0F);

        return TEXT_SCALE * pop;
    }

    private static int calculateAlpha(float progress) {

        float fade = Mth.clamp((progress - FADE_START) / (1.0F - FADE_START), 0.0F, 1.0F);

        return (int) (255.0F * (1.0F - fade));
    }

    private static String formatDamage(float damage) {

        if (damage == (int) damage) {
            return Integer.toString((int) damage);
        }

        return String.format(Locale.ROOT, "%.1f", damage);
    }
}