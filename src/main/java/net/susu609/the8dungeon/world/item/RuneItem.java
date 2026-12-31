package net.susu609.the8dungeon.world.item;

import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.client.renderer.item.RuneItemRenderer;
import net.susu609.the8dungeon.datagen.RuneDescriber;
import net.susu609.the8dungeon.keyword.KeywordText;
import net.susu609.the8dungeon.rune.RuneDefinition;
import net.susu609.the8dungeon.rune.RuneRegistry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * MỘT item cho mọi Rune; Rune cụ thể nằm
 * trong NBT {"rune":"might"}.
 * Hình: RuneItemRenderer vẽ phẳng 2D.
 */
public class RuneItem extends Item {
    public static final String TAG = "rune";

    public RuneItem(Properties p) {
        super(p.stacksTo(1));
    }

    public static ItemStack of(Item item,
                               String runeId) {
        ItemStack s = new ItemStack(item);
        s.getOrCreateTag()
                .putString(TAG, runeId);
        return s;
    }

    @Nullable
    public static RuneDefinition rune(
            ItemStack s) {
        if (s.hasTag()) {
            assert s.getTag() != null;
            return RuneRegistry.get(
                    s.getTag().getString(TAG));
        } else {
            return null;
        }
    }

    @Override
    public void initializeClient(
            Consumer<IClientItemExtensions> consumer) {
        consumer.accept(
                new IClientItemExtensions() {
                    @Override
                    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                        return RuneItemRenderer.get();
                    }
                });
    }

    @Override
    public @NotNull Component getName(
            @NotNull ItemStack s) {
        RuneDefinition d = rune(s);
        return d == null ? super.getName(s)
                :
                Component.translatableWithFallback(
                        "rune." +
                                Susu609Mod.MODID +
                                "." + d.id(),
                        d.name());
    }

    @Override
    public void appendHoverText(
            @NotNull ItemStack s,
            @Nullable Level level,
            @NotNull List<Component> tip,
            @NotNull TooltipFlag flag) {

        RuneDefinition d = rune(s);

        if (d != null) {
            tip.add(KeywordText.style(
                    RuneDescriber.describe(d),
                    ChatFormatting.GRAY));
        }
    }
}
