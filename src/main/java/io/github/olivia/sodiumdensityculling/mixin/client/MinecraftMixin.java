package io.github.olivia.sodiumdensityculling.mixin.client;

import io.github.olivia.sodiumdensityculling.cull.DensityCuller;
import io.github.olivia.sodiumdensityculling.playtest.Playtest;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Client tick and frame hooks without any loader API: the culling update (every few ticks) and the dev playtest
 * director, which does nothing unless the game was started by dev/playtest/playtest.py.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void sodium_density_culling$tick(CallbackInfo ci) {
        DensityCuller.tick((Minecraft) (Object) this);
        if (Playtest.ACTIVE) Playtest.onTick((Minecraft) (Object) this);
    }

    @Inject(method = "runTick", at = @At("TAIL"))
    private void sodium_density_culling$frame(boolean advanceGameTime, CallbackInfo ci) {
        DensityCuller.endFrame();
        if (Playtest.ACTIVE) Playtest.onFrame((Minecraft) (Object) this);
    }
}
