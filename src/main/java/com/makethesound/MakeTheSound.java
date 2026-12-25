package com.makethesound;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.BlockState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

import java.util.UUID;

public class MakeTheSound implements ModInitializer {
    private static BlockPos approvedPos;

    @Override
    public void onInitialize() {
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
            if (!(player instanceof ServerPlayerEntity serverPlayer) || player.isCreative()) return true;
            if (!Gate.applies(player.getUuid()) || pos.equals(approvedPos)) return true;

            MinecraftServer server = world.getServer();
            UUID id = serverPlayer.getUuid();
            BlockPos target = pos.toImmutable();
            Gate.request("Break: " + state.getBlock().getName().getString(),
                    state.getSoundGroup().getBreakSound(),
                    () -> server.execute(() -> finishBreak(server, id, target, state)));
            return false;
        });
    }

    private static void finishBreak(MinecraftServer server, UUID id, BlockPos pos, BlockState expected) {
        ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
        if (player == null || !player.getEntityWorld().getBlockState(pos).isOf(expected.getBlock())) return;
        approvedPos = pos;
        try {
            player.interactionManager.tryBreakBlock(pos);
        } finally {
            approvedPos = null;
        }
    }
}
