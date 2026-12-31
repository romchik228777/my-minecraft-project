const fs = require('fs');
const path = require('path');
const https = require('https');
const { spawn } = require('child_process');
const minecraft = require('./minecraft');

const MANIFEST_URL = 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json';
const LIBRARIES_BASE = 'https://libraries.minecraft.net/';
const RESOURCES_BASE = 'https://resources.download.minecraft.net/';

async function fetchJson(url) {
  const response = await fetch(url, { headers: { 'User-Agent': 'jjk-launcher/1.0' } });
  if (!response.ok) throw new Error(`HTTP ${response.status} при загрузке ${url}`);
  return response.json();
}

function formatMB(bytes) {
  return (bytes / 1024 / 1024).toFixed(1) + ' MB';
}

function downloadFile(url, dest, onBytes, redirects = 0) {
  return new Promise((resolve, reject) => {
    if (redirects > 5) {
      reject(new Error('Слишком много перенаправлений: ' + url));
      return;
    }
    fs.mkdirSync(path.dirname(dest), { recursive: true });
    const tmp = dest + '.part';
    const transport = url.startsWith('https:') ? https : require('http');
    const request = transport.get(url, { headers: { 'User-Agent': 'jjk-launcher/1.0' } }, (response) => {
      const status = response.statusCode || 0;
      if (status >= 300 && status < 400 && response.headers.location) {
        response.resume();
        const next = new URL(response.headers.location, url).toString();
        resolve(downloadFile(next, dest, onBytes, redirects + 1));
        return;
      }
      if (status !== 200) {
        response.resume();
        reject(new Error(`HTTP ${status} при скачивании ${url}`));
        return;
      }
      const total = Number(response.headers['content-length']) || 0;
      let downloaded = 0;
      const file = fs.createWriteStream(tmp);
      response.on('data', (chunk) => {
        downloaded += chunk.length;
        if (onBytes) onBytes(downloaded, total);
      });
      response.on('error', (error) => {
        file.destroy();
        fs.unlink(tmp, () => {});
        reject(error);
      });
      file.on('error', (error) => {
        response.destroy();
        fs.unlink(tmp, () => {});
        reject(error);
      });
      file.on('finish', () => {
        file.close(() => {
          fs.rename(tmp, dest, (error) => (error ? reject(error) : resolve()));
        });
      });
      response.pipe(file);
    });
    request.on('error', reject);
    request.setTimeout(60000, () => request.destroy(new Error('Таймаут скачивания: ' + url)));
  });
}

async function downloadMany(items, concurrency, onProgress) {
  let cursor = 0;
  let completed = 0;
  const total = items.length;
  if (total === 0) return;
  async function worker() {
    while (cursor < items.length) {
      const item = items[cursor++];
      if (!fs.existsSync(item.dest) || fs.statSync(item.dest).size === 0) {
        await downloadFile(item.url, item.dest);
      }
      completed++;
      onProgress(completed, total, item);
    }
  }
  const workers = Array.from({ length: Math.min(concurrency, total) }, () => worker());
  await Promise.all(workers);
}

async function getRemoteVersions() {
  const manifest = await fetchJson(MANIFEST_URL);
  return manifest.versions
    .filter((version) => version.type === 'release')
    .slice(0, 40)
    .map((version) => ({ id: version.id, name: version.id }));
}

async function getVersionJson(versionId) {
  const manifest = await fetchJson(MANIFEST_URL);
  const entry = manifest.versions.find((version) => version.id === versionId);
  if (!entry) throw new Error('Версия не найдена в манифесте Mojang: ' + versionId);
  return fetchJson(entry.url);
}

