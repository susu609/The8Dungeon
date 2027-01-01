package net.susu609.the8dungeon.replay;

import com.replaymod.core.ReplayMod;
import com.replaymod.core.utils.Utils;
import com.replaymod.replay.ReplayHandler;
import com.replaymod.replay.ReplayModReplay;
import com.replaymod.replay.ReplaySender;
import com.replaymod.replay.camera.CameraEntity;
import com.replaymod.replay.gui.screen.GuiReplayViewer;
import com.replaymod.replay.handler.GuiHandler;
import com.replaymod.replaystudio.data.Marker;
import de.johni0702.minecraft.gui.container.GuiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Every call to Replay Mod (ReForgedPlay) is
 * in this class. Load it only after
 * {@link ReplayView#isInstalled()}: without
 * Replay Mod its imports do not exist.
 */
final class ReplayModBridge {
    static boolean isReplayList(Screen screen) {
        return GuiScreen.from(
                screen) instanceof GuiReplayViewer;
    }

    private ReplayModBridge() {
    }

    static void hideOwnButton(
            GuiEventListener widget) {
        if (widget instanceof GuiHandler.InjectedButton button)
            button.visible = false;
    }

    /** The replay being watched, or null.
     * Only to tell two replays apart. */
    static Object session() {
        return handler();
    }

    static Path folder() throws IOException {
        return ReplayMod.instance.folders.getReplayFolder();
    }

    static String nameOf(Path file) {
        return Utils.fileNameToReplayName(
                file.getFileName().toString());
    }

    /**
     * The file a recording gets when it is
     * renamed; Replay Mod escapes what a
     * file name cannot hold.
     */
    static Path fileFor(Path folder,
                        String name) {
        return Utils.replayNameToPath(folder,
                name);
    }

    static void start(Path file)
            throws IOException {
        ReplayModReplay.instance.startReplay(
                file.toFile());
    }

    /** Shows or hides the controls of Replay
     *  Mod itself. */
    static void showOwnControls(boolean show) {
        var overlay = handler().getOverlay();
        overlay.setMouseVisible(
                false);   // before hiding: a
        // hidden overlay cannot close its
        // screen
        overlay.setVisible(show);
        overlay.setMouseVisible(show);
    }

    private static ReplayHandler handler() {
        return ReplayModReplay.instance.getReplayHandler();
    }

    private static ReplaySender sender() {
        return handler().getReplaySender();
    }

    /** 0 pauses. */
    static void setSpeed(double speed) {
        sender().setReplaySpeed(speed);
    }

    static int time() {
        return Math.min(
                sender().currentTimeStamp(),
                duration());
    }

    static int duration() {
        return handler().getReplayDuration();
    }

    static boolean isPaused() {
        return sender().paused();
    }

    /** Going back, or far ahead, loads the
     * world again: Replay Mod closes the
     * screen and pauses. */
    static void jump(int time) {
        handler().doJump(Math.max(0,
                Math.min(duration(), time)),
                true);
    }

    static List<Mark> marks() {
        List<Mark> marks = new ArrayList<>();
        try {
            for (Marker marker :
                    handler().getReplayFile()
                    .getMarkers().or(Set.of()))
                marks.add(new Mark(
                        marker.getTime(),
                        marker.getName() ==
                                null ? "" :
                                marker.getName()));
        } catch (IOException e) {
            ReplayView.LOGGER.warn(
                    "Could not read the " +
                            "markers of this " +
                            "replay", e);
        }
        return marks;
    }

    static boolean isFreeCamera() {
        return handler().getSpectatedUUID() == null;
    }

    private static Entity recordedPlayer() {
        Minecraft mc = Minecraft.getInstance();
        try {
            int id = handler().getReplayFile()
                    .getMetaData().getSelfId();
            if (mc.level.getEntity(
                    id) instanceof Player player &&
                    !(player instanceof CameraEntity)) return player;
        } catch (IOException e) {
            ReplayView.LOGGER.warn(
                    "Could not read who " +
                            "recorded this " +
                            "replay", e);
        }
        for (Player player : mc.level.players())
            if (!(player instanceof CameraEntity)) return player;
        return null;
    }

    static void freeCamera() {
        handler().spectateCamera();
    }

    /**
     * Looks through the eyes of the player
     * who recorded, or of any player if they
     * are not loaded.
     * False while no player is there.
     */
    static boolean followPlayer() {
        Entity target = recordedPlayer();
        if (target == null) return false;
        handler().spectateEntity(target);
        return true;
    }

    /**
     * A place on the time line, in
     * milliseconds.
     */
    record Mark(int time, String name) {
    }
}
