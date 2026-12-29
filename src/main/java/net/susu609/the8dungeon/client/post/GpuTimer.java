package net.susu609.the8dungeon.client.post;

import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;

/**
 * Time the graphics card needs for one part
 * of a frame. The answer comes some frames
 * later, waiting for it would
 * slow the game down. Uses time stamps: only
 * one elapsed time query can run at once,
 * and F3 has that one.
 * Render thread only.
 */
final class GpuTimer {
    private static final int SLOTS = 8;

    private final int[] starts = new int[SLOTS];
    private final int[] ends = new int[SLOTS];
    private int written;
    private int read;
    private boolean running;

    void begin() {
        running =
                GL.getCapabilities().OpenGL33 &&
                        written - read < SLOTS;
        if (!running) return;
        if (starts[0] == 0) {
            GL15.glGenQueries(starts);
            GL15.glGenQueries(ends);
        }
        GL33.glQueryCounter(
                starts[written % SLOTS],
                GL33.GL_TIMESTAMP);
    }

    void end() {
        if (!running) return;
        GL33.glQueryCounter(
                ends[written % SLOTS],
                GL33.GL_TIMESTAMP);
        written++;
        running = false;
    }

    /**
     * Milliseconds of the oldest measured
     * frame, or -1 when no answer is ready.
     */
    double poll() {
        if (read == written) return -1;
        int slot = read % SLOTS;
        if (GL15.glGetQueryObjecti(ends[slot],
                GL15.GL_QUERY_RESULT_AVAILABLE) ==
                0) return -1;
        read++;
        return (GL33.glGetQueryObjecti64(
                ends[slot],
                GL15.GL_QUERY_RESULT)
                - GL33.glGetQueryObjecti64(
                starts[slot],
                GL15.GL_QUERY_RESULT)) / 1e6;
    }
}
