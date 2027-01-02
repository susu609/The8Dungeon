package net.susu609.the8dungeon.init;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.susu609.the8dungeon.Susu609Mod;
import net.susu609.the8dungeon.dungeon.DungeonLayout;
import net.susu609.the8dungeon.world.level.block.SignLintelBlock;
import net.susu609.the8dungeon.world.torch.ModUnlitTorchBlock;
import net.susu609.the8dungeon.world.torch.ModUnlitWallTorchBlock;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Toàn bộ đăng ký khối của mod nằm ở đây.
 * Đuốc vanilla (torch, wall_torch) cháy hết thì đổi thành torch_off / wall_torch_off.
 * Logic cháy nằm trong mixin ModBlockBehaviour; ở đây chỉ đăng ký hai khối đã tắt.
 */
public final class ModBlocksRegistry {

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, Susu609Mod.MODID);

    // Đuốc đã tắt: không sáng, không hạt
    public static final RegistryObject<Block> TORCH_OFF = BLOCKS.register("torch_off",
            () -> new ModUnlitTorchBlock(torchProperties(), ParticleTypes.SMOKE));
    public static final RegistryObject<Block> WALL_TORCH_OFF = BLOCKS.register("wall_torch_off",
            () -> new ModUnlitWallTorchBlock(torchProperties(), ParticleTypes.SMOKE));

    /**
     * One whole stone, cut from the same
     * rock as stone bricks.
     */
    public static final RegistryObject<Block>
            DRESSED_STONE =
            BLOCKS.register("dressed_stone",
                    () -> new Block(
                            BlockBehaviour.Properties.copy(
                                    Blocks.STONE_BRICKS)));

    /**
     * One lintel for every kind of room that
     * has an icon on the mini map.
     */
    public static final Map<DungeonLayout.Role, RegistryObject<Block>>
            LINTELS = registerLintels();

    private static Map<DungeonLayout.Role,
            RegistryObject<Block>> registerLintels() {
        Map<DungeonLayout.Role,
                RegistryObject<Block>>
                lintels = new EnumMap<>(
                DungeonLayout.Role.class);
        for (DungeonLayout.Role role :
                DungeonLayout.Role.values()) {
            if (role ==
                    DungeonLayout.Role.START ||
                    role ==
                            DungeonLayout.Role.NORMAL)
                continue;
            lintels.put(role, BLOCKS.register(
                    role.name().toLowerCase(
                            Locale.ROOT) +
                            "_lintel",
                    () -> new SignLintelBlock(
                            BlockBehaviour.Properties.copy(
                                    Blocks.STONE_BRICKS))));
        }
        return Collections.unmodifiableMap(
                lintels);
    }

    private ModBlocksRegistry() {}

    /** Thuộc tính giống đuốc vanilla, chỉ khác là không phát sáng. */
    private static BlockBehaviour.Properties torchProperties() {
        return BlockBehaviour.Properties.of()
                .noCollission()
                .instabreak()
                .lightLevel(state -> 0)
                .sound(SoundType.WOOD)
                .pushReaction(PushReaction.DESTROY);
    }

    /** Gọi một lần trong constructor của mod, với mod event bus. */
    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
    }
}
