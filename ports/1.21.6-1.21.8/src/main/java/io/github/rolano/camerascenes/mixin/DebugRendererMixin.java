package io.github.rolano.camerascenes.mixin;

import io.github.rolano.camerascenes.CameraScenes;
import io.github.rolano.camerascenes.Scene;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DebugRenderer.class)
abstract class DebugRendererMixin {

    @Inject(method = "render", at = @At("TAIL"))
    private void cameraScenes$markers(PoseStack stack, Frustum frustum, MultiBufferSource.BufferSource buffers, double x, double y, double z, CallbackInfo ci) {
        if (!CameraScenes.showMarkers()) return;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null || client.options.hideGui) return;
        String world = CameraScenes.world(client);
        int target = CameraScenes.targetedScene(client);
        Vec3 origin = new Vec3(x, y, z);
        {
            for (int i = 0; i < CameraScenes.capacity(); i++) {
                Scene scene = CameraScenes.sceneAt(i);
                if (scene == null || !world.equals(scene.world())) continue;
                Vec3 pos = scene.position();
                double distance = client.player.position().distanceToSqr(pos);
                if (distance < 1 || distance > 4096) continue;
                int color = target == i ? 0xffffdc6a : 0xff70ecce;
                Vec3 direction = Vec3.directionFromRotation(scene.pitch(), scene.yaw());
                float red = ((color >> 16) & 255) / 255f;
                float green = ((color >> 8) & 255) / 255f;
                float blue = (color & 255) / 255f;
                Vec3 relative = pos.subtract(origin);
                VertexConsumer lines = buffers.getBuffer(RenderType.lines());
                ShapeRenderer.renderLineBox(stack, lines, relative.x - 0.045, relative.y - 0.045, relative.z - 0.045,
                    relative.x + 0.045, relative.y + 0.045, relative.z + 0.045, red, green, blue, 1f);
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
                    cameraScenes$line(stack, lines, origin, pos, corners[corner], color);
                    cameraScenes$line(stack, lines, origin, corners[corner], corners[(corner + 1) % corners.length], color);
                }
                DebugRenderer.renderFloatingText(stack, buffers, scene.name(), pos.x, pos.y + 0.25, pos.z, 0xffffffff);
            }
        }
    }

    @Unique
    private static void cameraScenes$line(PoseStack stack, VertexConsumer lines, Vec3 origin, Vec3 a, Vec3 b, int color) {
        Vec3 n = b.subtract(a).normalize();
        Vec3 first = a.subtract(origin);
        Vec3 last = b.subtract(origin);
        var pose = stack.last();
        lines.addVertex(pose, (float) first.x, (float) first.y, (float) first.z).setColor(color).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
        lines.addVertex(pose, (float) last.x, (float) last.y, (float) last.z).setColor(color).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
    }
}
