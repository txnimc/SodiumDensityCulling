package io.github.olivia.sodiumdensityculling.mixin.client;

import io.github.olivia.sodiumdensityculling.cull.DensityCuller;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The per-entity, per-frame "draw this?" gate the level renderer asks before it draws (or, since 1.21.2, extracts the
 * render state of) an entity. A hidden entity costs nothing more: no model, no shadow, no name tag, no hitbox.
 * It still ticks and can still be hit, so gameplay is unchanged. Runs before Sodium's own entity culling, which only
 * sees the entities that pass here. 26.3 added a trailing {@code float} (partial tick) to {@code shouldRender}.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    //? if >=26.3 {
    private void sodium_density_culling$cull(Entity entity, Frustum frustum, double camX, double camY, double camZ, float partialTick, CallbackInfoReturnable<Boolean> cir) {
    //?} else {
    /*private void sodium_density_culling$cull(Entity entity, Frustum frustum, double camX, double camY, double camZ, CallbackInfoReturnable<Boolean> cir) {
    *///?}
        if (DensityCuller.isHidden(entity)) cir.setReturnValue(false);
    }

    /** Playtests only: counts what is really drawn, after the culling and the game's own frustum and distance checks. */
    @Inject(method = "shouldRender", at = @At("RETURN"))
    //? if >=26.3 {
    private void sodium_density_culling$count(Entity entity, Frustum frustum, double camX, double camY, double camZ, float partialTick, CallbackInfoReturnable<Boolean> cir) {
    //?} else {
    /*private void sodium_density_culling$count(Entity entity, Frustum frustum, double camX, double camY, double camZ, CallbackInfoReturnable<Boolean> cir) {
    *///?}
        if (DensityCuller.counting() && cir.getReturnValueZ()) DensityCuller.countDrawn(entity);
    }
}
