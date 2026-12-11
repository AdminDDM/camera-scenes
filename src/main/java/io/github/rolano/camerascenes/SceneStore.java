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
    private final String[] bindings = new String[CAPACITY];
    private boolean autoStream = true;
    private boolean showMarkers = true;
    private boolean repeatExits = true;
    private boolean migrated;

    private record FileData(Scene[] scenes, Boolean autoStream, Boolean showMarkers, String[] bindings, Boolean repeatExits, Boolean migrated) {}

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
            if (data.bindings != null) System.arraycopy(data.bindings, 0, bindings, 0, Math.min(data.bindings.length, CAPACITY));
            if (data.autoStream != null) autoStream = data.autoStream;
            if (data.showMarkers != null) showMarkers = data.showMarkers;
            if (data.repeatExits != null) repeatExits = data.repeatExits;
            migrated = Boolean.TRUE.equals(data.migrated);
        } catch (JsonParseException e) {
            throw new IOException("Invalid camera configuration", e);
        }
    }

    Scene get(int index) {
        return index >= 0 && index < CAPACITY ? scenes[index] : null;
    }

    String binding(int index) {
        return bindings[index];
    }

    int firstFree() {
        for (int i = 0; i < CAPACITY; i++) if (scenes[i] == null) return i;
        return -1;
    }

    void put(int index, Scene scene) throws IOException {
        put(index, scene, bindings[index]);
    }

    void put(int index, Scene scene, String binding) throws IOException {
        Scene[] next = scenes.clone();
        String[] keys = bindings.clone();
        next[index] = scene;
        keys[index] = scene == null ? null : binding;
        save(new FileData(next, autoStream, showMarkers, keys, repeatExits, migrated));
        scenes[index] = scene;
        bindings[index] = keys[index];
    }

    boolean autoStream() { return autoStream; }
    boolean showMarkers() { return showMarkers; }
    boolean repeatExits() { return repeatExits; }
    boolean migrated() { return migrated; }

    void settings(boolean auto, boolean markers, boolean repeat) throws IOException {
        save(new FileData(scenes, auto, markers, bindings, repeat, migrated));
        autoStream = auto;
        showMarkers = markers;
        repeatExits = repeat;
    }

    void migrate(String[] old) throws IOException {
        if (migrated) return;
        String[] keys = bindings.clone();
        for (int i = 0; i < CAPACITY; i++) if (scenes[i] != null && keys[i] == null) keys[i] = old[i];
        save(new FileData(scenes, autoStream, showMarkers, keys, repeatExits, true));
        System.arraycopy(keys, 0, bindings, 0, CAPACITY);
        migrated = true;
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
