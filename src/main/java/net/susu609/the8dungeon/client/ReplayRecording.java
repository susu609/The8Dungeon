package net.susu609.the8dungeon.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.susu609.the8dungeon.Susu609Mod;

import java.lang.reflect.Method;

/**
 * Lets the config of this mod decide if Replay Mod records a play session. Replay Mod records
 * every world by default. It is reached by reflection, so the game also runs without it.
 */
@Mod.EventBusSubscriber(modid = Susu609Mod.MODID, value = Dist.CLIENT)
public final class ReplayRecording {
    public static final String CONFIG_FILE = "susu609-replay.toml";
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue ENABLED;

    private static final String REPLAY_MOD_ID = "replaymod";
    private static final String[] SETTINGS = {"RECORD_SINGLEPLAYER", "RECORD_SERVER"};
    /** Value Replay Mod was last told; null before the first time. */
    private static Boolean applied;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("replay");
        ENABLED = b.comment("Record play sessions with Replay Mod (ReForgedPlay), if it is installed.",
                        "Takes effect the next time a world is opened")
                .define("enabled", false);
        b.pop();
        SPEC = b.build();
    }

    private ReplayRecording() {
    }

    /** Replay Mod reads its settings while a world is joined, so they are set before that. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || Minecraft.getInstance().level != null) return;
        if (!SPEC.isLoaded() || ENABLED.get().equals(applied)) return;
        applied = ENABLED.get();
        if (ModList.get().isLoaded(REPLAY_MOD_ID)) setRecording(applied);
    }

    private static void setRecording(boolean enabled) {
        try {
            Class<?> replayMod = Class.forName("com.replaymod.core.ReplayMod");
            Object registry = replayMod.getMethod("getSettingsRegistry")
                    .invoke(replayMod.getField("instance").get(null));
            Method set = registry.getClass().getMethod("set",
                    Class.forName("com.replaymod.core.SettingsRegistry$SettingKey"), Object.class);
            Class<?> settings = Class.forName("com.replaymod.recording.Setting");
            for (String name : SETTINGS) set.invoke(registry, settings.getField(name).get(null), enabled);
        } catch (ReflectiveOperationException e) {
            Susu609Mod.LOGGER.warn("Could not change the recording settings of Replay Mod", e);
        }
    }
}
