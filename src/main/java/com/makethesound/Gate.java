package com.makethesound;

import net.minecraft.sound.SoundEvent;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Shared between the integrated server thread and the client thread. */
public final class Gate {
    public interface Prompter {
        boolean isLocalPlayer(UUID id);

        void prompt(String title, SoundEvent sound, Runnable onPass);
    }

    public static volatile Prompter prompter;
    public static volatile boolean enabled = true;
    public static volatile boolean busy = false;
    public static final Set<UUID> approvedItems = ConcurrentHashMap.newKeySet();

    public static boolean applies(UUID player) {
        Prompter p = prompter;
        return enabled && p != null && p.isLocalPlayer(player);
    }

    public static synchronized void request(String title, SoundEvent sound, Runnable onPass) {
        if (busy) return;
        busy = true;
        prompter.prompt(title, sound, onPass);
    }
}
