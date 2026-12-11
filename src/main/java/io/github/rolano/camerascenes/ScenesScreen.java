package io.github.rolano.camerascenes;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class ScenesScreen extends Screen {
    private int page;
    private static final int PAGE_SIZE = 5;

    ScenesScreen() {
        super(Component.translatable("camera_scenes.title"));
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        int base = width / 2 - 149;
        int top = Math.max(26, height / 2 - 86);
        for (int row = 0; row < PAGE_SIZE; row++) {
            int slot = page * PAGE_SIZE + row;
            int y = top + row * 22;
            Scene scene = CameraScenes.STORE.get(slot);
            if (scene == null) {
                addRenderableWidget(Button.builder(Component.translatable("camera_scenes.empty", slot + 1), b -> {
                    if (minecraft.player == null || minecraft.level == null) return;
                    Scene current = CameraScenes.fromPlayer(minecraft, Component.translatable("camera_scenes.default_name", slot + 1).getString(), minecraft.options.fov().get());
                    if (CameraScenes.save(minecraft, slot, current)) minecraft.setScreen(new SceneEditScreen(slot, this, true));
                }).bounds(base, y, 296, 20).build());
                continue;
            }
            String label = font.plainSubstrByWidth((slot + 1) + ". " + scene.name(), 144);
            addRenderableWidget(Button.builder(Component.literal(label), b -> minecraft.setScreen(new SceneEditScreen(slot, this, false))).bounds(base, y, 153, 20).build());
            var view = addRenderableWidget(Button.builder(Component.translatable("camera_scenes.view"), b -> {
                CameraScenes.activate(minecraft, slot);
                minecraft.setScreen(null);
            }).bounds(base + 157, y, 58, 20).build());
            view.active = scene.world().equals(CameraScenes.world(minecraft));
            addRenderableWidget(Button.builder(CameraScenes.keyLabel(slot), b -> minecraft.setScreen(new SceneEditScreen(slot, this, true))).bounds(base + 219, y, 77, 20).build());
        }
        int y = top + PAGE_SIZE * 22 + 4;
        var back = addRenderableWidget(Button.builder(Component.literal("<"), b -> { page--; rebuildWidgets(); }).bounds(base, y, 29, 20).build());
        back.active = page > 0;
        var next = addRenderableWidget(Button.builder(Component.literal(">"), b -> { page++; rebuildWidgets(); }).bounds(base + 267, y, 29, 20).build());
        next.active = page < (SceneStore.CAPACITY - 1) / PAGE_SIZE;
        addRenderableWidget(Button.builder(Component.translatable("camera_scenes.markers", toggle(CameraScenes.STORE.showMarkers())), b -> {
            CameraScenes.toggleSettings(minecraft, CameraScenes.STORE.autoStream(), !CameraScenes.STORE.showMarkers(), CameraScenes.STORE.repeatExits());
            rebuildWidgets();
        }).bounds(base + 33, y, 112, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("camera_scenes.auto", toggle(CameraScenes.STORE.autoStream())), b -> {
            CameraScenes.toggleSettings(minecraft, !CameraScenes.STORE.autoStream(), CameraScenes.STORE.showMarkers(), CameraScenes.STORE.repeatExits());
            rebuildWidgets();
        }).bounds(base + 149, y, 114, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("camera_scenes.repeat_exit", toggle(CameraScenes.STORE.repeatExits())), b -> {
            CameraScenes.toggleSettings(minecraft, CameraScenes.STORE.autoStream(), CameraScenes.STORE.showMarkers(), !CameraScenes.STORE.repeatExits());
            rebuildWidgets();
        }).bounds(base + 33, y + 23, 230, 20).build());
    }

    private Component toggle(boolean value) {
        return Component.translatable(value ? "options.on" : "options.off");
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        int y = Math.max(26, height / 2 - 86);
        graphics.centeredText(font, Component.translatable("camera_scenes.page", page + 1, (SceneStore.CAPACITY + PAGE_SIZE - 1) / PAGE_SIZE), width / 2, y - 16, 0xffffffff);
    }
}