function collectLibraryDownloads(json) {
  const os = minecraft.currentOs();
  const result = [];
  for (const lib of json.libraries || []) {
    if (!minecraft.rulesAllow(lib.rules)) continue;
    const artifact = lib.downloads && lib.downloads.artifact;
    const artifactPath = artifact && artifact.path ? artifact.path : minecraft.mavenPath(lib.name || '');
    if (lib.natives) {
      const nativeKey = lib.natives[os];
      const classifier = nativeKey && lib.downloads && lib.downloads.classifiers
        ? lib.downloads.classifiers[nativeKey]
        : null;
      if (classifier && classifier.path) {
        result.push({
          url: classifier.url || LIBRARIES_BASE + classifier.path,
          relativePath: classifier.path
        });
        continue;
      }
    }
    if (!artifactPath) continue;
    result.push({
      url: artifact && artifact.url ? artifact.url : LIBRARIES_BASE + artifactPath,
      relativePath: artifactPath
    });
  }
  return result;
}

async function downloadClient(minecraftDir, versionId, json, onProgress) {
  const client = json.downloads && json.downloads.client;
  if (!client || !client.url) throw new Error('Для версии ' + versionId + ' не найден client jar');
  const dest = path.join(minecraftDir, 'versions', versionId, versionId + '.jar');
  if (fs.existsSync(dest) && fs.statSync(dest).size > 0) {
    onProgress({ phase: 'client', message: 'Клиент Minecraft уже скачан' });
    return;
  }
  await downloadFile(client.url, dest, (downloaded, total) => {
    onProgress({
      phase: 'client',
      message: 'Клиент Minecraft: ' + formatMB(downloaded) + (total ? ' / ' + formatMB(total) : '')
    });
  });
}

async function downloadLibraries(json, minecraftDir, onProgress) {
  const items = collectLibraryDownloads(json).map((lib) => ({
    url: lib.url,
    dest: path.join(minecraftDir, 'libraries', lib.relativePath)
  }));
  const missing = items.filter((item) => !fs.existsSync(item.dest) || fs.statSync(item.dest).size === 0);
  onProgress({ phase: 'libraries', current: 0, total: missing.length, message: 'Библиотеки: 0/' + missing.length });
  await downloadMany(missing, 6, (completed, total) => {
    onProgress({ phase: 'libraries', current: completed, total, message: 'Библиотеки: ' + completed + '/' + total });
  });
}

async function downloadAssets(json, minecraftDir, onProgress) {
  if (!json.assetIndex || !json.assetIndex.url) {
    onProgress({ phase: 'assets', message: 'Ресурсы для этой версии не требуются' });
    return;
  }
  const indexPath = path.join(minecraftDir, 'assets', 'indexes', json.assetIndex.id + '.json');
  if (!fs.existsSync(indexPath)) await downloadFile(json.assetIndex.url, indexPath);
  const index = JSON.parse(fs.readFileSync(indexPath, 'utf8'));
  const objects = Object.values(index.objects || {});
  const items = objects.map((object) => ({
    url: RESOURCES_BASE + object.hash.slice(0, 2) + '/' + object.hash,
    dest: path.join(minecraftDir, 'assets', 'objects', object.hash.slice(0, 2), object.hash)
  }));
  const missing = items.filter((item) => !fs.existsSync(item.dest) || fs.statSync(item.dest).size === 0);
  onProgress({ phase: 'assets', current: 0, total: missing.length, message: 'Ресурсы: 0/' + missing.length });
  await downloadMany(missing, 8, (completed, total) => {
    onProgress({ phase: 'assets', current: completed, total, message: 'Ресурсы: ' + completed + '/' + total });
  });
}

function getJavaMajor(javaPath) {
  return new Promise((resolve) => {
    const child = spawn(javaPath, ['-version']);
    let output = '';
    child.stdout.on('data', (data) => { output += data; });
    child.stderr.on('data', (data) => { output += data; });
    child.on('error', () => resolve(null));
    child.on('close', () => {
      const match = output.match(/version "([^"]+)"/);
      if (!match) {
        resolve(null);
        return;
      }
      const parts = match[1].split(/[.+-]/);
      let major = parseInt(parts[0], 10);
      if (major === 1 && parts.length > 1) major = parseInt(parts[1], 10);
      resolve(major || null);
    });
  });
}

