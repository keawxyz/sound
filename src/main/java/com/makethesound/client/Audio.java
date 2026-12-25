package com.makethesound.client;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.TargetDataLine;
import java.io.ByteArrayOutputStream;

public final class Audio {
    public static final int RATE = 44100;
    private static final AudioFormat FORMAT = new AudioFormat(RATE, 16, 1, true, false);
    private static final int MAX_BYTES = RATE * 2 * 4; // 4 seconds

    private static Clip clip;

    public static void play(float[] s) {
        stop();
        if (s == null || s.length == 0) return;
        float peak = 0.001f;
        for (float v : s) peak = Math.max(peak, Math.abs(v));
        float gain = Math.min(8f, 0.8f / peak);
        byte[] b = new byte[s.length * 2];
        for (int i = 0; i < s.length; i++) {
            int v = (int) (Math.max(-1f, Math.min(1f, s[i] * gain)) * 32767);
            b[i * 2] = (byte) v;
            b[i * 2 + 1] = (byte) (v >> 8);
        }
        try {
            clip = AudioSystem.getClip();
            clip.open(FORMAT, b, 0, b.length);
            clip.start();
        } catch (Exception e) {
            System.err.println("[makethesound] playback: " + e);
        }
    }

    /** Position of the current playback from 0 to 1, or -1 when nothing plays. */
    public static float progress() {
        Clip c = clip;
        if (c == null || !c.isRunning()) return -1;
        return c.getFramePosition() / (float) c.getFrameLength();
    }

    public static void stop() {
        if (clip != null) {
            clip.close();
            clip = null;
        }
    }

    public static final class Recorder {
        private final TargetDataLine line;
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private volatile boolean running = true;
        private volatile float[] samples = new float[0];
        private final Thread thread;

        public Recorder() throws Exception {
            line = AudioSystem.getTargetDataLine(FORMAT);
            line.open(FORMAT);
            line.start();
            thread = new Thread(() -> {
                byte[] buf = new byte[2048];
                while (running && bytes.size() < MAX_BYTES) {
                    int n = line.read(buf, 0, buf.length);
                    if (n > 0) {
                        bytes.write(buf, 0, n);
                        samples = decode(bytes.toByteArray());
                    }
                }
                running = false;
                line.stop();
                line.close();
            }, "makethesound-mic");
            thread.setDaemon(true);
            thread.start();
        }

        private static float[] decode(byte[] b) {
            float[] out = new float[b.length / 2];
            for (int i = 0; i < out.length; i++) {
                out[i] = (short) ((b[i * 2] & 0xff) | (b[i * 2 + 1] << 8)) / 32768f;
            }
            return out;
        }

        public boolean isRunning() {
            return running;
        }

        public float[] samples() {
            return samples;
        }

        public float[] finish() {
            running = false;
            try {
                thread.join(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return samples;
        }
    }
}
