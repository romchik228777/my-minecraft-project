package ru.jjkclient.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import ru.jjkclient.config.ModConfig;

import java.util.List;
import java.util.Locale;

/**
 * HUD-оверлей: панель координат, кастомный прицел и баннер эвентов.
 * Рисуется через HudRenderCallback поверх игрового HUD.
 */
public class HudRenderer {
    private static ModConfig config;

    private static boolean eventActive = false;
    private static String eventName = "";
    private static int eventTimeLeft = 0;
    private static int eventDuration = 0;
    private static String lastServerKey = "";

    public static void init(ModConfig cfg) {
        config = cfg;
    }

    public static void showDemo() {
        showEvent("КОЛЛАБОРАЦИЯ // EVT", 60);
    }

    public static void showEvent(String name, int seconds) {
        eventActive = true;
        eventName = name;
        eventTimeLeft = seconds;
        eventDuration = seconds;
    }

    public static void tick(MinecraftClient client) {
        if (eventActive) {
            eventTimeLeft--;
            if (eventTimeLeft <= 0) eventActive = false;
        }
        // Автоматическое определение целевых серверов по адресу подключения.
        // Реальное определение начала эвента по пакетам сервера — отдельная итерация.
        String serverKey = currentServerKey(client);
        if (!serverKey.equals(lastServerKey)) {
            lastServerKey = serverKey;
            if (config.visuals.eventHud && !serverKey.isEmpty()) {
                String lowered = serverKey.toLowerCase(Locale.ROOT);
                if (lowered.contains("holywars") || lowered.contains("holyworld")) {
                    showEvent("HOLY WORLD // EVT", 120);
                } else if (lowered.contains("fun-time") || lowered.contains("funtime")) {
                    showEvent("FUN TIME // EVT", 120);
                }
            }
        }
    }

    private static String currentServerKey(MinecraftClient client) {
        if (client.isInSingleplayer() || client.getCurrentServerEntry() == null) return "";
        return client.getCurrentServerEntry().address;
    }

    public static void onHud(DrawContext context, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return;
        if (config.visuals.coords) drawCoords(context, client);
        if (config.visuals.customCrosshair) drawCrosshair(context, client);
        if (eventActive) drawEvent(context, client);
    }

    private static void drawCoords(DrawContext context, MinecraftClient client) {
        BlockPos pos = client.player.getBlockPos();
        Vec3d d = client.player.getPos();
        String biome = client.world.getBiome(pos).getKey()
                .map(key -> key.getValue().toString()).orElse("unknown");
        List<String> lines = List.of(
                String.format(Locale.ROOT, "XYZ: %.1f / %.1f / %.1f", d.x, d.y, d.z),
                "Направление: " + direction(client.player.getYaw()),
                "Биом: " + biome,
                "Измерение: " + client.world.getRegistryKey().getValue()
        );
        int x = config.visuals.coordsX;
        int y = config.visuals.coordsY;
        for (String line : lines) {
            // Двойной вывод даёт эффект свечения
            context.drawTextWithShadow(client.textRenderer, line, x + 1, y + 1, 0x3C096C);
            context.drawTextWithShadow(client.textRenderer, line, x, y, 0xE0AAFF);
            y += 11;
        }
    }

    private static String direction(float yaw) {
        float normalized = ((yaw % 360) + 360) % 360;
        if (normalized < 45 || normalized >= 315) return "ЮГ (S)";
        if (normalized < 135) return "ЗАПАД (W)";
        if (normalized < 225) return "СЕВЕР (N)";
        return "ВОСТОК (E)";
    }

    private static void drawCrosshair(DrawContext context, MinecraftClient client) {
        int cx = client.getWindow().getScaledWidth() / 2;
        int cy = client.getWindow().getScaledHeight() / 2;
        context.fill(cx - 6, cy, cx - 2, cy + 1, 0x90C77DFF);
        context.fill(cx + 2, cy, cx + 6, cy + 1, 0x90C77DFF);
        context.fill(cx, cy - 6, cx + 1, cy - 2, 0x90C77DFF);
        context.fill(cx, cy + 2, cx + 1, cy + 6, 0x90C77DFF);
    }

    private static void drawEvent(DrawContext context, MinecraftClient client) {
        int cx = client.getWindow().getScaledWidth() / 2;
        int y = 30;
        context.fill(cx - 170, y - 6, cx + 170, y + 48, 0x80140021);
        context.drawCenteredTextWithShadow(client.textRenderer, eventName, cx, y, 0xC77DFF);
        String time = String.format(Locale.ROOT, "%02d:%02d", eventTimeLeft / 60, eventTimeLeft % 60);
        context.drawCenteredTextWithShadow(client.textRenderer, time, cx, y + 13, 0xE0AAFF);
        int progress = eventDuration == 0 ? 0 : eventTimeLeft * 300 / eventDuration;
        context.fill(cx - 150, y + 28, cx + 150, y + 33, 0xFF2A0A3A);
        context.fill(cx - 150, y + 28, cx - 150 + progress, y + 33, 0xFF9D4EDD);
    }
}
