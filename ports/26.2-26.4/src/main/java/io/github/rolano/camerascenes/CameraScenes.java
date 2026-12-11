package io.github.rolano.camerascenes;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CameraScenes implements ClientModInitializer {
    static final Logger LOG = LoggerFactory.getLogger("camera_scenes");
    static final SceneStore STORE = new SceneStore(FabricLoader.getInstance().getConfigDir().resolve("camera-scenes.json"));
    private static final String MENU = "key.camera_scenes.menu";
    private static final String CREATE = "key.camera_scenes.create";
    private static final String STREAM = "key.camera_scenes.stream";
    private static KeyMapping menu;
    private static KeyMapping create;
    private static KeyMapping stream;
    private static Map<String, String> oldControls = Map.of();
    private static boolean remapDefaults;
    private static int active = -1;
    private static CameraType previousPerspective;
    private static ClientLevel viewedLevel;
    private static boolean streaming;
    private static boolean readable = true;

    @Override
    public void onInitializeClient() {
        try {
            STORE.load();
        } catch (IOException e) {
            readable = false;
            LOG.error("Could not load camera scenes", e);
        }
        if (readable && !STORE.migrated()) {
            try {
                oldControls = readControls(FabricLoader.getInstance().getGameDir().resolve("options.txt"));
                remapDefaults = oldControls.containsKey("key.camera_scenes.slot.1");
                String[] old = new String[SceneStore.CAPACITY];
                for (int i = 0; i < old.length; i++) {
                    String value = oldControls.get("key.camera_scenes.slot." + (i + 1));
                    if (value != null && !value.equals(InputConstants.UNKNOWN.getName())) old[i] = value;
                }
                STORE.migrate(old);
            } catch (IOException e) {
                LOG.error("Could not migrate camera controls", e);
            }
        }
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("camera_scenes", "controls"));
        menu = KeyMappingHelper.registerKeyMapping(new KeyMapping(MENU, InputConstants.getKey("key.keyboard.equal").getValue(), category));
        create = KeyMappingHelper.registerKeyMapping(new KeyMapping(CREATE, InputConstants.getKey("key.keyboard.minus").getValue(), category));
        stream = KeyMappingHelper.registerKeyMapping(new KeyMapping(STREAM, InputConstants.getKey("key.keyboard.backspace").getValue(), category));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (remapDefaults) {
                remapDefaults = false;
                updateDefault(menu, MENU, "key.keyboard.f10");
                updateDefault(create, CREATE, "key.keyboard.f9");
                updateDefault(stream, STREAM, "key.keyboard.f8");
                KeyMapping.resetMapping();
                client.options.save();
                oldControls = Map.of();
            }
            if (active >= 0 && (viewedLevel != client.level || client.player == null || activeScene() == null)) exit(client);
            if (client.level == null || client.player == null || client.gui.screen() != null) return;
            if (menu.consumeClick()) {
                client.gui.setScreen(new ScenesScreen());
                return;
            }
            if (create.consumeClick()) {
                int slot = add(client);
                if (slot >= 0) client.gui.setScreen(new SceneEditScreen(slot, null, true));
                return;
            }
            if (stream.consumeClick()) {
                streaming = !streaming;
                message(client, streaming ? "stream_on" : "stream_off");
            }
        });
    }

    static Map<String, String> readControls(Path options) throws IOException {
        if (!Files.isRegularFile(options)) return Map.of();
        Map<String, String> values = new HashMap<>();
        for (String line : Files.readAllLines(options)) {
            int split = line.indexOf(':');
            if (split > 4 && line.startsWith("key_key.camera_scenes.")) values.put(line.substring(4, split), line.substring(split + 1));
        }
        return values;
    }

    private static void updateDefault(KeyMapping mapping, String id, String previous) {
        if (previous.equals(oldControls.get(id))) mapping.setKey(mapping.getDefaultKey());
    }

    static InputConstants.Key key(int slot) {
        String key = STORE.binding(slot);
        if (key == null) return InputConstants.UNKNOWN;
        try {
            return InputConstants.getKey(key);
        } catch (IllegalArgumentException e) {
            return InputConstants.UNKNOWN;
        }
    }

    static Component keyLabel(int slot) {
        return key(slot).getDisplayName();
    }

    static boolean reserved(Minecraft client, InputConstants.Key key) {
        return key.equals(InputConstants.getKey("key.keyboard.escape"))
            || bound(client.options.keyTogglePerspective, key) || bound(menu, key)
            || bound(create, key) || bound(stream, key);
    }

    private static boolean bound(KeyMapping mapping, InputConstants.Key key) {
        return mapping != null && KeyMappingHelper.getBoundKeyOf(mapping).equals(key);
    }

    public static boolean keyPress(Minecraft client, int action, KeyEvent event) {
        if (client.gui.screen() != null || client.gui.overlay() != null || client.level == null || client.player == null) return false;
        InputConstants.Key pressed = InputConstants.getKey(event);
        if (pressed.equals(InputConstants.getKey("key.keyboard.escape")) && action == InputConstants.PRESS) return exit(client);
        if (action == InputConstants.RELEASE || pressed == InputConstants.UNKNOWN || reserved(client, pressed)) return false;
        for (int slot = 0; slot < SceneStore.CAPACITY; slot++) {
            if (STORE.get(slot) == null || !pressed.equals(key(slot))) continue;
            if (action != InputConstants.PRESS) return true;
            if (slot != active) activate(client, slot);
            else if (STORE.repeatExits()) exit(client);
            return true;
        }
        return false;
    }

    public static Scene activeScene() {
        return STORE.get(active);
    }

    public static boolean exit(Minecraft client) {
        if (active < 0) return false;
        active = -1;
        viewedLevel = null;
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
        return save(client, slot, scene, key(slot));
    }

    static boolean save(Minecraft client, int slot, Scene scene, InputConstants.Key key) {
        if (!readable) {
            message(client, "load_failed");
            return false;
        }
        try {
            STORE.put(slot, scene, key == InputConstants.UNKNOWN ? null : key.getName());
            if (slot == active && scene == null) exit(client);
            return true;
        } catch (IOException e) {
            LOG.error("Could not save camera scenes", e);
            message(client, "save_failed");
            return false;
        }
    }

    static void toggleSettings(Minecraft client, boolean auto, boolean markers, boolean repeat) {
        if (!readable) {
            message(client, "load_failed");
            return;
        }
        try {
            STORE.settings(auto, markers, repeat);
        } catch (IOException e) {
            LOG.error("Could not save camera scene settings", e);
            message(client, "save_failed");
        }
    }

    static void message(Minecraft client, String key) {
        if (client.player != null) client.gui.hud.setOverlayMessage(Component.translatable("camera_scenes." + key), false);
    }

    public static int targetedScene(Minecraft client) {
        if (!showMarkers() || client.player == null || client.level == null) return -1;
        var camera = client.gameRenderer.mainCamera();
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
        if (client.gui.screen() != null || client.player == null || client.level == null) return false;
        if (active >= 0) return false;
        if (button != InputConstants.getKey("key.mouse.left").getValue() && button != InputConstants.getKey("key.mouse.right").getValue()) return false;
        int target = targetedScene(client);
        if (target < 0) return false;
        if (button == InputConstants.getKey("key.mouse.left").getValue()) {
            activate(client, target);
        } else {
            client.gui.setScreen(new SceneEditScreen(target, null, false));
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
