package io.github.rolano.camerascenes;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

final class SceneMarkers {
    static void render(WorldRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (!CameraScenes.showMarkers() || client.player == null || client.level == null || client.options.hideGui) return;
        var buffers = context.consumers();
        PoseStack stack = context.matrixStack();
        if (buffers == null || stack == null) return;
        Vec3 eye = context.camera().getPosition();
        String world = CameraScenes.world(client);
        int target = CameraScenes.targetedScene(client);
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        for (int i = 0; i < CameraScenes.capacity(); i++) {
            Scene scene = CameraScenes.sceneAt(i);
            if (scene == null || !world.equals(scene.world())) continue;
            Vec3 pos = scene.position();
            double distance = client.player.position().distanceToSqr(pos);
            if (distance < 1 || distance > 4096) continue;
            int color = target == i ? 0xffffdc6a : 0xff70ecce;
            Vec3 direction = Vec3.directionFromRotation(scene.pitch(), scene.yaw());
            Vec3 right = Vec3.directionFromRotation(0, scene.yaw() + 90);
            Vec3 up = right.cross(direction).normalize();
            Vec3 origin = pos.subtract(eye);
            Vec3 center = origin.add(direction.scale(0.55));
            double halfHeight = Math.min(0.65, 0.55 * Math.tan(Math.toRadians(scene.fov() / 2)));
            Vec3 vertical = up.scale(halfHeight);
            Vec3 horizontal = right.scale(halfHeight * 1.6);
            Vec3[] corners = {
                center.add(horizontal).add(vertical), center.subtract(horizontal).add(vertical),
                center.subtract(horizontal).subtract(vertical), center.add(horizontal).subtract(vertical)
            };
            for (int corner = 0; corner < corners.length; corner++) {
                line(lines, stack.last(), origin, corners[corner], color);
                line(lines, stack.last(), corners[corner], corners[(corner + 1) % corners.length], color);
            }
        }
        for (int i = 0; i < CameraScenes.capacity(); i++) {
            Scene scene = CameraScenes.sceneAt(i);
            if (scene == null || !world.equals(scene.world())) continue;
            Vec3 pos = scene.position();
            double distance = client.player.position().distanceToSqr(pos);
            if (distance < 1 || distance > 4096) continue;
            Vec3 label = pos.subtract(eye).add(0, 0.25, 0);
            stack.pushPose();
            stack.translate(label.x, label.y, label.z);
            stack.mulPose(context.camera().rotation());
            stack.scale(0.025f, -0.025f, 0.025f);
            client.font.drawInBatch(Component.literal(scene.name()), -client.font.width(scene.name()) / 2f, 0, 0xffffffff, true,
                stack.last().pose(), buffers, Font.DisplayMode.NORMAL, 0x30000000, LightTexture.FULL_BRIGHT);
            stack.popPose();
        }
    }

    private static void line(VertexConsumer lines, PoseStack.Pose matrix, Vec3 from, Vec3 to, int color) {
        Vec3 normal = to.subtract(from).normalize();
        lines.addVertex(matrix, (float) from.x, (float) from.y, (float) from.z).setColor(color)
            .setNormal(matrix, (float) normal.x, (float) normal.y, (float) normal.z);
        lines.addVertex(matrix, (float) to.x, (float) to.y, (float) to.z).setColor(color)
            .setNormal(matrix, (float) normal.x, (float) normal.y, (float) normal.z);
    }
}
