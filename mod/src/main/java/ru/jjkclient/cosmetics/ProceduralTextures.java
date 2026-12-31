package ru.jjkclient.cosmetics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import ru.jjkclient.JjkClient;

import java.util.Random;

/**
 * Процедурная генерация текстур для аксессуаров.
 * Так модели работают сразу, без внешних ассетов.
 * Для авторской графики замените генераторы на загрузку своих PNG (см. README).
 */
public class ProceduralTextures {
    public static Identifier gojoHair;
    public static Identifier gojoBand;
    public static Identifier gold;

    public static void init() {
        gojoHair = register("gojo_hair", createHair());
        gojoBand = register("gojo_band", createBand());
        gold = register("gold", createGold());
    }

    private static Identifier register(String name, NativeImage image) {
        Identifier id = new Identifier(JjkClient.MOD_ID, "textures/" + name + ".png");
        NativeImageBackedTexture texture = new NativeImageBackedTexture(image);
        MinecraftClient.getInstance().getTextureManager().registerTexture(id, texture);
        return id;
    }

    /** NativeImage использует формат ABGR, поэтому конвертируем RGBA вручную */
    private static int rgba(int r, int g, int b, int a) {
        return (a << 24) | (b << 16) | (g << 8) | r;
    }

    /** Бело-серебристые волосы с вертикальной пряди */
    private static NativeImage createHair() {
        NativeImage image = new NativeImage(16, 16, false);
        Random random = new Random(42);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int shade = 215 + random.nextInt(40);
                if (x % 5 == 0) shade = Math.max(150, shade - 45); // тени между прядями
                image.setColor(x, y, rgba(shade, shade, Math.min(255, shade + 10), 255));
            }
        }
        return image;
    }

    /** Тёмная повязка с светящимся фиолетовым глазом */
    private static NativeImage createBand() {
        NativeImage image = new NativeImage(16, 16, false);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                boolean eyeZone = y >= 6 && y <= 9 && x >= 3 && x <= 12;
                if (eyeZone && x >= 4 && x <= 7) {
                    // Светящийся глаз проклятой энергии
                    image.setColor(x, y, rgba(199, 125, 255, 255));
                } else if (eyeZone) {
                    image.setColor(x, y, rgba(16, 12, 24, 255));
                } else {
                    image.setColor(x, y, rgba(0, 0, 0, 0));
                }
            }
        }
        return image;
    }

    /** Золото для часов с тёмной окантовкой */
    private static NativeImage createGold() {
        NativeImage image = new NativeImage(16, 16, false);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                boolean border = x == 0 || y == 0 || x == 15 || y == 15;
                if (border) {
                    image.setColor(x, y, rgba(120, 84, 20, 255));
                } else {
                    int shine = ((x + y) % 6 == 0) ? 40 : 0;
                    image.setColor(x, y, rgba(255, Math.min(255, 180 + shine), 40, 255));
                }
            }
        }
        return image;
    }
}
