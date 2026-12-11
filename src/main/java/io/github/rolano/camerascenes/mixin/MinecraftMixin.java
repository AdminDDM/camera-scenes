package io.github.rolano.camerascenes.mixin;

import io.github.rolano.camerascenes.CameraScenes;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Redirect(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;consumeClick()Z", ordinal = 0))
    private boolean cameraScenes$perspective(KeyMapping key) {
        if (!key.consumeClick()) return false;
        return !CameraScenes.exit((Minecraft) (Object) this);
    }
}
