package net.susu609.the8dungeon.datagen;

import net.minecraft.data.DataGenerator;
import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;

/**
 * Điểm vào của runData: Forge bắn
 * GatherDataEvent trên MOD bus, ta gắn
 * provider vào.
 */
@Mod.EventBusSubscriber(
        modid = Susu609Mod.MODID,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModDataGenerators {
    private ModDataGenerators() {
    }

    @SubscribeEvent
    public static void gatherData(
            GatherDataEvent event) {
        DataGenerator gen =
                event.getGenerator();
        gen.addProvider(event.includeClient(),
                new RuneTextureProvider(
                        gen.getPackOutput()));
    }
}
