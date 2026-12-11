package io.github.rolano.camerascenes.mixin;

import io.github.rolano.camerascenes.CameraScenes;
import io.github.rolano.camerascenes.Scene;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @Shadow public abstract Gizmos.TemporaryCollection collectPerFrameRenderThreadGizmos();

    @Inject(method = "finalizeGizmoCollection", at = @At("HEAD"))
    private void cameraScenes$markers(CallbackInfo ci) {
        if (!CameraScenes.showMarkers()) return;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null || client.gui.hud.isHidden()) return;
        String world = CameraScenes.world(client);
        int target = CameraScenes.targetedScene(client);
        try (var collector = collectPerFrameRenderThreadGizmos()) {
            for (int i = 0; i < CameraScenes.capacity(); i++) {
                Scene scene = CameraScenes.sceneAt(i);
                if (scene == null || !world.equals(scene.world())) continue;
                Vec3 pos = scene.position();
                double distance = client.player.position().distanceToSqr(pos);
                if (distance < 1 || distance > 4096) continue;
                int color = target == i ? 0xffffdc6a : 0xff70ecce;
                Vec3 direction = Vec3.directionFromRotation(scene.pitch(), scene.yaw());
                Gizmos.point(pos, color, 3f);
                Vec3 right = Vec3.directionFromRotation(0, scene.yaw() + 90);
                Vec3 up = right.cross(direction).normalize();
                Vec3 center = pos.add(direction.scale(0.55));
                double halfHeight = Math.min(0.65, 0.55 * Math.tan(Math.toRadians(scene.fov() / 2)));
                Vec3 vertical = up.scale(halfHeight);
                Vec3 horizontal = right.scale(halfHeight * 1.6);
                Vec3[] corners = {
                    center.add(horizontal).add(vertical), center.subtract(horizontal).add(vertical),
                    center.subtract(horizontal).subtract(vertical), center.add(horizontal).subtract(vertical)
                };
                for (int corner = 0; corner < corners.length; corner++) {
                    Gizmos.line(pos, corners[corner], color);
                    Gizmos.line(corners[corner], corners[(corner + 1) % corners.length], color);
                }
                Gizmos.billboardText(scene.name(), pos.add(0, 0.25, 0), TextGizmo.Style.whiteAndCentered());
            }
        }
    }
}
