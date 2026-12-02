const state = {
  folders: [],
  items: [],
  habits: [],
  settings: {},
  activeView: 'home',
  selectedFolder: 'work_study',
  searchQuery: '',
  parsedDrafts: [],
  activeAlertItem: null,
  dismissedAlertIds: new Set(),
  recognition: null,
  isListening: false
};

async function api(url, options = {}) {
  const res = await fetch(url, {
    headers: { 'Content-Type': 'application/json' },
    ...options
  });
  if (!res.ok) throw new Error(`API error: ${res.status}`);
  if (res.status === 204) return null;
  return res.json();
}

async function init() {
  const [folders, items, habits, settings, modelInfo] = await Promise.all([
    api('/api/folders'),
    api('/api/items'),
    api('/api/habits'),
    api('/api/settings'),
    api('/api/model/info')
  ]);
  state.folders = folders;
  state.items = items;
  state.habits = habits;
  state.settings = settings;

  applyTheme();
  populateFolderSelect();
  renderMlStatus(modelInfo);
  render();
  startReminderLoop();
}

function applyTheme() {
  document.body.classList.toggle('chalkboard', state.settings.theme === 'chalkboard');
}

function renderMlStatus(info) {
  const el = document.getElementById('mlStatusText');
  const acc = info.metrics?.accuracy ? `${(info.metrics.accuracy * 100).toFixed(1)}% acc` : 'Loaded';
  el.innerHTML = `Vocab: <strong>${info.vocab_size}</strong> n-grams<br/>Classes: <strong>${info.classesCount}</strong> (${acc})`;
}

function populateFolderSelect() {
  const sel = document.getElementById('editFolder');
  sel.innerHTML = state.folders.map(f => `<option value="${f.key}">${f.name}</option>`).join('');
}

function getFolder(key) {
  return state.folders.find(f => f.key === key) || {
    key, name: key, color: '#e5e7eb', tabColor: '#d1d5db', pillLabel: key
  };
}

function navigate(view, folderKey = null) {
  state.activeView = view;
  if (folderKey) state.selectedFolder = folderKey;
  document.querySelectorAll('.nav-item').forEach(btn => {
    btn.classList.toggle('active', btn.dataset.view === view);
  });
  render();
}

function filteredItems() {
  const q = state.searchQuery.trim().toLowerCase();
  if (!q) return state.items;
  return state.items.filter(it =>
    it.title.toLowerCase().includes(q) ||
    (it.notes || '').toLowerCase().includes(q) ||
    getFolder(it.folder).name.toLowerCase().includes(q)
  );
}

