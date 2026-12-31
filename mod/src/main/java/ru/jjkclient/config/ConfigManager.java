package ru.jjkclient.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import ru.jjkclient.JjkClient;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;

public class ConfigManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static File configFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("jjk-client.json").toFile();
    }

    public static ModConfig load() {
        try {
            File file = configFile();
            if (file.exists()) {
                try (FileReader reader = new FileReader(file)) {
                    ModConfig config = GSON.fromJson(reader, ModConfig.class);
                    if (config != null) {
                        config.normalize();
                        return config;
                    }
                }
            }
        } catch (Exception e) {
            JjkClient.LOGGER.warn("Не удалось прочитать конфиг, создаём значения по умолчанию", e);
        }
        return new ModConfig();
    }

    public static void save(ModConfig config) {
        try {
            File file = configFile();
            file.getParentFile().mkdirs();
            try (FileWriter writer = new FileWriter(file)) {
                GSON.toJson(config, writer);
            }
        } catch (Exception e) {
            JjkClient.LOGGER.warn("Не удалось сохранить конфиг", e);
        }
    }
}
