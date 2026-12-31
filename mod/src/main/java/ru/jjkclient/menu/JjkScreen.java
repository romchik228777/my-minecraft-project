package ru.jjkclient.menu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import ru.jjkclient.JjkClient;
import ru.jjkclient.config.ModConfig;
import ru.jjkclient.cosmetics.PackInstaller;
import ru.jjkclient.hud.HudRenderer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Внутриигровое меню (Right Shift по умолчанию).
 * Три вкладки: VISUALS, ACCESSORIES, KILL EFFECT.
 * Виджетам меняется поле visible, поэтому пересоздавать интерфейс при смене вкладки не нужно.
 */
public class JjkScreen extends Screen {
    private static final String[] TAB_NAMES = {"VISUALS", "ACCESSORIES", "KILL EFFECT"};
    private static final int CONTENT_WIDTH = 320;
    private static final int CONTENT_X_OFFSET = 90;
    private static final int ROW_STEP = 26;

    private final ModConfig config;
    private final List<ClickableWidget> tabButtons = new ArrayList<>();
    private final List<List<ClickableWidget>> tabWidgets = new ArrayList<>();
    private int tab = 0;

    public JjkScreen(ModConfig config) {
        super(Text.literal("JJK // MENU"));
        this.config = config;
    }

    @Override
    protected void init() {
        tabButtons.clear();
        tabWidgets.clear();
        for (int i = 0; i < 3; i++) {
            tabWidgets.add(new ArrayList<>());
        }

        int buttonWidth = 150;
        int totalWidth = buttonWidth * 3 + 20;
        int x0 = (this.width - totalWidth) / 2;
        for (int i = 0; i < 3; i++) {
            final int index = i;
            ButtonWidget button = ButtonWidget.builder(Text.empty(), b -> {
                this.tab = index;
                applyTab();
            }).dimensions(x0 + i * (buttonWidth + 10), 40, buttonWidth, 20).build();
            tabButtons.add(button);
            addDrawableChild(button);
        }

        buildVisualsTab();
        buildAccessoriesTab();
        buildKillTab();
        applyTab();
    }

    private int contentX() {
        return this.width / 2 - CONTENT_WIDTH / 2;
    }

    private void addRow(List<ClickableWidget> list, ClickableWidget widget) {
        list.add(widget);
        addDrawableChild(widget);
    }

    private ButtonWidget toggleRow(List<ClickableWidget> list, int y, String label,
                                   Supplier<Boolean> getter, Consumer<Boolean> setter) {
        ButtonWidget button = ButtonWidget.builder(Text.empty(), b -> {
            setter.accept(!getter.get());
            b.setMessage(toggleText(label, getter.get()));
            JjkClient.saveConfig();
            PackInstaller.apply(config);
        }).dimensions(contentX(), y, CONTENT_WIDTH, 20).build();
        button.setMessage(toggleText(label, getter.get()));
        addRow(list, button);
        return button;
    }

    private static Text toggleText(String label, boolean value) {
        return Text.literal(label + ": " + (value ? "ВКЛ" : "ВЫКЛ"));
    }

    private void sliderRow(List<ClickableWidget> list, int y, String label, float value01,
                           Function<Float, String> formatter, Consumer<Float> onChange) {
        addRow(list, new ConfigSlider(contentX(), y, CONTENT_WIDTH, label, value01, formatter, onChange));
    }

    /**
     * Слайдер конфига. updateMessage вызывается и из супер-конструктора,
     * поэтому поля проверяются на null до их инициализации.
     */
    private class ConfigSlider extends SliderWidget {
        private final String label;
        private final Function<Float, String> formatter;
        private final Consumer<Float> onChange;

        ConfigSlider(int x, int y, int width, String label, float value01,
                     Function<Float, String> formatter, Consumer<Float> onChange) {
            super(x, y, width, 20, Text.empty(), value01);
            this.label = label;
            this.formatter = formatter;
            this.onChange = onChange;
            this.updateMessage();
        }

        @Override
        protected void updateMessage() {
            if (label == null || formatter == null) return;
            setMessage(Text.literal(label + ": " + formatter.apply((float) this.value)));
        }

        @Override
        protected void applyValue() {
            if (onChange == null) return;
            onChange.accept((float) this.value);
            JjkClient.saveConfig();
        }
    }

