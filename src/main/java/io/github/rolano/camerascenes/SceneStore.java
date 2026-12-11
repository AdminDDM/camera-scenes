package io.github.rolano.camerascenes;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

final class SceneStore {
    static final int CAPACITY = 50;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path path;
    private final Scene[] scenes = new Scene[CAPACITY];
    private boolean autoStream = true;
    private boolean showMarkers = true;

    private record FileData(Scene[] scenes, Boolean autoStream, Boolean showMarkers) {}

    SceneStore(Path path) {
        this.path = path;
    }

    void load() throws IOException {
        if (!Files.exists(path)) return;
        try (Reader reader = Files.newBufferedReader(path)) {
            FileData data = GSON.fromJson(reader, FileData.class);
            if (data == null) throw new IOException("Empty camera configuration");
            if (data.scenes != null) {
                for (int i = 0; i < Math.min(data.scenes.length, CAPACITY); i++) {
                    Scene scene = data.scenes[i];
                    if (scene != null && scene.valid()) scenes[i] = scene;
                }
            }
            if (data.autoStream != null) autoStream = data.autoStream;
            if (data.showMarkers != null) showMarkers = data.showMarkers;
        } catch (JsonParseException e) {
            throw new IOException("Invalid camera configuration", e);
        }
    }

    Scene get(int index) {
        return index >= 0 && index < CAPACITY ? scenes[index] : null;
    }

    int firstFree() {
        for (int i = 0; i < CAPACITY; i++) if (scenes[i] == null) return i;
        return -1;
    }

    void put(int index, Scene scene) throws IOException {
        Scene[] next = scenes.clone();
        next[index] = scene;
        save(new FileData(next, autoStream, showMarkers));
        scenes[index] = scene;
    }

    boolean autoStream() { return autoStream; }
    boolean showMarkers() { return showMarkers; }

    void settings(boolean auto, boolean markers) throws IOException {
        save(new FileData(scenes, auto, markers));
        autoStream = auto;
        showMarkers = markers;
    }

    private void save(FileData data) throws IOException {
        Files.createDirectories(path.getParent());
        Path temp = Files.createTempFile(path.getParent(), "camera-scenes-", ".tmp");
        try {
            try (Writer writer = Files.newBufferedWriter(temp)) {
                GSON.toJson(data, writer);
            }
            try {
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
