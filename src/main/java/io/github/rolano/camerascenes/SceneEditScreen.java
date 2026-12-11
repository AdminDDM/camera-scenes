package io.github.rolano.camerascenes;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

final class SceneEditScreen extends Screen {
    private final int slot;
    private final Screen parent;
    private boolean capturing;
    private InputConstants.Key key;
    private boolean changedKey;
    private EditBox name;
    private EditBox fov;
    private final EditBox[] pose = new EditBox[5];
    private static final String[] AXES = {"X", "Y", "Z", "Yaw", "Pitch"};
    private Button bind;
    private Component error;

    SceneEditScreen(int slot, Screen parent, boolean capturing) {
        super(Component.translatable("camera_scenes.edit", slot + 1));
        this.slot = slot;
        this.parent = parent;
        this.capturing = capturing;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        Scene scene = CameraScenes.STORE.get(slot);
        if (scene == null) return;
        String oldName = name == null ? scene.name() : name.getValue();
        String oldFov = fov == null ? Float.toString(scene.fov()) : fov.getValue();
        int center = width / 2;
        int top = Math.max(27, height / 2 - 82);
        name = new EditBox(font, center - 130, top, 260, 20, Component.translatable("camera_scenes.name"));
        name.setMaxLength(48);
        name.setValue(oldName);
        addRenderableWidget(name);
        double[] values = {scene.x(), scene.y(), scene.z(), scene.yaw(), scene.pitch()};
        for (int i = 0; i < pose.length; i++) {
            String value = pose[i] == null ? Double.toString(values[i]) : pose[i].getValue();
            pose[i] = new EditBox(font, center - 130 + i * 53, top + 39, 48, 20, Component.literal(AXES[i]));
            pose[i].setMaxLength(24);
            pose[i].setValue(value);
            addRenderableWidget(pose[i]);
        }
        fov = new EditBox(font, center - 70, top + 68, 66, 20, Component.literal("FOV"));
        fov.setMaxLength(8);
        fov.setValue(oldFov);
        addRenderableWidget(fov);
        bind = addRenderableWidget(Button.builder(keyLabel(), b -> {
            capturing = true;
            setFocused(null);
            bind.setMessage(keyLabel());
        }).bounds(center + 4, top + 68, 126, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("camera_scenes.reposition"), b -> commit(true)).bounds(center - 130, top + 94, 128, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("camera_scenes.save"), b -> commit(false)).bounds(center + 2, top + 94, 128, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("camera_scenes.delete"), b -> minecraft.setScreen(new ConfirmScreen(approved -> {
            if (approved && CameraScenes.save(minecraft, slot, null)) {
                CameraScenes.bind(minecraft, slot, InputConstants.UNKNOWN);
                onClose();
            } else minecraft.setScreen(this);
        }, Component.translatable("camera_scenes.delete"), Component.literal(scene.name())))).bounds(center - 130, top + 118, 128, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(center + 2, top + 118, 128, 20).build());
    }

    private Component keyLabel() {
        if (capturing) return Component.translatable("camera_scenes.press_key");
        return changedKey ? key.getDisplayName() : CameraScenes.SCENES[slot].getTranslatedKeyMessage();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!capturing) return super.keyPressed(event);
        capturing = false;
        changedKey = true;
        key = event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_BACKSPACE
            ? InputConstants.UNKNOWN : InputConstants.getKey(event);
        bind.setMessage(keyLabel());
        return true;
    }

    private void commit(boolean locate) {
        String title = name.getValue().strip();
        float angle;
        try {
            angle = Float.parseFloat(fov.getValue().replace(',', '.'));
        } catch (NumberFormatException e) {
            angle = Float.NaN;
        }
        if (title.isEmpty() || !Float.isFinite(angle) || angle < 1 || angle > 179) {
            error = Component.translatable("camera_scenes.invalid");
            return;
        }
        if (locate && (minecraft.player == null || minecraft.level == null)) return;
        if (changedKey && key != InputConstants.UNKNOWN && key.getType() == InputConstants.Type.KEYSYM) {
            KeyEvent event = new KeyEvent(key.getValue(), 0, 0);
            if (minecraft.options.keyTogglePerspective.matches(event)) {
                error = Component.translatable("camera_scenes.reserved");
                return;
            }
            for (int i = 0; i < CameraScenes.SCENES.length; i++) {
                if (i != slot && CameraScenes.STORE.get(i) != null && CameraScenes.SCENES[i].matches(event)) {
                    error = Component.translatable("camera_scenes.used", i + 1);
                    return;
                }
            }
        }
        Scene old = CameraScenes.STORE.get(slot);
        if (old == null) return;
        Scene scene;
        if (locate) {
            scene = CameraScenes.fromPlayer(minecraft, title, angle);
        } else {
            try {
                double x = number(pose[0].getValue());
                double y = number(pose[1].getValue());
                double z = number(pose[2].getValue());
                float yaw = (float) number(pose[3].getValue());
                float pitch = (float) number(pose[4].getValue());
                scene = new Scene(title, old.world(), x, y, z, yaw, pitch, angle);
                if (!scene.valid() || Math.abs(pitch) > 90) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                error = Component.translatable("camera_scenes.invalid_pose");
                return;
            }
        }
        if (CameraScenes.save(minecraft, slot, scene)) {
            if (changedKey) CameraScenes.bind(minecraft, slot, key);
            onClose();
        }
    }

    private double number(String value) {
        return Double.parseDouble(value.replace(',', '.'));
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        int top = Math.max(27, height / 2 - 82);
        graphics.centeredText(font, title, width / 2, top - 15, 0xffffffff);
        for (int i = 0; i < AXES.length; i++) {
            graphics.text(font, AXES[i], width / 2 - 130 + i * 53, top + 27, 0xffc7d7e4);
        }
        graphics.text(font, "FOV", width / 2 - 105, top + 74, 0xffffffff);
        if (error != null) graphics.centeredText(font, error, width / 2, top + 143, 0xffff8080);
    }
}
