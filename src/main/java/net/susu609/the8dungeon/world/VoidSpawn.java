package net.susu609.the8dungeon.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;

@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class VoidSpawn {
    @SubscribeEvent
    public static void onCreateSpawn(LevelEvent.CreateSpawnPosition event) {
        if (!(event.getLevel() instanceof ServerLevel level) ||
                !isVoidWorld(level)) return;
        placePlatform(level);
        // Stand on the platform: y 64 is the
        // top of the block at y 63.
        event.getSettings().setSpawn(
                new BlockPos(0, 64, 0), 0f);
        event.setCanceled(
                true);   // vanilla must not
        // search for a spawn itself
    }

    /**
     * Flat world with the void biome; a normal
     * flat world keeps its vanilla spawn.
     */
    private static boolean isVoidWorld(
            ServerLevel level) {
        return level.getChunkSource()
                .getGenerator() instanceof FlatLevelSource
                && level.getBiome(BlockPos.ZERO)
                .is(Biomes.THE_VOID);
    }

    /**
     * 5x5 stone at y 63 around the origin.
     */
    private static void placePlatform(
            ServerLevel level) {
        BlockPos from = new BlockPos(-2, 63, -2);
        BlockPos to = new BlockPos(2, 63, 2);
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
    }
}