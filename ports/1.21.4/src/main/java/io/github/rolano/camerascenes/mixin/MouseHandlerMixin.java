package io.github.rolano.camerascenes.mixin;

import io.github.rolano.camerascenes.CameraScenes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
    private void cameraScenes$click(long window, int button, int action, int modifiers, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (action == GLFW.GLFW_PRESS && window == client.getWindow().getWindow() && client.mouseHandler.isMouseGrabbed() && CameraScenes.click(client, button)) ci.cancel();
    }
}
