package ru.jjkclient.util;

import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Matrix3f;

/**
 * Рисует текстурированный куб в мировых координатах.
 * Используется для аксессуаров, чтобы не тащить полноценную модельную систему.
 */
public final class BoxRenderer {
    private BoxRenderer() {
    }

    /**
     * @param cx, cy, cz — центр куба в мировых координатах
     * @param sx, sy, sz — размеры куба в блоках
     * @param yawDegrees — поворот вокруг вертикали (yaw игрока)
     */
    public static void drawBox(MatrixStack matrices, VertexConsumerProvider consumers, Identifier texture,
                               double cx, double cy, double cz, double sx, double sy, double sz, float yawDegrees) {
        VertexConsumer vc = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(texture));
        Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
        Matrix3f normalMatrix = matrices.peek().getNormalMatrix();

        float hx = (float) sx / 2f;
        float hy = (float) sy / 2f;
        float hz = (float) sz / 2f;
        float yaw = (float) Math.toRadians(yawDegrees);
        float cos = (float) Math.cos(yaw);
        float sin = (float) Math.sin(yaw);

        // Индекс вершины: a*4 + b*2 + c, где a/b/c = 0 (минус) или 1 (плюс) по X/Y/Z
        float[][] corners = new float[8][3];
        int i = 0;
        for (int a = 0; a <= 1; a++) {
            for (int b = 0; b <= 1; b++) {
                for (int c = 0; c <= 1; c++) {
                    float lx = (a == 0 ? -hx : hx);
                    float ly = (b == 0 ? -hy : hy);
                    float lz = (c == 0 ? -hz : hz);
                    float rx = lx * cos + lz * sin;
                    float rz = -lx * sin + lz * cos;
                    corners[i++] = new float[]{(float) cx + rx, (float) cy + ly, (float) cz + rz};
                }
            }
        }

        // Шесть граней куба: четыре индекса вершин + локальная нормаль
        quad(vc, positionMatrix, normalMatrix, corners, new int[]{0, 1, 3, 2}, -1, 0, 0, cos, sin); // left
        quad(vc, positionMatrix, normalMatrix, corners, new int[]{4, 6, 7, 5}, 1, 0, 0, cos, sin);  // right
        quad(vc, positionMatrix, normalMatrix, corners, new int[]{0, 4, 5, 1}, 0, -1, 0, cos, sin); // bottom
        quad(vc, positionMatrix, normalMatrix, corners, new int[]{2, 3, 7, 6}, 0, 1, 0, cos, sin);  // top
        quad(vc, positionMatrix, normalMatrix, corners, new int[]{0, 2, 6, 4}, 0, 0, -1, cos, sin); // back
        quad(vc, positionMatrix, normalMatrix, corners, new int[]{1, 5, 7, 3}, 0, 0, 1, cos, sin);  // front
    }

    private static void quad(VertexConsumer vc, Matrix4f positionMatrix, Matrix3f normalMatrix,
                             float[][] corners, int[] indices,
                             float nx, float ny, float nz, float cos, float sin) {
        // Нормаль поворачиваем так же, как вершины
        float rnx = nx * cos + nz * sin;
        float rnz = -nx * sin + nz * cos;
        float[][] uvs = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
        for (int k = 0; k < 4; k++) {
            float[] p = corners[indices[k]];
            vc.vertex(positionMatrix, p[0], p[1], p[2])
                    .color(255, 255, 255, 255)
                    .texture(uvs[k][0], uvs[k][1])
                    .overlay(OverlayTexture.DEFAULT_UV)
                    .light(LightmapTextureManager.MAX_LIGHT_COORDINATE)
                    .normal(normalMatrix, rnx, ny, rnz)
                    .next();
        }
    }
}
