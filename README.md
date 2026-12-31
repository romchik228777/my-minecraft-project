# JJK Launcher + JJK Client

Кастомный лаунчер Minecraft и клиентский мод в эстетике Jujutsu Kaisen.

## Структура

```
jjk-launcher/
├── launcher/    # Desktop-лаунчер (Electron + HTML/CSS/JS)
└── mod/         # Клиентский мод (Fabric, Minecraft 1.20.1, Java 17)
```

## Лаунчер

```bash
cd launcher
npm install
npm start
```

Возможности:
- анимированный фон «бесконечной пустоты» (canvas-частицы, волны, глитч-логотип);
- выбор папки `.minecraft` с валидацией и сохранением пути в конфиг;
- автоматический список версий из `versions/`;
- два режима запуска:
  - **Прямой запуск jar** — сборка classpath/natives/аргументов из Mojang JSON версии.
    Работает в офлайн-режиме (локальные миры, серверы с `online-mode=off`).
    Для серверов с `online-mode=on` нужен токен сессии (поле в UI) либо режим ниже;
  - **Через внешний лаунчер** — шаблон команды, например `prismlauncher {dir} {version}`
    (Podzol Launcher, Prism Launcher, HMCL и т.п.). `{dir}` и `{version}` подставляются автоматически.
- конфиг: `%APPDATA%/jjk-launcher/config.json` (Linux: `~/.config/jjk-launcher/config.json`).

## Мод (Fabric, MC 1.20.1)

Требуется JDK 17+ и доступ в интернет для загрузки зависимостей Fabric/Mojang.

```bash
cd mod
gradle build          # или импорт в IDE с поддержкой Gradle
# Готовый jar: build/libs/jjk-client-1.0.0.jar
```

Положите jar в `.minecraft/mods` вместе с Fabric API для 1.20.1.
Управление: **Right Shift** — меню (VISUALS / ACCESSORIES / KILL EFFECT).
Конфиг мода: `.minecraft/config/jjk-client.json`.

### Вкладки

- **VISUALS**: HUD эвентов (авто-показ при подключении к HolyWorld/FunTime + демо-кнопка),
  панель координат с биомом/измерением, буст FPS с 3 уровнями агрессивности (с откатом исходных
  опций), стретч 4:3, следы снега, ресурспак с кастомными текстурами, кастомный прицел.
- **ACCESSORIES**: голова Годжо (белые волосы + повязка с глазом) и золото Rolex на руке.
  Текстуры генерируются процедурно (`ProceduralTextures`), геометрия — `BoxRenderer`.
- **KILL EFFECT**: три варианта (HOLLOW_PURPLE, VOID_ERASE, CURSE_RING), интенсивность, звук.

## Ассеты и следующая итерация

Сейчас графика процедурная (работает «из коробки»). Для авторской графики:

1. **Ресурспак**: положите свои PNG 16x16 вместо генераторов `PackArt`
   (пути внутри пака: `assets/minecraft/textures/item/golden_apple.png`,
   `iron_sword.png`, `totem_of_undying.png`) либо соберите свой zip с `pack.mcmeta`
   (`pack_format: 15`) и кладите в `resourcepacks/`.
2. **Аксессуары**: для точной посадки по позам (руки/голова с анимациями) нужны настоящие
   модели — формат Bedrock/Java entity model или своя модельная система на `ModelPart`.
   Текущая реализация рисует кубы по yaw и высоте игрока.
3. **HUD эвентов**: авто-определение реального начала эвента требует декодирования пакетов
   конкретного сервера; сейчас баннер показывается при подключении и по кнопке в меню.

## Замечания

- Все эффекты чисто клиентские (частицы, HUD, косметика) и не меняют серверное состояние.
  На PvP-серверах используйте мод только если это разрешено правилами сервера.
- Мод не содержит миксинов: HUD — `HudRenderCallback`, мир — `WorldRenderEvents`,
  эффекты смерти — сканирование игроков по тикам.
