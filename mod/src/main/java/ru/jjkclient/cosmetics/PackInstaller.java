package ru.jjkclient.cosmetics;

import net.fabricmc.loader.api.FabricLoader;
import ru.jjkclient.JjkClient;
import ru.jjkclient.config.ModConfig;

import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Установка кастомных текстур через ресурспак.
 * Мод сам генерирует jjk-cursed-pack.zip в папку resourcepacks=.minecraft
 * и прописывает его в options.txt. Отключение удаляет пак и запись из конфига игры.
 */
public class PackInstaller {
    private static final String PACK_FILE = "jjk-cursed-pack.zip";
    private static final String PACK_ID = "file/" + PACK_FILE;
    private static ModConfig config;

    public static void init(ModConfig cfg) {
        config = cfg;
    }

    public static void apply(ModConfig cfg) {
        config = cfg;
        if (config.visuals.customTextures) {
            install();
        } else {
            remove();
        }
    }

    public static void install() {
        try {
            Path gameDir = FabricLoader.getInstance().getGameDir();
            Path packsDir = gameDir.resolve("resourcepacks");
            Files.createDirectories(packsDir);
            Path packPath = packsDir.resolve(PACK_FILE);
            if (!Files.exists(packPath)) {
                Files.write(packPath, buildPackBytes());
                JjkClient.LOGGER.info("Ресурспак JJK создан: {}", packPath);
            }
            enableInOptions(gameDir);
        } catch (Exception e) {
            JjkClient.LOGGER.warn("Не удалось установить ресурспак", e);
        }
    }

    public static void remove() {
        try {
            Path gameDir = FabricLoader.getInstance().getGameDir();
            Files.deleteIfExists(gameDir.resolve("resourcepacks").resolve(PACK_FILE));
            disableInOptions(gameDir);
        } catch (Exception e) {
            JjkClient.LOGGER.warn("Не удалось удалить ресурспак", e);
        }
    }

    private static byte[] buildPackBytes() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            putString(zip, "pack.mcmeta",
                    "{\n  \"pack\": {\n    \"pack_format\": 15,\n    \"description\": \"JJK Cursed Pack\"\n  }\n}");
            putPng(zip, "assets/minecraft/textures/item/golden_apple.png", PackArt.goldenApple());
            putPng(zip, "assets/minecraft/textures/item/iron_sword.png", PackArt.ironSword());
            putPng(zip, "assets/minecraft/textures/item/totem_of_undying.png", PackArt.totem());
        }
        return bytes.toByteArray();
    }

    private static void putString(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes("UTF-8"));
        zip.closeEntry();
    }

    private static void putPng(ZipOutputStream zip, String name, java.awt.image.BufferedImage image) throws IOException {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "png", png);
        zip.putNextEntry(new ZipEntry(name));
        zip.write(png.toByteArray());
        zip.closeEntry();
    }

    private static List<String> parseList(String value) {
        List<String> result = new ArrayList<>();
        String inner = value.trim();
        if (inner.startsWith("[") && inner.endsWith("]")) {
            inner = inner.substring(1, inner.length() - 1);
        }
        for (String item : inner.split(",")) {
            if (!item.isBlank()) result.add(item);
        }
        return result;
    }

    private static String formatList(List<String> packs) {
        return "[" + String.join(",", packs) + "]";
    }

    private static void enableInOptions(Path gameDir) throws IOException {
        Path options = gameDir.resolve("options.txt");
        List<String> lines = Files.exists(options) ? Files.readAllLines(options) : new ArrayList<>();
        boolean changed = false;
        boolean found = false;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith("resourcePacks:")) {
                found = true;
                List<String> packs = parseList(lines.get(i).substring("resourcePacks:".length()));
                if (!packs.contains(PACK_ID)) {
                    packs.add(PACK_ID);
                    lines.set(i, "resourcePacks:" + formatList(packs));
                    changed = true;
                }
                break;
            }
        }
        if (!found) {
            List<String> packs = new ArrayList<>();
            packs.add("vanilla");
            packs.add(PACK_ID);
            lines.add("resourcePacks:" + formatList(packs));
            changed = true;
        }
        if (changed) Files.write(options, lines);
    }

    private static void disableInOptions(Path gameDir) throws IOException {
        Path options = gameDir.resolve("options.txt");
        if (!Files.exists(options)) return;
        List<String> lines = Files.readAllLines(options);
        boolean changed = false;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith("resourcePacks:")) {
                List<String> packs = parseList(lines.get(i).substring("resourcePacks:".length()));
                if (packs.remove(PACK_ID)) {
                    lines.set(i, "resourcePacks:" + formatList(packs));
                    changed = true;
                }
                break;
            }
        }
        if (changed) Files.write(options, lines);
    }
}
