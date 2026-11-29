package dev.blend;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public final class Config {
    public Map<String, Boolean> enabled = new HashMap<>();
    public Map<String, int[]> positions = new HashMap<>();
    public Theme theme = Theme.MONO;
    public int version;
    public float handX = 0.10f, handY = -0.05f, handZ = -0.10f;
    public int crosshairSize = 5, crosshairGap = 3;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Config instance = new Config();

    public static Config get() {
        return instance;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("blendvisuals.json");
    }

    public static void load() {
        try {
            if (Files.exists(file())) {
                Config loaded = GSON.fromJson(Files.readString(file()), Config.class);
                if (loaded != null) instance = loaded;
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[BlendVisuals] Не удалось прочитать конфиг: " + e.getMessage());
        }
        if (instance.enabled == null) instance.enabled = new HashMap<>();
        if (instance.positions == null) instance.positions = new HashMap<>();
        // Обновление с первой версии: один раз включаем новую чёрно-белую тему.
        if (instance.theme == null || instance.version < 2) instance.theme = Theme.MONO;
        instance.version = 2;
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException e) {
            System.err.println("[BlendVisuals] Не удалось сохранить конфиг: " + e.getMessage());
        }
    }
}
