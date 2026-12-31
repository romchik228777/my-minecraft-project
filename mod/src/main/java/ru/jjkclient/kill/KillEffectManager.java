package ru.jjkclient.kill;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import ru.jjkclient.config.ModConfig;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Эффект «стирания» при смерти игрока (вкладка KILL EFFECT).
 * Клиентская реализация без миксинов: tick сканирует игроков мира
 * и реагирует на переход в мёртвое состояние. Работает на любом сервере.
 */
public class KillEffectManager {
    private static final Vector3f PURPLE = new Vector3f(0.62f, 0.15f, 1.0f);
    private static final Vector3f DEEP_PURPLE = new Vector3f(0.30f, 0.05f, 0.55f);

    private static ModConfig config;
    private static final Set<UUID> processed = new HashSet<>();
    private static boolean initialized = false;

    public static void init(ModConfig cfg) {
        config = cfg;
    }

    public static void tick(MinecraftClient client) {
        if (client.world == null || client.player == null) {
            processed.clear();
            initialized = false;
            return;
        }
        if (!initialized) {
            // При входе в мир не проигрываем эффект для уже мёртвых игроков
            for (PlayerEntity player : client.world.getPlayers()) {
                processed.add(player.getUuid());
            }
            initialized = true;
            return;
        }
        for (PlayerEntity player : client.world.getPlayers()) {
            UUID id = player.getUuid();
            if (processed.contains(id)) continue;
            if (player.isDead() || player.getHealth() <= 0.0f) {
                processed.add(id);
                if (config.kill.enabled) {
                    spawnEffect(client, player);
                }
            }
        }
    }

    private static void spawnEffect(MinecraftClient client, PlayerEntity player) {
        Vec3d center = player.getPos().add(0, 1.0, 0);
        float intensity = config.kill.intensity;
        String variant = config.kill.variant;
        if ("VOID_ERASE".equals(variant)) {
            voidErase(client, center, intensity);
        } else if ("CURSE_RING".equals(variant)) {
            curseRing(client, center, intensity);
        } else {
            hollowPurple(client, center, intensity);
        }
        if (config.kill.sound) {
            client.world.playSound(null, center.x, center.y, center.z,
                    SoundEvents.ENTITY_GENERIC_EXTINGUISH_FIRE,
                    SoundCategory.PLAYERS, config.kill.soundVolume, 0.5f);
        }
    }

    /** HOLLOW PURPLE: сфера частиц сжимается к центру, как малиново-фиолетовая сфера Годжо */
    private static void hollowPurple(MinecraftClient client, Vec3d c, float intensity) {
        int count = (int) (140 * intensity);
        for (int i = 0; i < count; i++) {
            double theta = client.world.random.nextDouble() * Math.PI * 2;
            double phi = Math.acos(2 * client.world.random.nextDouble() - 1);
            double r = 1.2 + client.world.random.nextDouble() * 0.8;
            double x = c.x + r * Math.sin(phi) * Math.cos(theta);
            double y = c.y + r * Math.cos(phi);
            double z = c.z + r * Math.sin(phi) * Math.sin(theta);
            // Скорость направлена к центру — эффект сжатия сферы
            double vx = (c.x - x) * 2.0;
            double vy = (c.y - y) * 2.0;
            double vz = (c.z - z) * 2.0;
            float scale = 1.0f + client.world.random.nextFloat();
            client.world.addParticle(new DustParticleEffect(PURPLE, scale), x, y, z, vx, vy, vz);
        }
        int flashes = (int) (20 * intensity);
        for (int i = 0; i < flashes; i++) {
            client.world.addParticle(ParticleTypes.FLASH, c.x, c.y, c.z,
                    (client.world.random.nextDouble() - 0.5) * 0.4,
                    (client.world.random.nextDouble() - 0.5) * 0.4,
                    (client.world.random.nextDouble() - 0.5) * 0.4);
        }
    }

    /** VOID ERASE: частицы тянутся вверх, как будто жертву стирает пустота */
    private static void voidErase(MinecraftClient client, Vec3d c, float intensity) {
        int count = (int) (100 * intensity);
        for (int i = 0; i < count; i++) {
            double x = c.x + (client.world.random.nextDouble() - 0.5) * 0.8;
            double z = c.z + (client.world.random.nextDouble() - 0.5) * 0.8;
            double y = c.y + client.world.random.nextDouble() * 1.8 - 0.4;
            Vector3f color = (i % 3 == 0) ? DEEP_PURPLE : PURPLE;
            client.world.addParticle(new DustParticleEffect(color, 1.2f),
                    x, y, z,
                    0, 0.15 + client.world.random.nextDouble() * 0.25, 0);
        }
        int portals = (int) (30 * intensity);
        for (int i = 0; i < portals; i++) {
            client.world.addParticle(ParticleTypes.PORTAL, c.x, c.y + 0.5, c.z,
                    (client.world.random.nextDouble() - 0.5) * 0.3,
                    client.world.random.nextDouble() * 0.4,
                    (client.world.random.nextDouble() - 0.5) * 0.3);
        }
    }

    /** CURSE RING: расширяющееся кольцо проклятой энергии у ног жертвы */
    private static void curseRing(MinecraftClient client, Vec3d c, float intensity) {
        int count = (int) (90 * intensity);
        for (int i = 0; i < count; i++) {
            double angle = client.world.random.nextDouble() * Math.PI * 2;
            double r = 0.3 + client.world.random.nextDouble() * 1.4;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double x = c.x + cos * r;
            double z = c.z + sin * r;
            double y = c.y + (client.world.random.nextDouble() - 0.5) * 0.3 - 0.5;
            client.world.addParticle(new DustParticleEffect(PURPLE, 1.0f),
                    x, y, z,
                    cos * 0.08, 0.05, sin * 0.08);
        }
    }
}
