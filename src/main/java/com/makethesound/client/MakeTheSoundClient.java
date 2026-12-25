package com.makethesound.client;

import com.makethesound.Gate;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.UUID;

public class MakeTheSoundClient implements ClientModInitializer, Gate.Prompter {
    public static double passScore = 60;
    private static double walkBlocks = 15;

    private volatile UUID localId;
    private double walkBudget = 0.5;
    private double lastX, lastZ;

    @Override
    public void onInitializeClient() {
        loadConfig();
        Gate.prompter = this;
        KeyBinding toggle = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.makethesound.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K,
                KeyBinding.Category.create(Identifier.of("makethesound", "main"))));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientPlayerEntity player = client.player;
            if (player == null) {
                localId = null;
                Gate.busy = false;
                Gate.approvedItems.clear();
                walkBudget = 0.5;
                return;
            }
            localId = player.getUuid();
            while (toggle.wasPressed()) {
                Gate.enabled = !Gate.enabled;
                player.sendMessage(Text.literal("Make The Sound: " + (Gate.enabled ? "ON" : "OFF")), true);
            }
            tickWalk(client, player);
        });
    }

    private void tickWalk(MinecraftClient client, ClientPlayerEntity player) {
        double dx = player.getX() - lastX, dz = player.getZ() - lastZ;
        lastX = player.getX();
        lastZ = player.getZ();
        double moved = Math.sqrt(dx * dx + dz * dz);
        // Ignore standing still and teleports.
        if (moved < 0.03 || moved > 2 || !player.isOnGround() || player.hasVehicle()
                || player.isTouchingWater() || player.isSneaking() || player.isCreative()
                || player.isSpectator() || client.currentScreen != null || !Gate.enabled) return;

        walkBudget -= moved;
        if (walkBudget > 0) return;
        BlockState ground = client.world.getBlockState(player.getSteppingPos());
        if (ground.isAir()) return;
        walkBudget = 1.5; // used if the screen is closed without passing
        Gate.request("Walk: Footsteps", ground.getSoundGroup().getStepSound(),
                () -> walkBudget = walkBlocks);
    }

    @Override
    public boolean isLocalPlayer(UUID id) {
        return id.equals(localId);
    }

    @Override
    public void prompt(String title, SoundEvent sound, Runnable onPass) {
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> {
            float[] target = GameSounds.load(sound);
            if (target == null || client.currentScreen != null) {
                Gate.busy = false;
                // A sound that cannot be loaded must not lock the player out.
                if (target == null) onPass.run();
                return;
            }
            client.setScreen(new SoundScreen(title, target, onPass));
        });
    }

    private static void loadConfig() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("makethesound.properties");
        Properties p = new Properties();
        try {
            if (Files.exists(file)) {
                try (Reader r = Files.newBufferedReader(file)) {
                    p.load(r);
                }
                passScore = Double.parseDouble(p.getProperty("passScore", "60").trim());
                walkBlocks = Double.parseDouble(p.getProperty("walkBlocks", "15").trim());
            } else {
                p.setProperty("passScore", "60");
                p.setProperty("walkBlocks", "15");
                try (Writer w = Files.newBufferedWriter(file)) {
                    p.store(w, "Make The Sound");
                }
            }
        } catch (Exception e) {
            System.err.println("[makethesound] config: " + e);
        }
    }
}
