package io.github.rolano.camerascenes.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.rolano.camerascenes.CameraScenes;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.Camera;
import io.github.rolano.camerascenes.Scene;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Inject(method = {"bobView", "bobHurt"}, at = @At("HEAD"), cancellable = true)
    private void cameraScenes$noBob(PoseStack stack, float partialTick, CallbackInfo ci) {
        if (CameraScenes.activeScene() != null) ci.cancel();
    }

    @Inject(method = "getFov", at = @At("HEAD"), cancellable = true)
    private void cameraScenes$fov(Camera camera, float partialTick, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        Scene scene = CameraScenes.activeScene();
        if (scene != null) cir.setReturnValue(scene.fov());
    }
}
