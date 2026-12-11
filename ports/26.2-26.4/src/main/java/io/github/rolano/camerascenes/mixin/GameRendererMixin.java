package io.github.rolano.camerascenes.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.rolano.camerascenes.CameraScenes;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Inject(method = {"bobView", "bobHurt"}, at = @At("HEAD"), cancellable = true)
    private void cameraScenes$noBob(CameraRenderState camera, PoseStack stack, CallbackInfo ci) {
        if (CameraScenes.activeScene() != null) ci.cancel();
    }
}
