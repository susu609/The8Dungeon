package net.susu609.the8dungeon.world.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.datagen.RuneDescriber;
import net.susu609.the8dungeon.rune.RuneDefinition;
import net.susu609.the8dungeon.rune.RuneRegistry;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * MỘT item cho mọi Rune; Rune cụ thể nằm
 * trong NBT {"rune":"might"}.
 * Hình: model gốc chọn model con qua
 * predicate "susu609:rune" = vị trí trong
 * RuneRegistry + 1.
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
        return s.hasTag() ? RuneRegistry.get(
                s.getTag().getString(TAG)) :
                null;
    }

    @Override
    public Component getName(ItemStack s) {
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
    public void appendHoverText(ItemStack s,
                                @Nullable Level level,
                                List<Component> tip,
                                TooltipFlag flag) {
        RuneDefinition d = rune(s);
        if (d != null)
            tip.add(Component.translatableWithFallback(
                    "rune." + Susu609Mod.MODID +
                            "." + d.id() +
                            ".tooltip",
                    RuneDescriber.describe(d,
                            false)));
    }
}