    private void buildVisualsTab() {
        List<ClickableWidget> rows = tabWidgets.get(0);
        int y = 80;
        toggleRow(rows, y, "HUD эвентов (HolyWorld / FunTime)", () -> config.visuals.eventHud,
                v -> config.visuals.eventHud = v);
        y += ROW_STEP;
        toggleRow(rows, y, "Панель координат", () -> config.visuals.coords, v -> config.visuals.coords = v);
        y += ROW_STEP;
        String[] boostNames = {"ВЫКЛ", "ЛЁГКИЙ", "СРЕДНИЙ", "МАКС"};
        sliderRow(rows, y, "Буст FPS", config.visuals.fpsBoost / 3.0f,
                v -> boostNames[Math.round(v * 3)],
                v -> config.visuals.fpsBoost = Math.round(v * 3));
        y += ROW_STEP;
        toggleRow(rows, y, "Стретч-режим 4:3", () -> config.visuals.stretch, v -> config.visuals.stretch = v);
        y += ROW_STEP;
        toggleRow(rows, y, "Следы снега", () -> config.visuals.snowTrails, v -> config.visuals.snowTrails = v);
        y += ROW_STEP;
        toggleRow(rows, y, "Кастомные текстуры (ресурспак)", () -> config.visuals.customTextures,
                v -> config.visuals.customTextures = v);
        y += ROW_STEP;
        toggleRow(rows, y, "Кастомный прицел", () -> config.visuals.customCrosshair,
                v -> config.visuals.customCrosshair = v);
        y += ROW_STEP;
        ButtonWidget demo = ButtonWidget.builder(Text.literal("Показать HUD эвента (демо)"), b -> HudRenderer.showDemo())
                .dimensions(contentX(), y, CONTENT_WIDTH, 20).build();
        addRow(rows, demo);
    }

    private void buildAccessoriesTab() {
        List<ClickableWidget> rows = tabWidgets.get(1);
        int y = 80;
        toggleRow(rows, y, "Голова Годжо Сатору", () -> config.accessories.gojoHead,
                v -> config.accessories.gojoHead = v);
        y += ROW_STEP;
        toggleRow(rows, y, "Часы Rolex", () -> config.accessories.rolex, v -> config.accessories.rolex = v);
        y += ROW_STEP * 2;
        // Свободные слоты для будущих аксессуаров
        for (int i = 1; i <= 3; i++) {
            final int slot = i;
            ButtonWidget slotButton = ButtonWidget.builder(Text.literal("Слот аксессуара #" + slot + ": ПУСТО"), b -> {
                // Заглушка слота: обработчик будет добавлен вместе с новым аксессуаром
            }).dimensions(contentX(), y, CONTENT_WIDTH, 20).build();
            slotButton.active = false;
            addRow(rows, slotButton);
            y += ROW_STEP;
        }
    }

    private void buildKillTab() {
        List<ClickableWidget> rows = tabWidgets.get(2);
        int y = 80;
        toggleRow(rows, y, "Эффект при убийстве", () -> config.kill.enabled, v -> config.kill.enabled = v);
        y += ROW_STEP;
        ButtonWidget variant = ButtonWidget.builder(Text.empty(), b -> {
            String[] variants = ModConfig.Kill.VARIANTS;
            int index = List.of(variants).indexOf(config.kill.variant);
            config.kill.variant = variants[(index + 1) % variants.length];
            b.setMessage(variantText());
            JjkClient.saveConfig();
        }).dimensions(contentX(), y, CONTENT_WIDTH, 20).build();
        variant.setMessage(variantText());
        addRow(rows, variant);
        y += ROW_STEP;
        sliderRow(rows, y, "Интенсивность", (config.kill.intensity - 0.2f) / 1.8f,
                v -> String.format("×%.1f", 0.2f + v * 1.8f),
                v -> config.kill.intensity = 0.2f + v * 1.8f);
        y += ROW_STEP;
        toggleRow(rows, y, "Звук", () -> config.kill.sound, v -> config.kill.sound = v);
        y += ROW_STEP;
        sliderRow(rows, y, "Громкость", config.kill.soundVolume,
                v -> String.format("%.0f%%", v * 100),
                v -> config.kill.soundVolume = v);
    }

    private Text variantText() {
        String names = "HOLLOW_PURPLE".equals(config.kill.variant) ? "HOLLOW PURPLE (сфера Годжо)"
                : "VOID_ERASE".equals(config.kill.variant) ? "VOID ERASE (стирание пустотой)"
                : "CURSE_RING (кольцо проклятия)";
        return Text.literal("Вариант эффекта: " + names);
    }

    private void applyTab() {
        for (int i = 0; i < tabButtons.size(); i++) {
            final int index = i;
            tabButtons.get(i).setMessage(Text.literal((index == tab ? "▶ " : "") + TAB_NAMES[index]));
            for (ClickableWidget widget : tabWidgets.get(i)) {
                widget.visible = index == tab;
            }
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context);
        context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("呪術廻戦 // JJK MENU"),
                this.width / 2, 12, 0xC77DFF);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
