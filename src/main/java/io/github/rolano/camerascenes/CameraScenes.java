package io.github.rolano.camerascenes;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CameraScenes implements ClientModInitializer {
    static final Logger LOG = LoggerFactory.getLogger("camera_scenes");
    static final SceneStore STORE = new SceneStore(FabricLoader.getInstance().getConfigDir().resolve("camera-scenes.json"));
    static final KeyMapping[] SCENES = new KeyMapping[SceneStore.CAPACITY];
    private static int active = -1;
    private static CameraType previousPerspective;
    private static ClientLevel viewedLevel;
    private static boolean streaming;
    private static boolean pointerPreview;
    private static boolean readable = true;

    @Override
    public void onInitializeClient() {
        try {
            STORE.load();
        } catch (IOException e) {
            readable = false;
            LOG.error("Could not load camera scenes", e);
        }
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("camera_scenes", "controls"));
        KeyMapping menu = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.camera_scenes.menu", GLFW.GLFW_KEY_F10, category));
        KeyMapping create = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.camera_scenes.create", GLFW.GLFW_KEY_F9, category));
        KeyMapping stream = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.camera_scenes.stream", GLFW.GLFW_KEY_F8, category));
        for (int i = 0; i < SCENES.length; i++) {
            SCENES[i] = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.camera_scenes.slot." + (i + 1), InputConstants.UNKNOWN.getValue(), category));
        }
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (active >= 0 && (viewedLevel != client.level || client.player == null || activeScene() == null)) exit(client);
            if (client.level == null || client.player == null || client.screen != null) return;
            if (menu.consumeClick()) {
                client.setScreen(new ScenesScreen());
                return;
            }
            if (create.consumeClick()) {
                int slot = add(client);
                if (slot >= 0) client.setScreen(new SceneEditScreen(slot, null, true));
                return;
            }
            if (stream.consumeClick()) {
                streaming = !streaming;
                message(client, streaming ? "stream_on" : "stream_off");
            }
            for (int i = 0; i < SCENES.length; i++) {
                if (SCENES[i].consumeClick() && STORE.get(i) != null) {
                    if (i == active) exit(client);
                    else activate(client, i);
                }
            }
        });
    }

    public static Scene activeScene() {
        return STORE.get(active);
    }

    public static boolean exit(Minecraft client) {
        if (active < 0) return false;
        active = -1;
        viewedLevel = null;
        pointerPreview = false;
        if (previousPerspective != null) client.options.setCameraType(previousPerspective);
        previousPerspective = null;
        if (STORE.autoStream()) streaming = false;
        return true;
    }

    static void activate(Minecraft client, int index) {
        Scene scene = STORE.get(index);
        if (scene == null) return;
        if (!scene.world().equals(world(client))) {
            message(client, "other_world");
            return;
        }
        if (active < 0) previousPerspective = client.options.getCameraType();
        active = index;
        pointerPreview = false;
        viewedLevel = client.level;
        client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        if (STORE.autoStream()) streaming = true;
    }

    public static String world(Minecraft client) {
        if (client.level == null) return "";
        String server = client.getCurrentServer() == null ? "" : "server:" + client.getCurrentServer().ip.toLowerCase(java.util.Locale.ROOT);
        if (client.getSingleplayerServer() != null) {
            server = "local:" + client.getSingleplayerServer().getWorldPath(LevelResource.ROOT).normalize().getFileName();
        }
        return server + "/" + client.level.dimension().identifier();
    }

    static Scene fromPlayer(Minecraft client, String name, float fov) {
        LocalPlayer player = client.player;
        return new Scene(name, world(client), player.getX(), player.getEyeY(), player.getZ(), player.getYRot(), player.getXRot(), fov);
    }

    static int add(Minecraft client) {
        if (client.player == null || client.level == null) return -1;
        int slot = STORE.firstFree();
        if (slot < 0) {
            message(client, "full");
            return -1;
        }
        String name = Component.translatable("camera_scenes.default_name", slot + 1).getString();
        return save(client, slot, fromPlayer(client, name, client.options.fov().get())) ? slot : -1;
    }

    static boolean save(Minecraft client, int slot, Scene scene) {
        if (!readable) {
            message(client, "load_failed");
            return false;
        }
        try {
            STORE.put(slot, scene);
            if (slot == active && scene == null) exit(client);
            return true;
        } catch (IOException e) {
            LOG.error("Could not save camera scenes", e);
            message(client, "save_failed");
            return false;
        }
    }

    static void toggleSettings(Minecraft client, boolean auto, boolean markers) {
        if (!readable) {
            message(client, "load_failed");
            return;
        }
        try {
            STORE.settings(auto, markers);
        } catch (IOException e) {
            LOG.error("Could not save camera scene settings", e);
            message(client, "save_failed");
        }
    }

    static void bind(Minecraft client, int slot, InputConstants.Key key) {
        SCENES[slot].setKey(key);
        KeyMapping.resetMapping();
        client.options.save();
    }

    static void message(Minecraft client, String key) {
        if (client.player != null) client.gui.setOverlayMessage(Component.translatable("camera_scenes." + key), false);
    }

    public static int targetedScene(Minecraft client) {
        if (!showMarkers() || client.player == null || client.level == null) return -1;
        var camera = client.gameRenderer.getMainCamera();
        Vec3 eye = camera.position();
        Vec3 direction = Vec3.directionFromRotation(camera.xRot(), camera.yRot());
        double max = 24;
        if (client.hitResult != null && client.hitResult.getType() != HitResult.Type.MISS) {
            max = Math.min(max, eye.distanceTo(client.hitResult.getLocation()) + 0.1);
        }
        String world = world(client);
        int target = -1;
        for (int i = 0; i < capacity(); i++) {
            Scene scene = sceneAt(i);
            if (scene == null || !world.equals(scene.world())) continue;
            Vec3 offset = scene.position().subtract(eye);
            double distance = offset.dot(direction);
            if (distance < 1 || distance > max) continue;
            if (offset.subtract(direction.scale(distance)).lengthSqr() > 0.14 * 0.14) continue;
            max = distance;
            target = i;
        }
        return target;
    }

    public static boolean click(Minecraft client, int button) {
        if (client.screen != null || client.player == null || client.level == null) return false;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && pointerPreview) return exit(client);
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT && button != GLFW.GLFW_MOUSE_BUTTON_RIGHT) return false;
        int target = targetedScene(client);
        if (target < 0) return false;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            activate(client, target);
            pointerPreview = true;
        } else {
            client.setScreen(new SceneEditScreen(target, null, false));
        }
        return true;
    }

    public static boolean showMarkers() {
        return STORE.showMarkers() && !streaming && active < 0;
    }

    public static Scene sceneAt(int index) {
        return STORE.get(index);
    }

    public static int capacity() {
        return SceneStore.CAPACITY;
    }
}
