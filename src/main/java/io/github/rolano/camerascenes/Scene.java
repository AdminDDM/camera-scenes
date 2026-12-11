package io.github.rolano.camerascenes;

import net.minecraft.world.phys.Vec3;

public record Scene(String name, String world, double x, double y, double z, float yaw, float pitch, float fov) {
    public Vec3 position() {
        return new Vec3(x, y, z);
    }

    public Scene withSettings(String name, float fov) {
        return new Scene(name, world, x, y, z, yaw, pitch, fov);
    }

    public boolean valid() {
        return name != null && !name.isBlank() && world != null && !world.isBlank()
            && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
            && Float.isFinite(yaw) && Float.isFinite(pitch) && Float.isFinite(fov)
            && fov >= 1 && fov <= 179;
    }
}
