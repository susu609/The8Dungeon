package net.susu609.the8dungeon.replay;

import com.replaymod.core.ReplayMod;
import com.replaymod.core.utils.Utils;
import com.replaymod.recording.ReplayModRecording;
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
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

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
    private static final int NO_ID = -1;

    private static int recorder = NO_ID;
    private static ReplayHandler recorderOwner;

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

    /**
     * The player who recorded, or any player
     * if they are not there; null while the
     * world loads.
     */
    static Player recordedPlayer() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        if (mc.level.getEntity(
                recorderId()) instanceof Player player &&
                !(player instanceof CameraEntity))
            return player;
        for (Player player : mc.level.players())
            if (!(player instanceof CameraEntity)) return player;
        return null;
    }

    /**
     * Read from the file once per replay:
     * the camera asks every frame.
     */
    private static int recorderId() {
        if (recorderOwner == handler())
            return recorder;
        recorderOwner = handler();
        try {
            recorder = handler().getReplayFile()
                    .getMetaData().getSelfId();
        } catch (IOException e) {
            recorder = NO_ID;
            ReplayView.LOGGER.warn(
                    "Could not read who " +
                            "recorded this " +
                            "replay",
                    e);
        }
        return recorder;
    }

    static void freeCamera() {
        handler().spectateCamera();
    }

    /**
     * Looks through the eyes of the recorded
     * player. False if there is none.
     */
    static boolean lookThroughPlayer() {
        Player player = recordedPlayer();
        if (player == null) return false;
        handler().spectateEntity(player);
        return true;
    }

    /**
     * Position of the eyes.
     */
    static void placeCamera(Vec3 eyes,
                            float yaw,
                            float pitch) {
        CameraEntity camera =
                handler().getCameraEntity();
        if (camera == null) return;
        camera.setCameraPosition(eyes.x,
                eyes.y - camera.getEyeHeight(),
                eyes.z);
        camera.setCameraRotation(yaw, pitch, 0);
    }

    /**
     * The recording that runs now, or null.
     * Only to tell two recordings apart.
     */
    static Object recording() {
        return ReplayModRecording.instance.getConnectionEventHandler()
                .getPacketListener();
    }

    static void record(Packet<?> packet) {
        ReplayModRecording.instance.getConnectionEventHandler()
                .getPacketListener()
                .save(packet);
    }

    static double speed() {
        return sender().getReplaySpeed();
    }

    /**
     * A place on the time line, in
     * milliseconds.
     */
    record Mark(int time, String name) {
    }
}
