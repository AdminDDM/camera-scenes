package io.github.rolano.camerascenes;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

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
    private Component error = Component.empty();
    private StringWidget errorLabel;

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
        addRenderableWidget(Button.builder(Component.translatable("camera_scenes.delete"), b -> minecraft.gui.setScreen(new ConfirmScreen(approved -> {
            if (approved && CameraScenes.save(minecraft, slot, null)) {
                onClose();
            } else minecraft.gui.setScreen(this);
        }, Component.translatable("camera_scenes.delete"), Component.literal(scene.name())))).bounds(center - 130, top + 118, 128, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(center + 2, top + 118, 128, 20).build());
        addRenderableWidget(new StringWidget((width - font.width(title)) / 2, top - 15, font.width(title), font.lineHeight, title, font));
        for (int i = 0; i < AXES.length; i++) {
            var axis = Component.literal(AXES[i]).withColor(0xc7d7e4);
            addRenderableWidget(new StringWidget(center - 130 + i * 53, top + 27, font.width(axis), font.lineHeight, axis, font));
        }
        var label = Component.literal("FOV");
        addRenderableWidget(new StringWidget(center - 105, top + 74, font.width(label), font.lineHeight, label, font));
        errorLabel = addRenderableWidget(new StringWidget((width - font.width(error)) / 2, top + 143, font.width(error), font.lineHeight, error, font));
    }

    private Component keyLabel() {
        if (capturing) return Component.translatable("camera_scenes.press_key");
        return changedKey ? key.getDisplayName() : CameraScenes.keyLabel(slot);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!capturing) return super.keyPressed(event);
        capturing = false;
        var pressed = InputConstants.getKey(event);
        if (!pressed.equals(InputConstants.getKey("key.keyboard.escape"))) {
            changedKey = true;
            key = pressed.equals(InputConstants.getKey("key.keyboard.delete")) ? InputConstants.UNKNOWN : pressed;
        }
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
            showError(Component.translatable("camera_scenes.invalid"));
            return;
        }
        if (locate && (minecraft.player == null || minecraft.level == null)) return;
        if (changedKey && key != InputConstants.UNKNOWN) {
            if (CameraScenes.reserved(minecraft, key)) {
                showError(Component.translatable("camera_scenes.reserved"));
                return;
            }
            for (int i = 0; i < CameraScenes.capacity(); i++) {
                if (i != slot && CameraScenes.STORE.get(i) != null && key.equals(CameraScenes.key(i))) {
                    showError(Component.translatable("camera_scenes.used", i + 1));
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
                showError(Component.translatable("camera_scenes.invalid_pose"));
                return;
            }
        }
        if (CameraScenes.save(minecraft, slot, scene, changedKey ? key : CameraScenes.key(slot))) onClose();
    }

    private void showError(Component message) {
        error = message.copy().withColor(0xff8080);
        if (errorLabel != null) {
            errorLabel.setMessage(error);
            errorLabel.setX((width - font.width(error)) / 2);
        }
    }

    private double number(String value) {
        return Double.parseDouble(value.replace(',', '.'));
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

}