function findJavaExe(root, depth = 0) {
  if (depth > 4 || !fs.existsSync(root)) return null;
  const candidates = [path.join(root, 'bin', 'java.exe'), path.join(root, 'bin', 'java')];
  for (const candidate of candidates) {
    if (fs.existsSync(candidate)) return candidate;
  }
  for (const entry of fs.readdirSync(root, { withFileTypes: true })) {
    if (!entry.isDirectory()) continue;
    const found = findJavaExe(path.join(root, entry.name), depth + 1);
    if (found) return found;
  }
  return null;
}

async function ensureJava(minecraftDir, requiredMajor, onProgress) {
  const systemMajor = await getJavaMajor('java');
  if (systemMajor === requiredMajor) return 'java';
  if (process.platform !== 'win32' || process.arch !== 'x64') {
    throw new Error(`Нужна Java ${requiredMajor}. Автоматическая загрузка Java поддерживается только для Windows x64.`);
  }
  const runtimeDir = path.join(minecraftDir, 'jjk-runtime', 'java-' + requiredMajor);
  const existing = findJavaExe(runtimeDir);
  if (existing) return existing;
  onProgress({ phase: 'java', message: `Скачивание Java ${requiredMajor}…` });
  const zipUrl = `https://api.adoptium.net/v3/binary/latest/${requiredMajor}/ga/windows/x64/jdk/hotspot/normal/eclipse`;
  const zipPath = path.join(minecraftDir, 'jjk-runtime', 'java-' + requiredMajor + '.zip');
  fs.mkdirSync(path.dirname(zipPath), { recursive: true });
  await downloadFile(zipUrl, zipPath, (downloaded, total) => {
    onProgress({
      phase: 'java',
      message: `Java ${requiredMajor}: ${formatMB(downloaded)}` + (total ? ' / ' + formatMB(total) : '')
    });
  });
  const AdmZip = require('adm-zip');
  const zip = new AdmZip(zipPath);
  zip.extractAllTo(runtimeDir, true);
  fs.unlinkSync(zipPath);
  const javaExe = findJavaExe(runtimeDir);
  if (!javaExe) throw new Error('Java скачана, но java.exe не найден в папке runtime');
  return javaExe;
}

async function autoLaunch({ minecraftDir, versionId, playerName, accessToken, onProgress = () => {}, onLog = () => {} }) {
  if (!minecraftDir) throw new Error('Укажите папку .minecraft');
  if (!versionId) throw new Error('Выберите версию Minecraft');
  fs.mkdirSync(path.join(minecraftDir, 'versions'), { recursive: true });
  fs.mkdirSync(path.join(minecraftDir, 'libraries'), { recursive: true });
  fs.mkdirSync(path.join(minecraftDir, 'assets'), { recursive: true });

  onProgress({ phase: 'version', message: 'Загрузка информации о версии…' });
  const json = await getVersionJson(versionId);
  const requiredMajor = (json.javaVersion && json.javaVersion.majorVersion) || 17;
  const versionDir = path.join(minecraftDir, 'versions', versionId);
  fs.mkdirSync(versionDir, { recursive: true });
  fs.writeFileSync(path.join(versionDir, versionId + '.json'), JSON.stringify(json, null, 2));

  onProgress({ phase: 'java', message: `Проверка Java ${requiredMajor}…` });
  const javaPath = await ensureJava(minecraftDir, requiredMajor, onProgress);

  await downloadClient(minecraftDir, versionId, json, onProgress);
  await downloadLibraries(json, minecraftDir, onProgress);
  await downloadAssets(json, minecraftDir, onProgress);

  onProgress({ phase: 'launch', message: 'Запуск Minecraft…' });
  const config = { javaPath, playerName: playerName || 'JJK_Player', accessToken: accessToken || '' };
  const result = await minecraft.launch({ minecraftDir, version: versionId }, config, onLog);
  if (!result.ok) throw new Error((result.errors || ['Не удалось запустить Minecraft']).join(' '));
  return { ok: true, pid: result.pid, warnings: result.warnings || [] };
}

module.exports = {
  getRemoteVersions,
  getVersionJson,
  downloadFile,
  autoLaunch
};
