package net.susu609.the8dungeon.autoplay;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.susu609.the8dungeon.event.DerivedStatHandler;
import net.susu609.the8dungeon.init.ModAttributesRegistry;

/**
 * What a bot starts a run with. To measure an item or a stat, compare BASIC with a copy that
 * differs in that one thing.
 *
 * @param reactionTicks ticks a target must stay in reach before the bot swings
 */
public record BotProfile(String id, double str, double dex, double con, double intel,
                         double spd, double cha, double lck, Item weapon, int reactionTicks) {

    /** A new character: every stat 5 (20 HP), one stone sword, no armor, no traits. */
    public static final BotProfile BASIC =
            new BotProfile("basic", 5, 5, 5, 5, 5, 5, 5, Items.STONE_SWORD, 5);

    void applyTo(ServerPlayer player) {
        setStat(player, ModAttributesRegistry.STR.get(), str);
        setStat(player, ModAttributesRegistry.DEX.get(), dex);
        setStat(player, ModAttributesRegistry.CON.get(), con);
        setStat(player, ModAttributesRegistry.INT.get(), intel);
        setStat(player, ModAttributesRegistry.SPD.get(), spd);
        setStat(player, ModAttributesRegistry.CHA.get(), cha);
        setStat(player, ModAttributesRegistry.LCK.get(), lck);
        DerivedStatHandler.updateDerivedStats(player);
        player.setHealth(player.getMaxHealth());
        player.getInventory().selected = 0;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
    }

    private static void setStat(ServerPlayer player, Attribute stat, double value) {
        AttributeInstance instance = player.getAttribute(stat);
        if (instance != null) instance.setBaseValue(value);
    }
}
