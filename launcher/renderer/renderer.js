/* Фон «бесконечной пустоты»: фиолетовые волны и частицы проклятой энергии */
const canvas = document.getElementById('void-bg');
const ctx = canvas.getContext('2d');
let particles = [];
let glitchTimer = 0;

function resize() {
  canvas.width = window.innerWidth;
  canvas.height = window.innerHeight;
  particles = [];
  const count = Math.floor((canvas.width * canvas.height) / 16000);
  for (let i = 0; i < count; i++) {
    particles.push({
      x: Math.random() * canvas.width,
      y: Math.random() * canvas.height,
      r: 1 + Math.random() * 2.5,
      speed: 0.2 + Math.random() * 0.8,
      phase: Math.random() * Math.PI * 2,
      alpha: 0.15 + Math.random() * 0.5
    });
  }
}
window.addEventListener('resize', resize);
resize();

function drawVoid(time) {
  ctx.fillStyle = 'rgba(11, 6, 20, 0.35)';
  ctx.fillRect(0, 0, canvas.width, canvas.height);

  // Волны пустоты
  for (let w = 0; w < 3; w++) {
    ctx.beginPath();
    const baseY = canvas.height * (0.3 + w * 0.22);
    for (let x = 0; x <= canvas.width; x += 12) {
      const y = baseY + Math.sin(x * 0.004 + time * 0.0004 + w * 2) * 40
        + Math.sin(x * 0.001 + time * 0.0002) * 60;
      if (x === 0) ctx.moveTo(x, y);
      else ctx.lineTo(x, y);
    }
    ctx.strokeStyle = 'rgba(157, 78, 221, ' + (0.05 + w * 0.02) + ')';
    ctx.lineWidth = 2;
    ctx.stroke();
  }

  // Частицы проклятой энергии
  for (const p of particles) {
    p.y -= p.speed;
    p.phase += 0.01;
    p.x += Math.sin(p.phase) * 0.3;
    if (p.y < -10) {
      p.y = canvas.height + 10;
      p.x = Math.random() * canvas.width;
    }
    const glow = ctx.createRadialGradient(p.x, p.y, 0, p.x, p.y, p.r * 6);
    glow.addColorStop(0, 'rgba(199, 125, 255, ' + p.alpha + ')');
    glow.addColorStop(1, 'rgba(157, 78, 221, 0)');
    ctx.fillStyle = glow;
    ctx.beginPath();
    ctx.arc(p.x, p.y, p.r * 6, 0, Math.PI * 2);
    ctx.fill();
  }

  // Редкие глитч-полосы
  glitchTimer--;
  if (glitchTimer <= 0) {
    glitchTimer = 120 + Math.random() * 240;
    const gy = Math.random() * canvas.height;
    ctx.fillStyle = 'rgba(199, 125, 255, 0.08)';
    ctx.fillRect(0, gy, canvas.width, 2 + Math.random() * 6);
  }

  requestAnimationFrame(drawVoid);
}
requestAnimationFrame(drawVoid);

/* Логика лаунчера */
const api = window.jjk;
const els = {
  dir: document.getElementById('mc-dir'),
  browse: document.getElementById('browse'),
  dirStatus: document.getElementById('dir-status'),
  versions: document.getElementById('versions'),
  launch: document.getElementById('launch'),
  launchStatus: document.getElementById('launch-status'),
  log: document.getElementById('log'),
  externalRow: document.getElementById('external-row'),
  externalCommand: document.getElementById('external-command'),
  javaPath: document.getElementById('java-path'),
  playerName: document.getElementById('player-name'),
  accessToken: document.getElementById('access-token')
};

let currentConfig = null;
let saveTimer = null;
let pendingPatch = {};

function saveConfig(patch) {
  // Накопляем правки, чтобы быстрая смена нескольких полей не теряла обновления
  pendingPatch = { ...pendingPatch, ...patch };
  clearTimeout(saveTimer);
  saveTimer = setTimeout(() => {
    const patchToSave = pendingPatch;
    pendingPatch = {};
    api.saveConfig(patchToSave).then((config) => { currentConfig = config; });
  }, 300);
}

function setStatus(el, text, kind) {
  el.textContent = text;
  el.className = 'status' + (kind ? ' ' + kind : '');
}

function appendLog(text) {
  els.log.textContent += text;
  els.log.scrollTop = els.log.scrollHeight;
}

