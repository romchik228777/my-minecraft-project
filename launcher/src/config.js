const fs = require('fs');
const path = require('path');

const DEFAULTS = {
  minecraftDir: '',
  version: '',
  javaPath: 'java',
  playerName: 'JJK_Player',
  // Токен сессии для прямого запуска. Пусто = офлайн-режим.
  // Для серверов с online-mode=on используйте режим «Через внешний лаунчер».
  accessToken: '',
  launchMode: 'direct', // direct | external
  // Шаблон команды внешнего лаунчера: {dir} и {version} подставятся автоматически.
  // Пример: prismlauncher {dir} {version}
  externalCommand: '',
  window: { width: 1280, height: 800 }
};

class ConfigStore {
  constructor(file) {
    this.file = file;
    this.data = { ...DEFAULTS };
    this.load();
  }

  load() {
    try {
      if (fs.existsSync(this.file)) {
        const parsed = JSON.parse(fs.readFileSync(this.file, 'utf8'));
        this.data = { ...DEFAULTS, ...parsed };
      }
    } catch (error) {
      console.error('Не удалось прочитать конфиг, используются значения по умолчанию:', error.message);
    }
  }

  get() {
    return JSON.parse(JSON.stringify(this.data));
  }

  save(patch) {
    this.data = { ...this.data, ...patch };
    fs.mkdirSync(path.dirname(this.file), { recursive: true });
    fs.writeFileSync(this.file, JSON.stringify(this.data, null, 2), 'utf8');
    return this.get();
  }
}

module.exports = ConfigStore;
