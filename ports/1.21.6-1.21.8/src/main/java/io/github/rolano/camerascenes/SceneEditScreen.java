package io.github.rolano.camerascenes;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ConfirmScreen;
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
                onClose();
            } else minecraft.setScreen(this);
        }, Component.translatable("camera_scenes.delete"), Component.literal(scene.name())))).bounds(center - 130, top + 118, 128, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(center + 2, top + 118, 128, 20).build());
    }

    private Component keyLabel() {
        if (capturing) return Component.translatable("camera_scenes.press_key");
        return changedKey ? key.getDisplayName() : CameraScenes.keyLabel(slot);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!capturing) return super.keyPressed(keyCode, scanCode, modifiers);
        capturing = false;
        if (keyCode != GLFW.GLFW_KEY_ESCAPE) {
            changedKey = true;
            key = keyCode == GLFW.GLFW_KEY_DELETE ? InputConstants.UNKNOWN : InputConstants.getKey(keyCode, scanCode);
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
            error = Component.translatable("camera_scenes.invalid");
            return;
        }
        if (locate && (minecraft.player == null || minecraft.level == null)) return;
        if (changedKey && key != InputConstants.UNKNOWN) {
            boolean isScanCode = key.getType() == InputConstants.Type.SCANCODE;
            int keyCode = isScanCode ? GLFW.GLFW_KEY_UNKNOWN : key.getValue();
            int scanCode = isScanCode ? key.getValue() : 0;
            if (CameraScenes.reserved(minecraft, keyCode, scanCode)) {
                error = Component.translatable("camera_scenes.reserved");
                return;
            }
            for (int i = 0; i < CameraScenes.capacity(); i++) {
                if (i != slot && CameraScenes.STORE.get(i) != null && key.equals(CameraScenes.key(i))) {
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
        if (CameraScenes.save(minecraft, slot, scene, changedKey ? key : CameraScenes.key(slot))) onClose();
    }

    private double number(String value) {
        return Double.parseDouble(value.replace(',', '.'));
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        int top = Math.max(27, height / 2 - 82);
        graphics.drawCenteredString(font, title, width / 2, top - 15, 0xffffffff);
        for (int i = 0; i < AXES.length; i++) {
            graphics.drawString(font, AXES[i], width / 2 - 130 + i * 53, top + 27, 0xffc7d7e4);
        }
        graphics.drawString(font, "FOV", width / 2 - 105, top + 74, 0xffffffff);
        if (error != null) graphics.drawCenteredString(font, error, width / 2, top + 143, 0xffff8080);
    }
}
