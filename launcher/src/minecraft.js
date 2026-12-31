const fs = require('fs');
const path = require('path');
const { spawn } = require('child_process');

function currentOs() {
  if (process.platform === 'win32') return 'windows';
  if (process.platform === 'darwin') return 'osx';
  return 'linux';
}

function validateMinecraftDir(dir) {
  const errors = [];
  if (!dir) {
    errors.push('Путь не задан');
  } else if (!fs.existsSync(dir)) {
    errors.push('Папка не существует: ' + dir);
  } else {
    if (!fs.existsSync(path.join(dir, 'versions'))) {
      errors.push('Не найдена папка versions — укажите именно папку .minecraft');
    }
    if (!fs.existsSync(path.join(dir, 'libraries'))) {
      errors.push('Не найдена папка libraries: версия, вероятно, никогда не запускалась');
    }
  }
  return { valid: errors.length === 0, errors };
}

function listVersions(dir) {
  const versionsDir = path.join(dir, 'versions');
  if (!fs.existsSync(versionsDir)) return [];
  const result = [];
  for (const entry of fs.readdirSync(versionsDir, { withFileTypes: true })) {
    if (!entry.isDirectory()) continue;
    const jsonPath = path.join(versionsDir, entry.name, entry.name + '.json');
    if (!fs.existsSync(jsonPath)) continue;
    try {
      const json = JSON.parse(fs.readFileSync(jsonPath, 'utf8'));
      result.push({ id: entry.name, name: json.name || entry.name });
    } catch (error) {
      // Битый JSON версии пропускаем, остальные показываем
    }
  }
  return result.sort((a, b) => b.id.localeCompare(a.id, undefined, { numeric: true }));
}

function osMatches(osRule) {
  if (!osRule || !osRule.name) return true;
  // Проверки версий ОС в rules не разбираем — для типичных версий достаточно name
  return osRule.name === currentOs();
}

function rulesAllow(rules) {
  if (!rules || rules.length === 0) return true;
  let allowed = false;
  for (const rule of rules) {
    if (!osMatches(rule.os)) continue;
    if (rule.action === 'allow') allowed = true;
    if (rule.action === 'disallowed' || rule.action === 'disallow') allowed = false;
  }
  return allowed;
}

function mavenPath(name) {
  const parts = name.split(':');
  if (parts.length < 3) return null;
  const [group, artifact, version] = parts;
  return group.replace(/\./g, '/') + '/' + artifact + '/' + version + '/' + artifact + '-' + version + '.jar';
}

function loadVersionJson(minecraftDir, versionId, seen = new Set()) {
  if (seen.has(versionId)) throw new Error('Цикличное наследование версий: ' + versionId);
  seen.add(versionId);
  const jsonPath = path.join(minecraftDir, 'versions', versionId, versionId + '.json');
  const json = JSON.parse(fs.readFileSync(jsonPath, 'utf8'));
  if (json.inheritsFrom) {
    const parent = loadVersionJson(minecraftDir, json.inheritsFrom, seen);
    json.libraries = [...(parent.libraries || []), ...(json.libraries || [])];
    if (parent.arguments && json.arguments) {
      json.arguments = {
        game: [...(parent.arguments.game || []), ...(json.arguments.game || [])],
        jvm: [...(parent.arguments.jvm || []), ...(json.arguments.jvm || [])]
      };
    } else {
      json.arguments = json.arguments || parent.arguments;
    }
    json.minecraftArguments = json.minecraftArguments || parent.minecraftArguments;
    json.mainClass = json.mainClass || parent.mainClass;
    json.assets = json.assets || parent.assets;
    json.assetIndex = json.assetIndex || parent.assetIndex;
  }
  return json;
}

