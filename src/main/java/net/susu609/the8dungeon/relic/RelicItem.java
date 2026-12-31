package net.susu609.the8dungeon.relic;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.susu609.the8dungeon.keyword.KeywordText;
import net.susu609.the8dungeon.stat.EntityResources;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A Relic: right click runs its effect, costs one durability and starts the recharge.
 * <p>
 * Two recharge kinds: by time (vanilla white cooldown) or by cleared rooms (green, see RelicCharge).
 * What the Relic does lives in its own class, passed here as {@link Effect}.
 */
public class RelicItem extends Item {

    /** False: nothing happened, so nothing is spent. */
    @FunctionalInterface
    public interface Effect {
        boolean activate(ServerPlayer player);
    }

    private final int rooms;
    private final int cooldownTicks;
    private final Effect effect;
    private final Object[] descArgs;
    /**
     * Null: a click runs the Relic at once.
     */
    private AimZone aimZone;

    private RelicItem(int uses, int rooms, int cooldownTicks, Effect effect, Object... descArgs) {
        super(new Properties().durability(uses).setNoRepair());
        this.rooms = rooms;
        this.cooldownTicks = cooldownTicks;
        this.effect = effect;
        this.descArgs = descArgs;
    }

    /** descArgs fill the numbers of the "desc" translation. */
    public static RelicItem byTime(int uses, int cooldownTicks, Effect effect, Object... descArgs) {
        return new RelicItem(uses, 0, cooldownTicks, effect, descArgs);
    }

    public static RelicItem byRooms(int uses, int rooms, Effect effect, Object... descArgs) {
        return new RelicItem(uses, rooms, 0, effect, descArgs);
    }

    /**
     * Shows this zone before the Relic runs:
     * click twice, or hold and let go
     * (client RelicAiming).
     */
    public RelicItem aimed(AimZone zone) {
        aimZone = zone;
        return this;
    }

    public @Nullable AimZone aimZone() {
        return aimZone;
    }

    /** Every registered Relic. */
    public static List<RelicItem> all() {
        return ModItemsRegistry.ITEMS.getEntries().stream().map(entry -> entry.get())
                .filter(RelicItem.class::isInstance).map(RelicItem.class::cast).toList();
    }

    /** Rooms to clear for a full charge; 0 for a Relic that recharges by time. */
    public int rooms() {
        return rooms;
    }

    /** Short text above the hotbar. */
    static void tell(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("relic.susu609." + key, args), true);
    }

    /** Tells the player why the Relic did not work. Returns false to end an Effect. */
    static boolean refuse(ServerPlayer player, String reason) {
        tell(player, reason);
        return false;
    }

    /** Takes the mana, or refuses. */
    static boolean payMana(ServerPlayer player, float cost) {
        return EntityResources.consumeMana(player, cost) || refuse(player, "no_mana");
    }

    /** Takes the stamina, or refuses. */
    static boolean payStamina(ServerPlayer player, float cost) {
        return EntityResources.consumeStamina(player, cost) || refuse(player, "no_stamina");
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player,
                                                           @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int left = RelicCharge.roomsLeft(stack);
        if (left > 0) {
            if (player instanceof ServerPlayer sp) tell(sp, "not_charged", left);
            return InteractionResultHolder.fail(stack);
        }
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.consume(stack);
        if (!effect.activate(sp)) return InteractionResultHolder.fail(stack);
        spend(sp, stack, hand);
        return InteractionResultHolder.success(stack);
    }

    private void spend(ServerPlayer player, ItemStack stack, InteractionHand hand) {
        if (cooldownTicks > 0) player.getCooldowns().addCooldown(this, cooldownTicks);
        RelicCharge.empty(stack);
        stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tip,
                                @NotNull TooltipFlag flag) {
        tip.add(KeywordText.style(
                Component.translatable(
                        getDescriptionId() +
                                ".desc",
                        descArgs),
                ChatFormatting.GRAY));
        tip.add(KeywordText.style(
                rechargeLine(stack),
                ChatFormatting.GRAY));
    }

    private Component rechargeLine(
            ItemStack stack) {
        if (rooms == 0)
            return Component.translatable(
                    "relic.susu609" +
                            ".recharge_time",
                    cooldownTicks / 20.0);
        return Component.translatable(
                "relic.susu609.recharge_rooms",
                rooms - RelicCharge.roomsLeft(stack), rooms);
    }

    @Override
    public boolean isEnchantable(@NotNull ItemStack stack) {
        return false;
    }

    @Override
    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        return false;
    }

    /** Charging changes the NBT; that must not replay the equip animation. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !oldStack.is(newStack.getItem());
    }
}
