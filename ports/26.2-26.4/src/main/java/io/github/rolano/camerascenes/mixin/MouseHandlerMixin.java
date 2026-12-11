package io.github.rolano.camerascenes.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.rolano.camerascenes.CameraScenes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void cameraScenes$click(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (action == InputConstants.PRESS && client.mouseHandler.isMouseGrabbed() && CameraScenes.click(client, button.button())) ci.cancel();
    }
}