function resolveLibraries(json, minecraftDir) {
  const librariesDir = path.join(minecraftDir, 'libraries');
  const os = currentOs();
  const classpath = [];
  const natives = [];
  const missing = [];
  for (const lib of json.libraries || []) {
    if (!rulesAllow(lib.rules)) continue;
    const artifact = lib.downloads && lib.downloads.artifact;
    const artifactPath = artifact && artifact.path ? artifact.path : mavenPath(lib.name || '');
    if (!artifactPath) continue;
    const fullPath = path.join(librariesDir, artifactPath);
    if (lib.natives) {
      const nativeKey = lib.natives[os];
      const classifier = nativeKey && lib.downloads && lib.downloads.classifiers
        ? lib.downloads.classifiers[nativeKey]
        : null;
      if (classifier && classifier.path) {
        const nativePath = path.join(librariesDir, classifier.path);
        if (!fs.existsSync(nativePath)) {
          missing.push(classifier.path);
          continue;
        }
        natives.push({ path: nativePath, exclude: (lib.extract && lib.extract.exclude) || [] });
        continue;
      }
    }
    if (!fs.existsSync(fullPath)) {
      missing.push(artifactPath);
      continue;
    }
    classpath.push(fullPath);
  }
  return { classpath, natives, missing };
}

function extractNatives(natives, nativesDir) {
  if (natives.length === 0) return;
  // Подключаем медленно, чтобы сканирование версий работало без установленных зависимостей
  const AdmZip = require('adm-zip');
  fs.mkdirSync(nativesDir, { recursive: true });
  for (const native of natives) {
    const zip = new AdmZip(native.path);
    for (const entry of zip.getEntries()) {
      if (entry.isDirectory) continue;
      if (native.exclude.some((ex) => entry.entryName.startsWith(ex))) continue;
      zip.extractEntryTo(entry, nativesDir, false, true);
    }
  }
}

function expand(str, variables) {
  return str.replace(/\$\{([^}]+)\}/g, (match, key) => (key in variables ? variables[key] : match));
}

function expandArguments(argumentsList, variables) {
  const result = [];
  for (const arg of argumentsList || []) {
    if (typeof arg === 'string') {
      result.push(expand(arg, variables));
    } else if (arg && arg.rules && rulesAllow(arg.rules)) {
      const value = arg.value;
      if (Array.isArray(value)) {
        result.push(...value.map((v) => expand(v, variables)));
      } else if (typeof value === 'string') {
        result.push(expand(value, variables));
      }
    }
  }
  return result;
}

function buildVariables({ minecraftDir, versionId, json, nativesDir, classpath, config }) {
  const assetsRoot = path.join(minecraftDir, 'assets');
  const assetsIndex = (json.assetIndex && json.assetIndex.id) || json.assets || 'legacy';
  const playerName = (config && config.playerName) || 'JJK_Player';
  const token = (config && config.accessToken) || 'OFFLINE';
  const uuid = '00000000-0000-0000-0000-000000000000';
  return {
    auth_player_name: playerName,
    version_name: versionId,
    game_directory: minecraftDir,
    assets_root: assetsRoot,
    assets_index_name: assetsIndex,
    auth_access_token: token,
    auth_session: 'token:' + token + ':' + uuid,
    auth_uuid: uuid,
    user_type: 'msa',
    user_properties: '{}',
    version_type: json.type || 'release',
    natives_directory: nativesDir,
    launcher_name: 'jjk-launcher',
    launcher_version: '1.0.0',
    classpath: classpath.join(path.delimiter),
    resolution_width: '854',
    resolution_height: '480',
    clientid: 'jjk',
    auth_xuid: '0'
  };
}

