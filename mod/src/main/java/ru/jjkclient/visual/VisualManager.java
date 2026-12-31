package ru.jjkclient.visual;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.ParticlesMode;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;
import ru.jjkclient.config.ModConfig;

/**
 * Настройки вкладки VISUALS, которые меняют сам игровой клиент:
 * буст FPS (через опции игры), стретч 4:3 (через размер окна) и следы снега (частицы).
 *
 * В Minecraft 1.20.1 поля GameOptions приватные, поэтому доступ к опциям
 * идёт через публичные getter'ы, возвращающие SimpleOption: getValue/setValue.
 */
public class VisualManager {
    private static ModConfig config;

    // Исходные значения опций, чтобы честно откатить буст при возврате на 0
    private static boolean originalsSaved = false;
    private static ParticlesMode originalParticles;
    private static boolean originalShadows;
    private static boolean originalVsync;
    private static int originalFramerate;
    private static int originalMipmap;
    private static int appliedBoost = -1;

    private static boolean stretchApplied = false;
    private static int[] originalWindowSize = null;

    private static int snowTick = 0;

    public static void init(ModConfig cfg) {
        config = cfg;
    }

    public static void tick(MinecraftClient client) {
        if (client.player == null || client.world == null) return;
        applyFpsBoost(client);
        applyStretch(client);
        applySnowTrails(client);
    }

    private static void applyFpsBoost(MinecraftClient client) {
        int boost = config.visuals.fpsBoost;
        if (boost == appliedBoost) return;
        if (!originalsSaved) {
            originalParticles = client.options.getParticles().getValue();
            originalShadows = client.options.getEntityShadows().getValue();
            originalVsync = client.options.getEnableVsync().getValue();
            originalFramerate = client.options.getMaxFps().getValue();
            originalMipmap = client.options.getMipmapLevels().getValue();
            originalsSaved = true;
        }
        if (boost <= 0) {
            client.options.getParticles().setValue(originalParticles);
            client.options.getEntityShadows().setValue(originalShadows);
            client.options.getEnableVsync().setValue(originalVsync);
            client.options.getMaxFps().setValue(originalFramerate);
            client.options.getMipmapLevels().setValue(originalMipmap);
        } else {
            client.options.getParticles().setValue(ParticlesMode.MIN);
            if (boost >= 2) {
                client.options.getEntityShadows().setValue(false);
                client.options.getEnableVsync().setValue(false);
            }
            if (boost >= 3) {
                client.options.getMaxFps().setValue(120);
                client.options.getMipmapLevels().setValue(0);
            }
        }
        client.options.write();
        appliedBoost = boost;
    }

    private static void applyStretch(MinecraftClient client) {
        boolean want = config.visuals.stretch;
        if (want == stretchApplied) return;
        long handle = client.getWindow().getHandle();
        int[] w = new int[1];
        int[] h = new int[1];
        GLFW.glfwGetWindowSize(handle, w, h);
        if (want) {
            originalWindowSize = new int[]{w[0], h[0]};
            int newWidth = Math.round(h[0] * 4.0f / 3.0f);
            GLFW.glfwSetWindowSize(handle, newWidth, h[0]);
        } else if (originalWindowSize != null) {
            GLFW.glfwSetWindowSize(handle, originalWindowSize[0], originalWindowSize[1]);
        }
        stretchApplied = want;
    }

    private static void applySnowTrails(MinecraftClient client) {
        if (!config.visuals.snowTrails) return;
        if (++snowTick % 4 != 0) return;
        PlayerEntity player = client.player;
        if (!player.isOnGround()) return;
        BlockPos below = player.getBlockPos().down();
        if (!client.world.getBlockState(below).isOf(Blocks.SNOW)
                && !client.world.getBlockState(below).isOf(Blocks.SNOW_BLOCK)
                && !client.world.getBlockState(below).isOf(Blocks.POWDER_SNOW)) return;
        double x = player.getX() + (client.world.random.nextDouble() - 0.5) * 0.6;
        double y = player.getY();
        double z = player.getZ() + (client.world.random.nextDouble() - 0.5) * 0.6;
        client.world.addParticle(ParticleTypes.CLOUD, x, y, z, 0, 0.02, 0);
    }
}
