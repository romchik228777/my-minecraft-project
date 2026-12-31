const { app, BrowserWindow, ipcMain, dialog } = require('electron');
const path = require('path');
const ConfigStore = require('./src/config');
const minecraft = require('./src/minecraft');
const autonomous = require('./src/autonomous');

let configStore;

function createWindow() {
  const window = new BrowserWindow({
    width: 1280,
    height: 800,
    minWidth: 960,
    minHeight: 620,
    backgroundColor: '#0b0614',
    title: 'JJK LAUNCHER // 呪術廻戦',
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false
    }
  });
  window.setMenuBarVisibility(false);
  window.loadFile(path.join(__dirname, 'renderer', 'index.html'));
}

app.whenReady().then(() => {
  configStore = new ConfigStore(path.join(app.getPath('userData'), 'config.json'));
  registerIpc();
  createWindow();
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});

function sendLog(text) {
  const window = BrowserWindow.getFocusedWindow();
  if (window) window.webContents.send('minecraft:log', text);
}

function registerIpc() {
  ipcMain.handle('config:get', () => configStore.get());
  ipcMain.handle('config:save', (_event, patch) => configStore.save(patch));

  ipcMain.handle('dialog:select-dir', async () => {
    const window = BrowserWindow.getFocusedWindow();
    const result = await dialog.showOpenDialog(window, {
      title: 'Выберите папку .minecraft',
      properties: ['openDirectory']
    });
    if (result.canceled) return null;
    const dir = result.filePaths[0];
    const validation = minecraft.validateMinecraftDir(dir);
    return { dir, valid: validation.valid, errors: validation.errors };
  });

  ipcMain.handle('minecraft:versions', (_event, dir) => minecraft.listVersions(dir));

  ipcMain.handle('minecraft:remote-versions', async () => {
    try {
      return await autonomous.getRemoteVersions();
    } catch (error) {
      throw new Error('Не удалось загрузить список версий: ' + error.message);
    }
  });

  ipcMain.handle('minecraft:auto-launch', async (event, payload) => {
    try {
      return await autonomous.autoLaunch({
        minecraftDir: payload.minecraftDir,
        versionId: payload.version,
        playerName: payload.playerName,
        accessToken: payload.accessToken,
        onProgress: (progress) => event.sender.send('minecraft:progress', progress),
        onLog: (text) => event.sender.send('minecraft:log', text)
      });
    } catch (error) {
      return { ok: false, errors: [error.message || String(error)] };
    }
  });

  ipcMain.handle('minecraft:launch', (_event, payload) =>
    minecraft.launch(payload, configStore.get(), sendLog));

  ipcMain.handle('minecraft:launch-external', (_event, payload) =>
    minecraft.launchExternal(payload, configStore.get()));
}
