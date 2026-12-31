const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('jjk', {
  getConfig: () => ipcRenderer.invoke('config:get'),
  saveConfig: (patch) => ipcRenderer.invoke('config:save', patch),
  selectMinecraftDir: () => ipcRenderer.invoke('dialog:select-dir'),
  listVersions: (dir) => ipcRenderer.invoke('minecraft:versions', dir),
  remoteVersions: () => ipcRenderer.invoke('minecraft:remote-versions'),
  autoLaunch: (payload) => ipcRenderer.invoke('minecraft:auto-launch', payload),
  launch: (payload) => ipcRenderer.invoke('minecraft:launch', payload),
  launchExternal: (payload) => ipcRenderer.invoke('minecraft:launch-external', payload),
  onLog: (callback) => ipcRenderer.on('minecraft:log', (_event, text) => callback(text)),
  onProgress: (callback) => ipcRenderer.on('minecraft:progress', (_event, progress) => callback(progress))
});
