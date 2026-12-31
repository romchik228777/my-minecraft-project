package ru.jjkclient.cosmetics;

import java.awt.image.BufferedImage;

/**
 * Процедурная пиксель-арт генерация текстур 16x16 для ресурспака.
 * Это рабочие заглушки в JJK-стиле; авторскую графику можно положить вместо них
 * (формат описан в README, файл: assets/minecraft/textures/item/<item>.png).
 */
public final class PackArt {
    private PackArt() {
    }

    private static int argb(int a, int r, int g, int b) {
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static void set(BufferedImage img, int x, int y, int color) {
        if (x >= 0 && x < 16 && y >= 0 && y < 16) img.setRGB(x, y, color);
    }

    /** Золотое яблоко, перекрашенное в проклятую энергию */
    public static BufferedImage goldenApple() {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double dx = x - 7.5;
                double dy = (y - 9) * 1.1;
                double dist = Math.sqrt(dx * dx + dy * dy);
                if (dist < 5) {
                    double t = dist / 5;
                    int r = (int) (199 - 120 * t);
                    int g = (int) (125 - 100 * t);
                    int b = (int) (255 - 60 * t);
                    img.setRGB(x, y, argb(255, r, g, b));
                }
            }
        }
        // Блик
        set(img, 5, 6, argb(255, 230, 200, 255));
        set(img, 6, 6, argb(255, 230, 200, 255));
        set(img, 5, 7, argb(255, 230, 200, 255));
        // Черешок и лист
        set(img, 8, 4, argb(255, 90, 60, 30));
        set(img, 8, 5, argb(255, 90, 60, 30));
        for (int i = 0; i < 4; i++) {
            set(img, 9 + i, 3 + i / 2, argb(255, 60, 180, 75));
        }
        return img;
    }

    /** Меч с лезвием цвета проклятой энергии */
    public static BufferedImage ironSword() {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        // Рукоять и навершие
        set(img, 1, 14, argb(255, 110, 70, 40));
        set(img, 2, 13, argb(255, 110, 70, 40));
        set(img, 0, 15, argb(255, 200, 160, 60));
        // Крестовина
        set(img, 2, 11, argb(255, 255, 200, 40));
        set(img, 3, 12, argb(255, 255, 200, 40));
        set(img, 4, 13, argb(255, 255, 200, 40));
        // Лезвие по диагонали, толщина 2 пикселя
        for (int i = 0; i < 10; i++) {
            set(img, 4 + i, 11 - i, argb(255, 203, 184, 240));
            set(img, 5 + i, 11 - i, argb(255, 156, 110, 220));
        }
        // Острие и блик
        set(img, 14, 1, argb(255, 240, 230, 255));
        set(img, 8, 6, argb(255, 240, 230, 255));
        return img;
    }

    /** Тотем бессмертия в фиолетовой стилистике */
    public static BufferedImage totem() {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 1; y <= 14; y++) {
            for (int x = 4; x <= 11; x++) {
                boolean border = x == 4 || x == 11 || y == 1 || y == 14;
                img.setRGB(x, y, border ? argb(255, 157, 78, 221) : argb(255, 60, 20, 90));
            }
        }
        // Светящиеся глаза
        for (int y = 5; y <= 6; y++) {
            for (int x = 5; x <= 6; x++) set(img, x, y, argb(255, 230, 200, 255));
            for (int x = 9; x <= 10; x++) set(img, x, y, argb(255, 230, 200, 255));
        }
        // Пасть
        for (int x = 6; x <= 9; x++) set(img, x, 10, argb(255, 16, 8, 24));
        return img;
    }
}
