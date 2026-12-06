package net.susu609.the8dungeon.init;

import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.world.inventory.ShopSellMenu;

/** Container menus of the mod. */
public final class ModMenusRegistry {
    public static final DeferredRegister<MenuType<?>>
            MENUS = DeferredRegister.create(
            ForgeRegistries.MENU_TYPES,
            Susu609Mod.MODID);

    /** Extra data: merchant entity id. */
    public static final RegistryObject<
            MenuType<ShopSellMenu>> SHOP_SELL =
            MENUS.register("shop_sell",
                    () -> IForgeMenuType.create(
                            ShopSellMenu::new));

    private ModMenusRegistry() {
    }

    public static void register(IEventBus bus) {
        MENUS.register(bus);
    }
}