function formatDue(iso) {
  if (!iso) return 'All day / Unscheduled';
  const d = new Date(iso);
  return d.toLocaleString([], { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' });
}

function render() {
  const ws = document.getElementById('workspace');
  if (state.searchQuery.trim()) {
    renderSearchResults(ws);
    return;
  }
  switch (state.activeView) {
    case 'home': renderHome(ws); break;
    case 'folder_detail': renderFolderDetail(ws); break;
    case 'daily': renderDaily(ws); break;
    case 'weekly': renderWeekly(ws); break;
    case 'calendar': renderCalendar(ws); break;
    case 'reminders': renderReminders(ws); break;
    case 'habits': renderHabits(ws); break;
    case 'archival': renderArchival(ws); break;
    default: renderHome(ws);
  }
}

function renderHome(ws) {
  const cards = state.folders.map(f => {
    const folderItems = state.items.filter(i => i.folder === f.key);
    const openCount = folderItems.filter(i => i.status === 'open').length;
    const doneCount = folderItems.filter(i => i.status === 'done').length;
    const total = folderItems.length;
    const pct = total > 0 ? Math.round((doneCount / total) * 100) : 0;

    return `
      <div class="folder-card" style="background:${f.color}" onclick="navigate('folder_detail', '${f.key}')">
        <div class="folder-tab" style="background:${f.tabColor}">${f.pillLabel}</div>
        <h3>${f.name}</h3>
        <p class="folder-desc">${f.description}</p>
        <div class="folder-stats">
          <span>${openCount} open · ${doneCount} done</span>
          <span>${pct}%</span>
        </div>
        <div class="progress-bar">
          <div class="progress-fill" style="width:${pct}%; background:${f.accentColor}"></div>
        </div>
        <div class="subfolders-row">
          ${f.subfolders.slice(0, 4).map(s => `<span class="chip">${s}</span>`).join('')}
        </div>
      </div>
    `;
  }).join('');

  ws.innerHTML = `
    <div class="section-header">
      <h2>📁 Your Mindflow Folders</h2>
      <button class="btn btn-secondary" onclick="openNewItemModal()">+ New Item</button>
    </div>
    <div class="folder-grid">${cards}</div>
  `;
}

function renderFolderDetail(ws) {
  const f = getFolder(state.selectedFolder);
  const items = state.items.filter(i => i.folder === f.key && i.status !== 'dismissed');
  ws.innerHTML = `
    <div class="section-header">
      <div>
        <button class="btn btn-ghost" onclick="navigate('home')">← Back to Folders</button>
        <h2 style="margin-top:6px">${f.name}</h2>
      </div>
      <button class="btn btn-primary" onclick="openNewItemModal('${f.key}')">+ Add to ${f.shortName}</button>
    </div>
    ${renderItemList(items)}
  `;
}

function renderDaily(ws) {
  const todayStr = new Date().toISOString().split('T')[0];
  const openItems = state.items.filter(i => i.status === 'open').sort((a, b) => {
    const ta = a.dueAt ? new Date(a.dueAt).getTime() : Infinity;
    const tb = b.dueAt ? new Date(b.dueAt).getTime() : Infinity;
    return ta - tb;
  });
  ws.innerHTML = `
    <div class="section-header">
      <h2>☀️ Daily Planner — ${todayStr}</h2>
    </div>
    ${renderItemList(openItems)}
  `;
}

function renderWeekly(ws) {
  const days = [];
  const start = new Date();
  for (let i = 0; i < 7; i++) {
    const d = new Date(start);
    d.setDate(start.getDate() + i);
    days.push(d);
  }
  const cols = days.map(d => {
    const dStr = d.toISOString().split('T')[0];
    const dayItems = state.items.filter(it => it.status === 'open' && it.dueAt && it.dueAt.startsWith(dStr));
    return `
      <div class="day-col">
        <h4>${d.toLocaleDateString([], { weekday: 'short', month: 'short', day: 'numeric' })}</h4>
        ${dayItems.length === 0 ? '<p class="hint">No items</p>' : dayItems.map(it => {
          const f = getFolder(it.folder);
          return `<div class="mini-item" style="background:${f.color}" onclick="openEditModal('${it.id}')">
            <strong>${it.title}</strong><br/>
            <span>${new Date(it.dueAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}</span>
          </div>`;
        }).join('')}
      </div>
    `;
  }).join('');

  ws.innerHTML = `
    <div class="section-header"><h2>📅 7-Day Weekly Planner</h2></div>
    <div class="weekly-grid">${cols}</div>
  `;
}

function renderCalendar(ws) {
  const dated = state.items.filter(i => i.dueAt && i.status === 'open')
    .sort((a, b) => new Date(a.dueAt) - new Date(b.dueAt));
  ws.innerHTML = `
    <div class="section-header"><h2>🗓️ Calendar &amp; Upcoming Tray</h2></div>
    ${renderItemList(dated)}
  `;
}

function renderReminders(ws) {
  const allRems = [];
  state.items.filter(i => i.status === 'open').forEach(it => {
    (it.reminders || []).forEach(r => allRems.push({ ...r, itemTitle: it.title, folder: it.folder }));
  });
  allRems.sort((a, b) => new Date(a.fireAt) - new Date(b.fireAt));

  ws.innerHTML = `
    <div class="section-header"><h2>⏰ Escalating Reminders Ladder (${allRems.length})</h2></div>
    <div class="item-list">
      ${allRems.length === 0 ? '<div class="empty-state">No scheduled reminders.</div>' : allRems.map(r => {
        const f = getFolder(r.folder);
        return `
          <div class="item-card">
            <div class="item-left">
              <div>
                <div class="item-title">${r.itemTitle} — <span class="badge">${r.label || r.kind}</span></div>
                <div class="item-meta">
                  <span class="pill" style="background:${f.color}">${f.shortName}</span>
                  <span>Fires at: ${formatDue(r.fireAt)}</span>
                  ${r.sticky ? '<span class="badge">🔔 Sticky</span>' : ''}
                </div>
              </div>
            </div>
          </div>
        `;
      }).join('')}
    </div>
  `;
}

function renderHabits(ws) {
  const todayStr = new Date().toISOString().split('T')[0];
  const habitItems = state.items.filter(i => i.type === 'habit' && i.status === 'open');
  ws.innerHTML = `
    <div class="section-header"><h2>🔥 Habits Tracker (${todayStr})</h2></div>
    <div class="item-list">
      ${habitItems.length === 0 ? '<div class="empty-state">No active habits yet. Try brain-dumping "hydrate myself"!</div>' : habitItems.map(it => {
        const logged = state.habits.some(h => h.itemId === it.id && h.loggedAt === todayStr);
        return `
          <div class="item-card">
            <div class="item-left">
              <input type="checkbox" class="item-check" ${logged ? 'checked' : ''} onchange="toggleHabit('${it.id}')" />
              <div>
                <div class="item-title">${it.title}</div>
                <div class="item-meta"><span>${it.recurrence || 'daily'}</span> · <span>${logged ? 'Completed today ✅' : 'Pending today'}</span></div>
              </div>
            </div>
          </div>
        `;
      }).join('')}
    </div>
  `;
}

function renderArchival(ws) {
  const archived = state.items.filter(i => i.status === 'done' || i.status === 'dismissed');
  ws.innerHTML = `
    <div class="section-header"><h2>📦 Archival Desk (${archived.length})</h2></div>
    ${renderItemList(archived)}
  `;
}

function renderSearchResults(ws) {
  const matches = filteredItems();
  ws.innerHTML = `
    <div class="section-header"><h2>🔍 Search Results (${matches.length})</h2></div>
    ${renderItemList(matches)}
  `;
}

function renderItemList(items) {
  if (!items || items.length === 0) {
    return '<div class="empty-state">No items here yet. Use Brain-Dump (N) to add thoughts!</div>';
  }
  return `<div class="item-list">${items.map(it => {
    const f = getFolder(it.folder);
    const isDone = it.status === 'done';
    return `
      <div class="item-card">
        <div class="item-left">
          <input type="checkbox" class="item-check" ${isDone ? 'checked' : ''} onchange="toggleComplete('${it.id}', ${isDone})" />
          <div>
            <div class="item-title ${isDone ? 'done' : ''}">${it.title}</div>
            <div class="item-meta">
              <span class="pill" style="background:${f.color}">${f.shortName}</span>
              <span class="badge">${it.type}</span>
              <span class="badge">${it.priority}</span>
              <span>📅 ${formatDue(it.dueAt)}</span>
              ${it.sticky ? '<span class="badge">🔔 Sticky</span>' : ''}
              ${it.folderConfidence ? `<span class="badge">ML ${(it.folderConfidence * 100).toFixed(0)}%</span>` : ''}
            </div>
          </div>
        </div>
        <div>
          <button class="btn btn-ghost" onclick="openEditModal('${it.id}')">Edit</button>
        </div>
      </div>
    `;
  }).join('')}</div>`;
}

async function toggleComplete(id, currentlyDone) {
  const endpoint = currentlyDone ? `/api/items/${id}/reopen` : `/api/items/${id}/complete`;
  const updated = await api(endpoint, { method: 'POST' });
  state.items = state.items.map(it => it.id === id ? updated : it);
  render();
}

async function toggleHabit(itemId) {
  const todayStr = new Date().toISOString().split('T')[0];
  state.habits = await api('/api/habits/toggle', {
    method: 'POST',
    body: JSON.stringify({ itemId, date: todayStr })
  });
  render();
}

// Capture Modal
function openCaptureModal() {
  document.getElementById('captureModal').classList.remove('hidden');
  document.getElementById('captureTextarea').focus();
}
function closeCaptureModal() {
  document.getElementById('captureModal').classList.add('hidden');
  document.getElementById('parsePreviewContainer').classList.add('hidden');
  state.parsedDrafts = [];
  document.getElementById('saveBatchBtn').disabled = true;
}

async function runParsePreview() {
  const text = document.getElementById('captureTextarea').value.trim();
  if (!text) return;
  const drafts = await api('/api/parse', {
    method: 'POST',
    body: JSON.stringify({ text, now: new Date().toISOString() })
  });
  state.parsedDrafts = drafts;
  document.getElementById('parseCount').textContent = drafts.length;
  document.getElementById('parsePreviewContainer').classList.remove('hidden');
  document.getElementById('saveBatchBtn').disabled = drafts.length === 0;

  document.getElementById('parsePreviewList').innerHTML = drafts.map(d => {
    const f = getFolder(d.folder);
    return `
      <div class="parse-item">
        <div><strong>${d.title}</strong></div>
        <div class="item-meta">
          <span class="pill" style="background:${f.color}">${f.name}</span>
          <span class="badge">${d.type}</span>
          <span>Confidence: ${(d.folderConfidence * 100).toFixed(0)}%</span>
          <span>Due: ${formatDue(d.dueAt)}</span>
          <span>Reminders: ${(d.reminders || []).length}</span>
        </div>
      </div>
    `;
  }).join('');
}

async function saveParsedBatch() {
  if (state.parsedDrafts.length === 0) return;
  const created = await api('/api/items/batch', {
    method: 'POST',
    body: JSON.stringify(state.parsedDrafts)
  });
  state.items = [...created, ...state.items];
  document.getElementById('captureTextarea').value = '';
  closeCaptureModal();
  render();
}

function toggleVoiceCapture() {
  const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
  if (!SpeechRecognition) {
    alert('Web Speech API is not supported in this browser.');
    return;
  }
  const btn = document.getElementById('voiceBtn');
  if (state.isListening && state.recognition) {
    state.recognition.stop();
    state.isListening = false;
    btn.textContent = '🎤 Voice Input';
    return;
  }
  const rec = new SpeechRecognition();
  rec.continuous = true;
  rec.interimResults = true;
  rec.lang = 'en-US';
  rec.onresult = (e) => {
    let transcript = '';
    for (let i = 0; i < e.results.length; i++) {
      transcript += e.results[i][0].transcript + ' ';
    }
    document.getElementById('captureTextarea').value = transcript.trim();
  };
  rec.onend = () => {
    state.isListening = false;
    btn.textContent = '🎤 Voice Input';
  };
  rec.start();
  state.recognition = rec;
  state.isListening = true;
  btn.textContent = '⏹ Stop Listening';
}

// Edit / New Item Modal
function openNewItemModal(folderKey = 'work_study') {
  document.getElementById('editModalTitle').textContent = 'New Thought / Task';
  document.getElementById('editItemId').value = '';
  document.getElementById('editTitle').value = '';
  document.getElementById('editFolder').value = folderKey;
  document.getElementById('editType').value = 'deadline';
  document.getElementById('editPriority').value = 'medium';
  document.getElementById('editDueAt').value = '';
  document.getElementById('editNotes').value = '';
  document.getElementById('editSticky').checked = false;
  document.getElementById('editWakeMe').checked = false;
  document.getElementById('deleteItemBtn').classList.add('hidden');
  document.getElementById('editModal').classList.remove('hidden');
}

function openEditModal(id) {
  const it = state.items.find(i => i.id === id);
  if (!it) return;
  document.getElementById('editModalTitle').textContent = 'Edit Item';
  document.getElementById('editItemId').value = it.id;
  document.getElementById('editTitle').value = it.title;
  document.getElementById('editFolder').value = it.folder;
  document.getElementById('editType').value = it.type;
  document.getElementById('editPriority').value = it.priority || 'medium';
  document.getElementById('editDueAt').value = it.dueAt ? it.dueAt.slice(0, 16) : '';
  document.getElementById('editNotes').value = it.notes || '';
  document.getElementById('editSticky').checked = !!it.sticky;
  document.getElementById('editWakeMe').checked = !!it.wakeMe;
  document.getElementById('deleteItemBtn').classList.remove('hidden');
  document.getElementById('editModal').classList.remove('hidden');
}

function closeEditModal() {
  document.getElementById('editModal').classList.add('hidden');
}

async function saveEditItem(e) {
  e.preventDefault();
  const id = document.getElementById('editItemId').value;
  const dueVal = document.getElementById('editDueAt').value;
  const existing = id ? state.items.find(i => i.id === id) : {};

  const payload = {
    ...existing,
    title: document.getElementById('editTitle').value.trim(),
    folder: document.getElementById('editFolder').value,
    type: document.getElementById('editType').value,
    priority: document.getElementById('editPriority').value,
    dueAt: dueVal ? new Date(dueVal).toISOString() : null,
    allDay: !dueVal,
    notes: document.getElementById('editNotes').value,
    sticky: document.getElementById('editSticky').checked,
    wakeMe: document.getElementById('editWakeMe').checked,
    status: existing.status || 'open'
  };

  if (id) {
    const updated = await api(`/api/items/${id}`, { method: 'PUT', body: JSON.stringify(payload) });
    state.items = state.items.map(i => i.id === id ? updated : i);
  } else {
    const created = await api('/api/items', { method: 'POST', body: JSON.stringify(payload) });
    state.items = [created, ...state.items];
  }
  closeEditModal();
  render();
}

async function deleteCurrentItem() {
  const id = document.getElementById('editItemId').value;
  if (!id) return;
  await api(`/api/items/${id}`, { method: 'DELETE' });
  state.items = state.items.filter(i => i.id !== id);
  closeEditModal();
  render();
}

// Settings Modal
function openSettingsModal() {
  const s = state.settings;
  document.getElementById('setQuietStart').value = s.quietHoursStart || '23:00';
  document.getElementById('setQuietEnd').value = s.quietHoursEnd || '07:00';
  document.getElementById('setWakeTime').value = s.wakeTime || '08:00';
  document.getElementById('setSleepTime').value = s.sleepTime || '22:00';
  document.getElementById('setSlotFamily').value = s.slotFamily || '19:00';
  document.getElementById('setSlotWork').value = s.slotWork || '11:00';
  document.getElementById('setSnoozeMin').value = s.defaultSnoozeMin || 10;
  document.getElementById('setTheme').value = s.theme || 'light';
  document.getElementById('settingsModal').classList.remove('hidden');
}

function closeSettingsModal() {
  document.getElementById('settingsModal').classList.add('hidden');
}

async function saveSettingsForm(e) {
  e.preventDefault();
  const updated = {
    ...state.settings,
    quietHoursStart: document.getElementById('setQuietStart').value,
    quietHoursEnd: document.getElementById('setQuietEnd').value,
    wakeTime: document.getElementById('setWakeTime').value,
    sleepTime: document.getElementById('setSleepTime').value,
    slotFamily: document.getElementById('setSlotFamily').value,
    slotWork: document.getElementById('setSlotWork').value,
    defaultSnoozeMin: parseInt(document.getElementById('setSnoozeMin').value, 10) || 10,
    theme: document.getElementById('setTheme').value
  };
  state.settings = await api('/api/settings', { method: 'PUT', body: JSON.stringify(updated) });
  applyTheme();
  closeSettingsModal();
}

async function resetSeedData() {
  await api('/api/reset', { method: 'POST' });
  await init();
  closeSettingsModal();
}

// Sticky Alert Engine (5-second loop)
function startReminderLoop() {
  setInterval(() => {
    const nowMs = Date.now();
    for (const item of state.items) {
      if (item.status !== 'open' || !item.sticky || !item.dueAt) continue;
      if (state.dismissedAlertIds.has(item.id)) continue;
      const dueMs = new Date(item.dueAt).getTime();
      if (nowMs >= dueMs - 60000 && (!state.activeAlertItem || state.activeAlertItem.id !== item.id)) {
        showStickyAlert(item);
        break;
      }
    }
  }, 5000);
}

function playAlertChime() {
  try {
    const ctx = new (window.AudioContext || window.webkitAudioContext)();
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = 'sine';
    osc.frequency.setValueAtTime(660, ctx.currentTime);
    gain.gain.setValueAtTime(0.15, ctx.currentTime);
    gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.5);
    osc.connect(gain);
    gain.connect(ctx.destination);
    osc.start();
    osc.stop(ctx.currentTime + 0.5);
  } catch (_) {}
}

function showStickyAlert(item) {
  state.activeAlertItem = item;
  document.getElementById('stickyTitle').textContent = item.title;
  document.getElementById('stickyMeta').textContent = `${getFolder(item.folder).name} · Due ${formatDue(item.dueAt)}`;
  document.getElementById('stickyOverlay').classList.remove('hidden');
  playAlertChime();
}

async function completeStickyAlert() {
  if (!state.activeAlertItem) return;
  await toggleComplete(state.activeAlertItem.id, false);
  state.activeAlertItem = null;
  document.getElementById('stickyOverlay').classList.add('hidden');
}

async function snoozeStickyAlert() {
  if (!state.activeAlertItem) return;
  const updated = await api(`/api/items/${state.activeAlertItem.id}/snooze`, {
    method: 'POST',
    body: JSON.stringify({ minutes: state.settings.defaultSnoozeMin || 10 })
  });
  state.items = state.items.map(i => i.id === updated.id ? updated : i);
  state.activeAlertItem = null;
  document.getElementById('stickyOverlay').classList.add('hidden');
  render();
}

function dismissStickyAlert() {
  if (state.activeAlertItem) {
    state.dismissedAlertIds.add(state.activeAlertItem.id);
  }
  state.activeAlertItem = null;
  document.getElementById('stickyOverlay').classList.add('hidden');
}

// Search & Keyboard Shortcuts
document.getElementById('searchInput').addEventListener('input', (e) => {
  state.searchQuery = e.target.value;
  render();
});

document.addEventListener('keydown', (e) => {
  if (e.target.tagName === 'INPUT' || e.target.tagName === 'TEXTAREA') return;
  if (e.key.toLowerCase() === 'n') {
    e.preventDefault();
    openCaptureModal();
  }
  if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
    e.preventDefault();
    document.getElementById('searchInput').focus();
  }
});

init();