// Собирает команду запуска без реального запуска процесса — удобно для тестов
function buildLaunchCommand(minecraftDir, versionId, config) {
  const validation = validateMinecraftDir(minecraftDir);
  if (!validation.valid) return { ok: false, errors: validation.errors };
  let json;
  try {
    json = loadVersionJson(minecraftDir, versionId);
  } catch (error) {
    return { ok: false, errors: ['Не удалось прочитать JSON версии: ' + error.message] };
  }
  const { classpath, natives, missing } = resolveLibraries(json, minecraftDir);
  const warnings = [];
  if (missing.length > 0) {
    if (classpath.length === 0) {
      return {
        ok: false,
        errors: [
          'Не найдены библиотеки для запуска (' + missing.length + '): ' + missing.slice(0, 5).join(', ') + (missing.length > 5 ? ' …' : ''),
          'Откройте эту версию один раз через установленный лаунчер, чтобы загрузить зависимости.'
        ]
      };
    }
    warnings.push('Не найдено файлов библиотек (' + missing.length + '): ' + missing.slice(0, 5).join(', ') + (missing.length > 5 ? ' …' : ''));
    warnings.push('Запускаем с теми файлами, которые уже есть в папке .minecraft.');
  }
  const clientJar = path.join(minecraftDir, 'versions', versionId, versionId + '.jar');
  if (fs.existsSync(clientJar)) {
    classpath.unshift(clientJar);
  } else {
    warnings.push('Client jar не найден: ' + clientJar);
  }
  const nativesDir = path.join(minecraftDir, 'libraries', 'jjk-natives', versionId);
  try {
    extractNatives(natives, nativesDir);
  } catch (error) {
    return { ok: false, errors: ['Не удалось распаковать natives: ' + error.message] };
  }
  const variables = buildVariables({ minecraftDir, versionId, json, nativesDir, classpath, config });
  let javaArgs;
  if (json.arguments && Array.isArray(json.arguments.jvm)) {
    javaArgs = expandArguments(json.arguments.jvm, variables);
  } else {
    // Legacy-формат (до 1.12): classpath и natives собираем вручную
    javaArgs = ['-Djava.library.path=' + nativesDir, '-cp', classpath.join(path.delimiter)];
  }
  const gameArgs = json.arguments && Array.isArray(json.arguments.game)
    ? expandArguments(json.arguments.game, variables)
    : (json.minecraftArguments || '').split(' ').filter(Boolean).map((a) => expand(a, variables));
  return {
    ok: true,
    warnings,
    command: {
      javaPath: (config && config.javaPath) || 'java',
      args: [...javaArgs, json.mainClass, ...gameArgs],
      cwd: minecraftDir
    }
  };
}

function launch(payload, config, onLog) {
  const built = buildLaunchCommand(payload.minecraftDir, payload.version, config);
  if (!built.ok) return Promise.resolve({ ok: false, errors: built.errors });
  const { javaPath, args, cwd } = built.command;
  return new Promise((resolve) => {
    let settled = false;
    const child = spawn(javaPath, args, { cwd, stdio: ['ignore', 'pipe', 'pipe'] });
    child.stdout.on('data', (d) => onLog && onLog(String(d)));
    child.stderr.on('data', (d) => onLog && onLog(String(d)));
    child.on('error', (error) => {
      if (settled) return;
      settled = true;
      resolve({ ok: false, errors: ['Не удалось запустить Java ("' + javaPath + '"): ' + error.message] });
    });
    child.on('spawn', () => {
      if (settled) return;
      settled = true;
      resolve({ ok: true, pid: child.pid, warnings: built.warnings || [] });
    });
  });
}

function launchExternal(payload, config) {
  const template = (config.externalCommand || '').trim();
  if (!template) {
    return { ok: false, errors: ['Не задана команда внешнего лаунчера. Пример: prismlauncher {dir} {version}'] };
  }
  const command = template
    .split('{dir}').join(payload.minecraftDir)
    .split('{version}').join(payload.version);
  try {
    const child = spawn(command, { shell: true, cwd: payload.minecraftDir, stdio: 'ignore', detached: true });
    child.unref();
    return { ok: true, command };
  } catch (error) {
    return { ok: false, errors: ['Не удалось запустить внешний лаунчер: ' + error.message] };
  }
}

module.exports = {
  validateMinecraftDir,
  listVersions,
  loadVersionJson,
  buildLaunchCommand,
  launch,
  launchExternal,
  rulesAllow,
  mavenPath,
  currentOs
};
