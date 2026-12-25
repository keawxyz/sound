package com.makethesound.client;

import com.makethesound.Gate;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.Locale;

public class SoundScreen extends Screen {
    private static final int W = 200, H = 210;

    private final String heading;
    private final float[] target;
    private final Runnable onPass;

    private Audio.Recorder recorder;
    private float[] mine;
    private double score = -1;
    private String error;
    private boolean playingMine;
    private ButtonWidget left, right;

    public SoundScreen(String heading, float[] target, Runnable onPass) {
        super(Text.literal(heading));
        this.heading = heading;
        this.target = target;
        this.onPass = onPass;
    }

    @Override
    protected void init() {
        int x = (width - W) / 2 + 6, y = (height - H) / 2;
        left = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> onTop())
                .dimensions(x, y + H - 46, W - 12, 20).build());
        right = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> onBottom())
                .dimensions(x, y + H - 24, W - 12, 20).build());
        refresh();
    }

    private boolean passed() {
        return score >= MakeTheSoundClient.passScore;
    }

    private void refresh() {
        left.visible = recorder == null;
        left.setMessage(Text.literal(passed() ? "My take" : "Replay"));
        right.setMessage(Text.literal(recorder != null ? "Stop" : passed() ? "Continue" : "Record"));
    }

    private void onTop() {
        playingMine = passed();
        Audio.play(playingMine ? mine : target);
    }

    private void onBottom() {
        if (recorder != null) {
            finishRecording();
        } else if (passed()) {
            Audio.stop();
            Gate.busy = false;
            client.setScreen(null);
            onPass.run();
        } else {
            Audio.stop();
            mine = null;
            score = -1;
            error = null;
            try {
                recorder = new Audio.Recorder();
            } catch (Exception e) {
                System.err.println("[makethesound] mic: " + e);
                error = "No microphone! (Esc, then K to turn off)";
            }
            refresh();
        }
    }

    private void finishRecording() {
        mine = recorder.finish();
        recorder = null;
        score = Scorer.score(target, mine);
        refresh();
    }

    @Override
    public void tick() {
        if (recorder != null && !recorder.isRunning()) finishRecording();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        int x = (width - W) / 2, y = (height - H) / 2;
        context.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xFF000000);
        context.fill(x, y, x + W, y + H, 0xFFC6C6C6);
        super.render(context, mouseX, mouseY, delta);

        centre(context, heading, y + 6, 0xFF404040);
        float progress = Audio.progress();
        label(context, "Target", target, x, y + 18);
        wave(context, target, x + 6, y + 29, 0xFF7FC4E8, playingMine ? -1 : progress);
        float[] shown = recorder != null ? recorder.samples() : mine;
        label(context, "Your recording", shown, x, y + 82);
        wave(context, shown, x + 6, y + 93, 0xFFE0B860, playingMine ? progress : -1);

        if (error != null) {
            centre(context, error, y + 148, 0xFFAA0000);
        } else if (recorder != null) {
            centre(context, "Make the sound!", y + 148, 0xFF404040);
        } else if (score >= 0) {
            int colour = passed() ? 0xFF1E7A1E : 0xFFAA0000;
            centre(context, String.format(Locale.ROOT, "%.1f%%", score), y + 144, colour);
            centre(context, passed() ? "PASS" : "TRY AGAIN", y + 154, colour);
        }
    }

    private void centre(DrawContext context, String text, int y, int colour) {
        context.drawText(textRenderer, text, (width - textRenderer.getWidth(text)) / 2, y, colour, false);
    }

    private void label(DrawContext context, String name, float[] s, int x, int y) {
        context.drawText(textRenderer, name, x + 6, y, 0xFF404040, false);
        if (s == null || s.length == 0) return;
        String time = String.format(Locale.ROOT, "%.1fs", s.length / (float) Audio.RATE);
        context.drawText(textRenderer, time, x + W - 6 - textRenderer.getWidth(time), y, 0xFF404040, false);
    }

    private void wave(DrawContext context, float[] s, int x, int y, int colour, float playhead) {
        int w = W - 12, h = 48, mid = y + h / 2;
        context.fill(x, y, x + w, y + h, 0xFF555555);
        context.fill(x, mid, x + w, mid + 1, 0xFF777777);
        if (s != null && s.length > 0) {
            float peak = 0.15f; // keeps background noise small
            for (float v : s) peak = Math.max(peak, Math.abs(v));
            for (int i = 0; i < w; i++) {
                int from = (int) ((long) i * s.length / w), to = (int) ((long) (i + 1) * s.length / w);
                float max = 0;
                for (int j = from; j < to; j++) max = Math.max(max, Math.abs(s[j]));
                int half = (int) (max / peak * (h / 2 - 2));
                if (half > 0) context.fill(x + i, mid - half, x + i + 1, mid + half, colour);
            }
        }
        if (playhead >= 0) {
            int px = x + (int) (Math.min(1f, playhead) * (w - 1));
            context.fill(px, y, px + 1, y + h, 0xFFFFFF55);
        }
    }

    @Override
    public void removed() {
        if (recorder != null) recorder.finish();
        recorder = null;
        Audio.stop();
        Gate.busy = false;
    }
}
