package com.makethesound.mixin;

import com.makethesound.Gate;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
    @Shadow
    private int pickupDelay;

    @Inject(method = "onPlayerCollision", at = @At("HEAD"), cancellable = true)
    private void makethesound$gatePickup(PlayerEntity player, CallbackInfo ci) {
        if (!(player instanceof ServerPlayerEntity) || player.isCreative() || pickupDelay > 0) return;
        if (!Gate.applies(player.getUuid())) return;
        ItemEntity self = (ItemEntity) (Object) this;
        if (Gate.approvedItems.contains(self.getUuid())) return;

        ci.cancel();
        java.util.UUID item = self.getUuid();
        Gate.request("Pick up: " + self.getStack().getName().getString(),
                SoundEvents.ENTITY_ITEM_PICKUP,
                () -> Gate.approvedItems.add(item));
    }
}
