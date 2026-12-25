package net.susu609.the8dungeon.dungeon;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;

/**
 * Lệnh thử nhanh:
 * /dungeon build [seed]
 * Vị trí cố định: phòng vào ở chunk (0, 0), sàn ở y = 0, bất kể người chơi đứng đâu.
 * Không có seed thì lấy ngẫu nhiên và in seed ra để chạy lại được.
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class DungeonCommand {

    private DungeonCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("dungeon").requires(source -> source.hasPermission(2)).then(Commands.literal("build").executes(ctx -> run(ctx.getSource(), System.nanoTime())).then(Commands.argument("seed", LongArgumentType.longArg()).executes(ctx -> run(ctx.getSource(), LongArgumentType.getLong(ctx, "seed"))))));
    }

    private static int run(CommandSourceStack source, long seed) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (source.getLevel().dimension() != Level.OVERWORLD) {
            source.sendFailure(Component.translatable("commands.susu609.dungeon.overworld_only"));
            return 0;
        }
        DungeonLayout layout;
        try {
            layout = DungeonService.build(source.getLevel(), seed);
        } catch (IllegalStateException | IllegalArgumentException e) {
            source.sendFailure(Component.translatable("commands.susu609.dungeon.failed", e.getMessage()));
            return 0;
        }

        // A new dungeon is a new run: nobody stays fallen from the old one.
        DungeonView view = DungeonView.of(source.getLevel());
        if (view != null) FallenPlayers.reviveAll(source.getLevel(), view, null);

        // build đã lưu seed và trạng thái phòng; báo cho mọi client để minimap vẽ lại theo layout mới.
        for (ServerPlayer member : source.getServer().getPlayerList().getPlayers())
            DungeonSync.sendSnapshot(member);

        // Đưa người chơi vào giữa phòng vào, đứng trên sàn.
        Vec3 p = DungeonService.startPos(layout);
        player.teleportTo(p.x, p.y, p.z);

        source.sendSuccess(() -> Component.translatable("commands.susu609.dungeon.built", seed, layout.rooms().size(), layout.deadEndCount()), true);
        return 1;
    }
}
