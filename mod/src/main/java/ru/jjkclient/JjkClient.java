package ru.jjkclient;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.jjkclient.config.ConfigManager;
import ru.jjkclient.config.ModConfig;
import ru.jjkclient.cosmetics.AccessoryRenderer;
import ru.jjkclient.cosmetics.PackInstaller;
import ru.jjkclient.cosmetics.ProceduralTextures;
import ru.jjkclient.hud.HudRenderer;
import ru.jjkclient.kill.KillEffectManager;
import ru.jjkclient.menu.JjkScreen;
import ru.jjkclient.visual.VisualManager;

public class JjkClient implements ClientModInitializer {
    public static final String MOD_ID = "jjk-client";
    public static final Logger LOGGER = LoggerFactory.getLogger("JJK-Client");

    private static ModConfig config;
    private static KeyBinding menuKey;

    @Override
    public void onInitializeClient() {
        config = ConfigManager.load();
        ProceduralTextures.init();
        VisualManager.init(config);
        KillEffectManager.init(config);
        AccessoryRenderer.init(config);
        HudRenderer.init(config);
        PackInstaller.init(config);
        // Применяем сохранённые настройки ресурспака при старте клиента
        PackInstaller.apply(config);

        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.jjk.menu",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                "category.jjk.menu"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) {
                if (client.currentScreen instanceof JjkScreen) {
                    client.setScreen(null);
                } else if (client.currentScreen == null && client.player != null) {
                    client.setScreen(new JjkScreen(config));
                }
            }
            VisualManager.tick(client);
            KillEffectManager.tick(client);
            HudRenderer.tick(client);
        });

        HudRenderCallback.EVENT.register(HudRenderer::onHud);
        WorldRenderEvents.AFTER_ENTITIES.register(AccessoryRenderer::onAfterEntities);
        LOGGER.info("JJK Client инициализирован");
    }

    public static ModConfig config() {
        return config;
    }

    public static void saveConfig() {
        ConfigManager.save(config);
    }
}
