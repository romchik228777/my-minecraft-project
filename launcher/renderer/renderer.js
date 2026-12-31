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

/* Автономный лаунчер: выбор папки и версии, скачивание и запуск */
const api = window.jjk;
const els = {
  dir: document.getElementById('mc-dir'),
  browse: document.getElementById('browse'),
  dirStatus: document.getElementById('dir-status'),
  versions: document.getElementById('versions'),
  autoLaunch: document.getElementById('auto-launch'),
  launchStatus: document.getElementById('launch-status'),
  log: document.getElementById('log'),
  progress: document.getElementById('progress'),
  progressBar: document.getElementById('progress-bar')
};

let currentConfig = null;
let selectedVersion = null;

function setStatus(el, text, kind) {
  el.textContent = text;
  el.className = 'status' + (kind ? ' ' + kind : '');
}

function appendLog(text) {
  els.log.textContent += text;
  els.log.scrollTop = els.log.scrollHeight;
}

function saveConfig(patch) {
  api.saveConfig(patch).then((config) => { currentConfig = config; });
}

function renderVersions(versions) {
  els.versions.innerHTML = '';
  if (!versions.length) {
    els.versions.innerHTML = '<div class="empty">Версии не найдены</div>';
    return;
  }
  const ids = versions.map((version) => version.id);
  if (!selectedVersion || !ids.includes(selectedVersion)) {
    const preferred = versions.find((version) => version.id === '1.20.1');
    selectedVersion = preferred ? preferred.id : versions[0].id;
  }
  for (const version of versions) {
    const card = document.createElement('button');
    card.className = 'version-card' + (selectedVersion === version.id ? ' selected' : '');
    card.textContent = version.name + '  [' + version.id + ']';
    card.addEventListener('click', () => {
      selectedVersion = version.id;
      document.querySelectorAll('.version-card').forEach((cardElement) => cardElement.classList.remove('selected'));
      card.classList.add('selected');
      saveConfig({ version: version.id });
    });
    els.versions.appendChild(card);
  }
}

async function refreshVersions() {
  els.versions.innerHTML = '<div class="empty">Загрузка списка версий…</div>';
  try {
    const versions = await api.remoteVersions();
    renderVersions(versions);
  } catch (error) {
    const dir = els.dir.value.trim();
    const local = dir ? await api.listVersions(dir) : [];
    els.versions.innerHTML = '<div class="empty">Онлайн-список недоступен. Показаны локальные версии.</div>';
    renderVersions(local);
  }
}

els.browse.addEventListener('click', async () => {
  const result = await api.selectMinecraftDir();
  if (!result) return;
  els.dir.value = result.dir;
  saveConfig({ minecraftDir: result.dir });
  setStatus(els.dirStatus, result.valid ? 'Путь валиден' : result.errors.join('; '), result.valid ? 'ok' : 'error');
});

els.dir.addEventListener('change', () => {
  saveConfig({ minecraftDir: els.dir.value.trim() });
});

els.autoLaunch.addEventListener('click', async () => {
  const payload = {
    minecraftDir: els.dir.value.trim(),
    version: selectedVersion,
    playerName: 'JJK_Player',
    accessToken: ''
  };
  if (!payload.minecraftDir) {
    setStatus(els.launchStatus, 'Сначала укажите путь к .minecraft', 'error');
    return;
  }
  if (!payload.version) {
    setStatus(els.launchStatus, 'Сначала выберите версию', 'error');
    return;
  }
  els.autoLaunch.disabled = true;
  els.progress.classList.remove('hidden');
  els.progressBar.style.width = '0%';
  setStatus(els.launchStatus, 'Подготовка автономной загрузки…');
  const result = await api.autoLaunch(payload);
  els.autoLaunch.disabled = false;
  if (result.ok) {
    els.progressBar.style.width = '100%';
    setStatus(els.launchStatus, 'Minecraft запущен (PID ' + result.pid + ').', 'ok');
  } else {
    setStatus(els.launchStatus, (result.errors || ['Неизвестная ошибка']).join(' '), 'error');
  }
});

api.onProgress((progress) => {
  if (progress.total) {
    els.progressBar.style.width = Math.min(100, Math.round((progress.current / progress.total) * 100)) + '%';
  }
  const counter = progress.total ? ` (${progress.current}/${progress.total})` : '';
  setStatus(els.launchStatus, (progress.message || progress.phase || 'Загрузка…') + counter);
});

api.onLog((text) => appendLog(text));

async function init() {
  currentConfig = await api.getConfig();
  els.dir.value = currentConfig.minecraftDir || '';
  selectedVersion = currentConfig.version || null;
  await refreshVersions();
}

init();
