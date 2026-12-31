package ru.jjkclient.cosmetics;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import ru.jjkclient.config.ModConfig;
import ru.jjkclient.util.BoxRenderer;

/**
 * Косметика на собственном персонаже (вкладка ACCESSORIES).
 * Рисуется в мире через WorldRenderEvents.AFTER_ENTITIES.
 * Позиции привязаны к yaw и высоте игрока; точная анимация по позам рук/heads — следующая итерация.
 */
public class AccessoryRenderer {
    private static ModConfig config;

    public static void init(ModConfig cfg) {
        config = cfg;
    }

    public static void onAfterEntities(WorldRenderContext context) {
        if (!config.accessories.gojoHead && !config.accessories.rolex) return;
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null) return;
        VertexConsumerProvider consumers = context.consumers();
        if (consumers == null) return;

        MatrixStack matrices = context.matrixStack();
        Vec3d camera = context.camera().getPos();
        Vec3d pos = player.getPos();
        float yaw = player.getYaw();

        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);

        if (config.accessories.gojoHead) {
            double headY = pos.y + player.getStandingEyeHeight() - 0.10;
            // Белые волосы: куб чуть больше головы игрока
            BoxRenderer.drawBox(matrices, consumers, ProceduralTextures.gojoHair,
                    pos.x, headY, pos.z, 0.58, 0.58, 0.58, yaw);
            // Повязка с проклятой энергией поверх волос
            BoxRenderer.drawBox(matrices, consumers, ProceduralTextures.gojoBand,
                    pos.x, headY + 0.02, pos.z, 0.60, 0.16, 0.60, yaw);
        }

        if (config.accessories.rolex) {
            // Приблизительная позиция на левой руке вдоль поворота игрока
            double angle = Math.toRadians(yaw);
            double ox = Math.cos(angle) * 0.35;
            double oz = -Math.sin(angle) * 0.35;
            BoxRenderer.drawBox(matrices, consumers, ProceduralTextures.gold,
                    pos.x + ox, pos.y + 0.95, pos.z + oz, 0.20, 0.12, 0.20, yaw);
        }

        matrices.pop();
    }
}
