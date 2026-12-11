package io.github.rolano.camerascenes.mixin;

import io.github.rolano.camerascenes.CameraScenes;
import io.github.rolano.camerascenes.Scene;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow protected abstract void setPosition(double x, double y, double z);
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow private boolean detached;

    @Inject(method = "setup", at = @At("RETURN"))
    private void cameraScenes$align(CallbackInfo ci) {
        Scene scene = CameraScenes.activeScene();
        if (scene == null) return;
        setPosition(scene.x(), scene.y(), scene.z());
        setRotation(scene.yaw(), scene.pitch());
        detached = true;
    }
}
