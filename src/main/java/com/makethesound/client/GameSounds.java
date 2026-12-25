package com.makethesound.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.Sound;
import net.minecraft.client.sound.WeightedSoundSet;
import net.minecraft.resource.Resource;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.random.Random;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.libc.LibCStdlib;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;

/** Reads the real game sound (respects resource packs) as mono 44.1 kHz. */
public final class GameSounds {
    public static float[] load(SoundEvent event) {
        try {
            MinecraftClient client = MinecraftClient.getInstance();
            WeightedSoundSet set = client.getSoundManager().get(event.id());
            if (set == null) return null;
            Sound sound = set.getSound(Random.create());
            Resource resource = client.getResourceManager().getResource(sound.getLocation()).orElse(null);
            if (resource == null) return null;
            byte[] data;
            try (InputStream in = resource.getInputStream()) {
                data = in.readAllBytes();
            }
            return decode(data);
        } catch (Exception e) {
            System.err.println("[makethesound] sound: " + e);
            return null;
        }
    }

    private static float[] decode(byte[] data) {
        ByteBuffer input = MemoryUtil.memAlloc(data.length);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            input.put(data).flip();
            IntBuffer channels = stack.mallocInt(1);
            IntBuffer rate = stack.mallocInt(1);
            ShortBuffer pcm = STBVorbis.stb_vorbis_decode_memory(input, channels, rate);
            if (pcm == null) return null;
            try {
                int ch = channels.get(0);
                int frames = pcm.limit() / ch;
                int length = (int) ((long) frames * Audio.RATE / rate.get(0));
                float[] out = new float[length];
                for (int i = 0; i < length; i++) {
                    int frame = Math.min(frames - 1, (int) ((long) i * rate.get(0) / Audio.RATE));
                    float sum = 0;
                    for (int c = 0; c < ch; c++) sum += pcm.get(frame * ch + c);
                    out[i] = sum / ch / 32768f;
                }
                return out;
            } finally {
                LibCStdlib.free(pcm);
            }
        } finally {
            MemoryUtil.memFree(input);
        }
    }
}
