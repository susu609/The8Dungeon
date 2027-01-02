package net.susu609.the8dungeon.init;

import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.relic.*;
import net.susu609.the8dungeon.world.combat.SlowedTime;

/** Toàn bộ đăng ký item của mod nằm ở đây. */
public final class ModItemsRegistry {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, Susu609Mod.MODID);

    // Đuốc đã tắt: đặt được trên sàn (torch_off) hoặc gắn tường (wall_torch_off)
    public static final RegistryObject<Item> TORCH_OFF = ITEMS.register("torch_off",
            () -> new StandingAndWallBlockItem(ModBlocksRegistry.TORCH_OFF.get(),
                    ModBlocksRegistry.WALL_TORCH_OFF.get(), new Item.Properties(), Direction.DOWN));

    public static final RegistryObject<Item>
            DRESSED_STONE =
            ITEMS.register("dressed_stone",
                    () -> new BlockItem(
                            ModBlocksRegistry.DRESSED_STONE.get(),
                            new Item.Properties()));

    static {
        ModBlocksRegistry.LINTELS.values()
                .forEach(
                        lintel -> ITEMS.register(
                                lintel.getId()
                                        .getPath(),
                                () -> new BlockItem(
                                        lintel.get(),
                                        new Item.Properties())));
    }

    // Một item cho mọi Rune; Rune cụ thể nằm
    // trong NBT (xem RuneItem).
    public static final RegistryObject<Item>
            RUNE = ITEMS.register("rune",
            () -> new net.susu609.the8dungeon.world.item.RuneItem(
                    new Item.Properties()));

    // Relics: uses, recharge (ticks or rooms), effect, numbers of the description.
    // One that aims or covers an area also
    // gets aimed(...), which shows it before
    // use.
    public static final RegistryObject<Item> EMBER_WAND = ITEMS.register("ember_wand",
            () -> RelicItem.byTime(40, 40,
                            EmberWand::activate,
                            EmberWand.BURN_STACKS,
                            EmberWand.MANA)
                    .aimed(AimZone.line(
                            EmberWand.RANGE)));
    public static final RegistryObject<Item> IRON_HOOK = ITEMS.register("iron_hook",
            () -> RelicItem.byTime(25, 100,
                            IronHook::activate,
                            IronHook.RANGE,
                            IronHook.STAMINA,
                            IronHook.STUN_TICKS / 20.0)
                    .aimed(AimZone.line(
                                    IronHook.RANGE)
                            .onlyFor(
                                    IronHook::canPull)));
    public static final RegistryObject<Item> RUSTY_BELL = ITEMS.register("rusty_bell",
            () -> RelicItem.byRooms(8, 1,
                            RustyBell::activate,
                            RustyBell.RADIUS,
                            RustyBell.STUN_NEAR / 20.0,
                            RustyBell.STUN_FAR / 20.0,
                            RustyBell.SLOW_NEAR / 20.0,
                            RustyBell.SLOW_FAR / 20.0,
                            RustyBell.SLOW_PERCENT)
                    .aimed(AimZone.circle(
                            RustyBell.RADIUS)));
    public static final RegistryObject<Item> DICE_6 = ITEMS.register("dice_6",
            () -> RelicItem.byRooms(3, 3, Dice6::activate));
    public static final RegistryObject<Item> CRACKED_HOURGLASS = ITEMS.register("cracked_hourglass",
            () -> RelicItem.byRooms(3, 3,
                    CrackedHourglass::activate,
                    CrackedHourglass.SECONDS,
                    SlowedTime.SLOW_PERCENT));
    public static final RegistryObject<Item> WORN_WHETSTONE = ITEMS.register("worn_whetstone",
            () -> RelicItem.byRooms(3, 3, WornWhetstone::activate, WornWhetstone.BLEEDING_STACKS));
    public static final RegistryObject<Item> SWIFTSTEP_BOOTS = ITEMS.register("swiftstep_boots",
            () -> RelicItem.byRooms(5, 2, SwiftstepBoots::activate, SwiftstepBoots.BONUS_PERCENT,
                    SwiftstepBoots.SECONDS));
    public static final RegistryObject<Item> POCKET_MIRROR = ITEMS.register("pocket_mirror",
            () -> RelicItem.byRooms(8, 1,
                    PocketMirror::activate,
                    PocketMirror.TICKS / 20.0));

    private ModItemsRegistry() {}

    /** Gọi một lần trong constructor của mod, với mod event bus. */
    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        bus.addListener(ModItemsRegistry::onCreativeTabs);
    }

    private static void onCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {

        }
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(TORCH_OFF.get());
        }
    }
}
