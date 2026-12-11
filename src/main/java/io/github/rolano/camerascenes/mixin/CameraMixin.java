package io.github.rolano.camerascenes.mixin;

import io.github.rolano.camerascenes.CameraScenes;
import io.github.rolano.camerascenes.Scene;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow protected abstract void setPosition(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow private boolean detached;

    @Inject(method = "alignWithEntity", at = @At("HEAD"), cancellable = true)
    private void cameraScenes$align(float partialTick, CallbackInfo ci) {
        Scene scene = CameraScenes.activeScene();
        if (scene == null) return;
        setPosition(scene.x(), scene.y(), scene.z());
        setRotation(scene.yaw(), scene.pitch());
        detached = true;
        ci.cancel();
    }

    @Inject(method = "calculateFov", at = @At("HEAD"), cancellable = true)
    private void cameraScenes$fov(float partialTick, CallbackInfoReturnable<Float> cir) {
        Scene scene = CameraScenes.activeScene();
        if (scene != null) cir.setReturnValue(scene.fov());
    }
}
