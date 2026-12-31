package ru.jjkclient.config;

/**
 * Вся конфигурация мода. Gson сериализует это в config/jjk-client.json.
 * Поля public, чтобы экран меню мог менять их напрямую.
 */
public class ModConfig {
    public Visuals visuals = new Visuals();
    public Accessories accessories = new Accessories();
    public Kill kill = new Kill();

    /** Гарантируем, что вложенные объекты не null после десериализации старого конфига */
    public void normalize() {
        if (visuals == null) visuals = new Visuals();
        if (accessories == null) accessories = new Accessories();
        if (kill == null) kill = new Kill();
        if (kill.variant == null) kill.variant = Kill.VARIANTS[0];
    }

    public static class Visuals {
        public boolean eventHud = true;
        public boolean coords = true;
        public int coordsX = 8;
        public int coordsY = 8;
        public boolean customCrosshair = true;
        /** 0 — выключен, 1..3 — агрессивность оптимизации */
        public int fpsBoost = 0;
        public boolean stretch = false;
        public boolean snowTrails = true;
        public boolean customTextures = false;
    }

    public static class Accessories {
        public boolean gojoHead = true;
        public boolean rolex = true;
    }

    public static class Kill {
        public static final String[] VARIANTS = {"HOLLOW_PURPLE", "VOID_ERASE", "CURSE_RING"};
        public boolean enabled = true;
        public String variant = VARIANTS[0];
        /** Интенсивность эффекта: 0.2 .. 2.0 */
        public float intensity = 1.0f;
        public boolean sound = true;
        public float soundVolume = 0.8f;
    }
}