async function refreshVersions() {
  const dir = els.dir.value.trim();
  if (!dir) {
    els.versions.innerHTML = '<div class="empty">Укажите путь к .minecraft</div>';
    return;
  }
  const versions = await api.listVersions(dir);
  if (versions.length === 0) {
    els.versions.innerHTML = '<div class="empty">Версии не найдены (папки versions нет или пуста)</div>';
    setStatus(els.dirStatus, 'Версии не найдены', 'error');
    return;
  }
  els.versions.innerHTML = '';
  for (const v of versions) {
    const card = document.createElement('button');
    card.className = 'version-card' + (currentConfig && currentConfig.version === v.id ? ' selected' : '');
    card.textContent = v.name + '  [' + v.id + ']';
    card.addEventListener('click', () => {
      document.querySelectorAll('.version-card').forEach((c) => c.classList.remove('selected'));
      card.classList.add('selected');
      saveConfig({ version: v.id });
    });
    els.versions.appendChild(card);
  }
  setStatus(els.dirStatus, 'Найдено версий: ' + versions.length, 'ok');
}

els.browse.addEventListener('click', async () => {
  const result = await api.selectMinecraftDir();
  if (!result) return;
  els.dir.value = result.dir;
  saveConfig({ minecraftDir: result.dir });
  if (result.valid) {
    setStatus(els.dirStatus, 'Путь валиден', 'ok');
  } else {
    setStatus(els.dirStatus, result.errors.join('; '), 'error');
  }
  await refreshVersions();
});

els.dir.addEventListener('change', async () => {
  saveConfig({ minecraftDir: els.dir.value.trim() });
  await refreshVersions();
});

els.javaPath.addEventListener('change', () => saveConfig({ javaPath: els.javaPath.value.trim() }));
els.playerName.addEventListener('change', () => saveConfig({ playerName: els.playerName.value.trim() }));
els.accessToken.addEventListener('change', () => saveConfig({ accessToken: els.accessToken.value.trim() }));
els.externalCommand.addEventListener('change', () => saveConfig({ externalCommand: els.externalCommand.value.trim() }));

document.querySelectorAll('input[name="mode"]').forEach((radio) => {
  radio.addEventListener('change', () => {
    els.externalRow.classList.toggle('hidden', radio.value !== 'external' || !radio.checked);
    saveConfig({ launchMode: document.querySelector('input[name="mode"]:checked').value });
  });
});

els.launch.addEventListener('click', async () => {
  const payload = { minecraftDir: els.dir.value.trim(), version: currentConfig ? currentConfig.version : '' };
  if (!payload.minecraftDir) {
    setStatus(els.launchStatus, 'Сначала укажите путь к .minecraft', 'error');
    return;
  }
  if (!payload.version) {
    setStatus(els.launchStatus, 'Сначала выберите версию', 'error');
    return;
  }
  els.launch.disabled = true;
  setStatus(els.launchStatus, 'Подготовка к запуску…');
  const mode = document.querySelector('input[name="mode"]:checked').value;
  const result = mode === 'external'
    ? await api.launchExternal(payload)
    : await api.launch(payload);
  els.launch.disabled = false;
  if (result.ok) {
    const warnings = result.warnings && result.warnings.length ? ' Предупреждения: ' + result.warnings.join(' ') : '';
    setStatus(els.launchStatus, mode === 'external'
      ? 'Внешний лаунчер запущен: ' + result.command
      : 'Minecraft запущен (PID ' + result.pid + ').' + warnings, warnings ? 'error' : 'ok');
  } else {
    setStatus(els.launchStatus, result.errors.join(' '), 'error');
  }
});

api.onLog((text) => appendLog(text));

async function init() {
  currentConfig = await api.getConfig();
  els.dir.value = currentConfig.minecraftDir || '';
  els.javaPath.value = currentConfig.javaPath || 'java';
  els.playerName.value = currentConfig.playerName || 'JJK_Player';
  els.accessToken.value = currentConfig.accessToken || '';
  els.externalCommand.value = currentConfig.externalCommand || '';
  const modeRadio = document.querySelector('input[name="mode"][value="' + currentConfig.launchMode + '"]');
  if (modeRadio) modeRadio.checked = true;
  els.externalRow.classList.toggle('hidden', currentConfig.launchMode !== 'external');
  await refreshVersions();
}

init();
