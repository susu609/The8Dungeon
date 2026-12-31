package net.susu609.the8dungeon.autoplay;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;

/**
 * /autoplay start [runs] [seed] and /autoplay stop. Replaces the current dungeon while it runs.
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID)
public final class AutoPlayCommand {
    private static final int MAX_RUNS = 1000;
    private static final long DEFAULT_SEED = 1L;

    private AutoPlayCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("autoplay").requires(s -> s.hasPermission(2))
                .then(Commands.literal("start").executes(c -> start(c.getSource(), 1, DEFAULT_SEED))
                        .then(Commands.argument("runs", IntegerArgumentType.integer(1, MAX_RUNS))
                                .executes(c -> start(c.getSource(),
                                        IntegerArgumentType.getInteger(c, "runs"), DEFAULT_SEED))
                                .then(Commands.argument("seed", LongArgumentType.longArg())
                                        .executes(c -> start(c.getSource(),
                                                IntegerArgumentType.getInteger(c, "runs"),
                                                LongArgumentType.getLong(c, "seed"))))))
                .then(Commands.literal("stop").executes(c -> stop(c.getSource()))));
    }

    private static int start(CommandSourceStack source, int runs, long seed) {
        if (!AutoPlay.start(source.getServer(), BotProfile.BASIC, runs, seed)) {
            source.sendFailure(Component.translatable("commands.susu609.autoplay.busy"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.susu609.autoplay.started", runs, seed), true);
        return 1;
    }

    private static int stop(CommandSourceStack source) {
        if (AutoPlay.stop()) return 1;   // the session reports its own result
        source.sendFailure(Component.translatable("commands.susu609.autoplay.idle"));
        return 0;
    }
}
