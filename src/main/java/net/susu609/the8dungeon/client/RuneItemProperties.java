package net.susu609.the8dungeon.client;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.init.ModItemsRegistry;
import net.susu609.the8dungeon.rune.RuneDefinition;
import net.susu609.the8dungeon.rune.RuneRegistry;
import net.susu609.the8dungeon.world.item.RuneItem;

/**
 * Predicate "susu609:rune": 0 = không có
 * NBT, n = Rune thứ n trong registry. Model
 * overrides dùng số này.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class RuneItemProperties {
    public static final ResourceLocation
            PREDICATE =
            ResourceLocation.fromNamespaceAndPath(
                    Susu609Mod.MODID, "rune");

    private RuneItemProperties() {
    }

    @SubscribeEvent
    public static void onClientSetup(
            FMLClientSetupEvent e) {
        e.enqueueWork(
                () -> ItemProperties.register(
                        ModItemsRegistry.RUNE.get(),
                        PREDICATE,
                        (stack, level, entity
                                , seed) -> {
                            RuneDefinition d =
                                    RuneItem.rune(
                                            stack);
                            return d == null ?
                                    0F :
                                    RuneRegistry.index(
                                            d.id()) +
                                            1;
                        }));
    }
}
