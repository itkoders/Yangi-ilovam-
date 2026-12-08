'use strict';

// Security rule: keep session token strictly in memory (never in localStorage/sessionStorage).
let authToken = null;
let currentRole = 'SUPER_ADMIN';
let superAdminConfigured = true;
let saCache = { stats: {}, centers: [], announcements: [] };
let centerCache = null;
let parentCache = null;
let activeRunnerTest = null;
let runnerTimerInterval = null;
let importedWebQuestions = [];

const $ = (id) => document.getElementById(id);

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined && text !== null) node.textContent = String(text);
  return node;
}

function clear(node) {
  while (node.firstChild) node.removeChild(node.firstChild);
}

function formatSoum(val) {
  const n = Math.round(Number(val || 0));
  return `${n.toLocaleString('uz-UZ')} so'm`;
}

function showToast(msg) {
  const t = $('toast');
  t.textContent = msg;
  t.classList.remove('hidden');
  setTimeout(() => t.classList.add('hidden'), 3200);
}

async function api(url, opts = {}) {
  const headers = { 'Content-Type': 'application/json', ...(opts.headers || {}) };
  if (authToken) headers.Authorization = `Bearer ${authToken}`;
  const res = await fetch(url, { ...opts, headers });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(data.error || `Server xatoligi (${res.status})`);
  return data;
}

async function refreshHealth() {
  const badge = $('healthBadge');
  try {
    const h = await api('/api/health');
    badge.textContent = h.neonConnected ? 'Neon: Onlayn' : 'Neon: Kutilmoqda';
    badge.className = h.neonConnected ? 'pill pill-success' : 'pill pill-danger';
  } catch {
    badge.textContent = 'Server uzildi';
    badge.className = 'pill pill-danger';
  }
}

async function updateAuthRoleUi() {
  const tabs = document.querySelectorAll('.role-tab');
  tabs.forEach((b) => b.classList.toggle('active', b.dataset.role === currentRole));

  const loginWrap = $('loginFieldWrap');
  const desc = $('authDescription');
  const codeLabel = $('codeFieldLabel');
  const submitBtn = $('authSubmitBtn');
  $('authError').classList.add('hidden');

  if (currentRole === 'SUPER_ADMIN') {
    loginWrap.classList.add('hidden');
    codeLabel.textContent = 'Super Admin maxfiy kaliti';
    try {
      const st = await api('/api/super-admin/status');
      superAdminConfigured = Boolean(st.configured);
    } catch {
      superAdminConfigured = true;
    }
    if (!superAdminConfigured) {
      desc.textContent = "Birinchi marta Super Admin master kalitini o'rnatish: kamida 6 ta belgidan iborat kalit kiriting — Neon bazasiga SHA-256 shaklida saqlanadi.";
      submitBtn.textContent = 'Master kalitni yaratish va kirish';
    } else {
      desc.textContent = "Asosiy Super Admin kabinetiga kirish: barcha markazlar, tariflar, bloklash va Render veb portal boshqaruvi.";
      submitBtn.textContent = 'Super Admin kabinetiga kirish';
    }
  } else if (currentRole === 'ADMIN') {
    loginWrap.classList.add('hidden');
    codeLabel.textContent = 'Markaz Admin kodi';
    desc.textContent = "O'quv markazingiz Admin kodi bilan kiring — kompyuterdan jurnal, testlar, to'lovlar va 2 betli A4 OMR blankani boshqaring.";
    submitBtn.textContent = 'Admin paneliga kirish';
  } else if (currentRole === 'TEACHER') {
    loginWrap.classList.remove('hidden');
    $('authLogin').placeholder = 'Masalan: ustoz.karim.482';
    codeLabel.textContent = "O'qituvchi kirish kodi";
    desc.textContent = "Admin bergan shaxsiy login va kirish kodi bilan guruhlaringiz va jurnalingizni oching.";
    submitBtn.textContent = "O'qituvchi kabinetiga kirish";
  } else {
    loginWrap.classList.remove('hidden');
    $('authLogin').placeholder = 'Masalan: azizbek.rahimov.482';
    codeLabel.textContent = 'Ota-ona / O\'quvchi kodi';
    desc.textContent = "Shaxsiy login va kirish kodi bilan natijalar, davomat, to'lovlar va onlayn testlarni oching.";
    submitBtn.textContent = 'Kabinetni ochish';
  }
}

function showWorkspace(viewId) {
  ['authView', 'superAdminView', 'centerView', 'parentView'].forEach((id) => {
    $(id).classList.toggle('hidden', id !== viewId);
  });
  $('signOutBtn').classList.toggle('hidden', viewId === 'authView');
}

function renderKpis(container, items) {
  clear(container);
  items.forEach(([label, value]) => {
    const box = el('div', 'kpi-box');
    box.appendChild(el('div', 'k-label', label));
    box.appendChild(el('div', 'k-val', value));
    container.appendChild(box);
  });
}

// --- SUPER ADMIN ---
async function loadSuperAdmin() {
  const data = await api('/api/super-admin/overview');
  saCache = data;
  const s = data.stats || {};
  renderKpis($('saKpiGrid'), [
    ['Markazlar', `${s.activeCenters || 0}/${s.totalCenters || 0} faol`],
    ["O'quvchilar", `${s.totalStudents || 0} nafar`],
    ["O'qituvchilar", `${s.totalTeachers || 0} nafar`],
    ['Test urinishlari', `${s.totalAttempts || 0} ta`],
    ['Umumiy tushum', formatSoum(s.totalRevenue || 0)]
  ]);
  renderSuperAdminCenters();
  const annWrap = $('saAnnouncementsList');
  clear(annWrap);
  (data.announcements || []).forEach((a) => {
    const card = el('div', 'item-card');
    card.appendChild(el('strong', '', `${a.title} (${a.target_plan || 'ALL'})`));
    card.appendChild(el('p', 'muted', a.message));
    annWrap.appendChild(card);
  });
}

function renderSuperAdminCenters() {
  const q = $('saSearchInput').value.trim().toLowerCase();
  const wrap = $('saCentersList');
  clear(wrap);
  const filtered = (saCache.centers || []).filter((c) => {
    const name = String(c.center.name || '').toLowerCase();
    const id = String(c.center.id || '').toLowerCase();
    const plan = String(c.center.plan || '').toLowerCase();
    return !q || name.includes(q) || id.includes(q) || plan.includes(q);
  });
  if (filtered.length === 0) {
    wrap.appendChild(el('p', 'muted', 'Markazlar topilmadi.'));
    return;
  }
  filtered.forEach((item) => {
    const c = item.center;
    const isActive = String(c.status || 'ACTIVE').toUpperCase() !== 'SUSPENDED';
    const card = el('div', 'item-card stack-xs');
    const top = el('div', 'row-between');
    const titleWrap = el('div');
    titleWrap.appendChild(el('strong', '', c.name));
    titleWrap.appendChild(el('div', 'muted', `ID: ${c.id} • Limit: ${item.studentCount}/${c.maxStudents}`));
    const badges = el('div', 'row-wrap');
    badges.appendChild(el('span', 'pill pill-info', c.plan || 'PRO'));
    badges.appendChild(el('span', isActive ? 'pill pill-success' : 'pill pill-danger', isActive ? 'Faol' : "To'xtatilgan"));
    top.appendChild(titleWrap);
    top.appendChild(badges);
    card.appendChild(top);

    card.appendChild(el('div', 'muted', `O'quvchilar: ${item.studentCount} • Ustozlar: ${item.teacherCount} • Guruhlar: ${item.groupCount} • Tushum: ${formatSoum(item.collectedRevenue)}`));
    if (c.renderPortalUrl) {
      card.appendChild(el('div', 'muted', `Portal: ${c.renderPortalUrl}`));
    }

    const actions = el('div', 'row-wrap');
    const toggleBtn = el('button', 'btn btn-outline btn-sm', isActive ? "To'xtatish" : 'Faollashtirish');
    toggleBtn.type = 'button';
    toggleBtn.onclick = async () => {
      try {
        await api(`/api/super-admin/centers/${encodeURIComponent(c.id)}`, {
          method: 'PATCH',
          body: JSON.stringify({
            status: isActive ? 'SUSPENDED' : 'ACTIVE',
            plan: c.plan,
            maxStudents: c.maxStudents,
            renderPortalUrl: c.renderPortalUrl,
            latestVersionCode: c.latestAppVersionCode,
            latestVersionName: c.latestAppVersionName,
            updateDownloadUrl: c.updateDownloadUrl,
            githubRepo: c.githubUpdateRepo
          })
        });
        showToast(`${c.name} holati yangilandi.`);
        await loadSuperAdmin();
      } catch (err) {
        showToast(err.message);
      }
    };

    const editBtn = el('button', 'btn btn-outline btn-sm', 'Tarif / URL');
    editBtn.type = 'button';
    editBtn.onclick = async () => {
      const nextPlan = prompt('Tarif (STARTER / PRO / ENTERPRISE):', c.plan || 'PRO');
      if (nextPlan === null) return;
      const nextQuota = prompt("Maksimal o'quvchilar soni:", String(c.maxStudents || 500));
      if (nextQuota === null) return;
      const nextUrl = prompt('Render Veb Portal URL (https://...):', c.renderPortalUrl || window.location.origin);
      if (nextUrl === null) return;
      try {
        await api(`/api/super-admin/centers/${encodeURIComponent(c.id)}`, {
          method: 'PATCH',
          body: JSON.stringify({
            status: c.status,
            plan: nextPlan,
            maxStudents: Number(nextQuota) || 500,
            renderPortalUrl: nextUrl,
            latestVersionCode: c.latestAppVersionCode,
            latestVersionName: c.latestAppVersionName,
            updateDownloadUrl: c.updateDownloadUrl,
            githubRepo: c.githubUpdateRepo
          })
        });
        showToast(`${c.name} sozlamalari saqlandi.`);
        await loadSuperAdmin();
      } catch (err) {
        showToast(err.message);
      }
    };

    const resetBtn = el('button', 'btn btn-outline btn-sm', 'Admin kodini tiklash');
    resetBtn.type = 'button';
    resetBtn.onclick = async () => {
      const nextCode = prompt(`${c.name} uchun yangi Admin kodi (kamida 4 ta belgi):`);
      if (!nextCode) return;
      try {
        await api(`/api/super-admin/centers/${encodeURIComponent(c.id)}/reset-key`, {
          method: 'POST',
          body: JSON.stringify({ newAdminCode: nextCode })
        });
        showToast('Yangi Admin kodi saqlandi.');
      } catch (err) {
        showToast(err.message);
      }
    };

    actions.appendChild(toggleBtn);
    actions.appendChild(editBtn);
    actions.appendChild(resetBtn);
    card.appendChild(actions);
    wrap.appendChild(card);
  });
}

// --- CENTER ADMIN / TEACHER ---
async function loadCenterDashboard() {
  const data = await api('/api/center/dashboard');
  centerCache = data;
  $('centerHeaderName').textContent = data.center.name;
  $('centerHeaderSub').textContent = `${data.role === 'ADMIN' ? 'Administrator kabineti' : "O'qituvchi kabineti"} • Tarif: ${data.center.plan}`;
  renderKpis($('centerKpiGrid'), [
    ["O'quvchilar", `${data.students.length} ta`],
    ['Guruhlar', `${data.groups.length} ta`],
    ['Testlar', `${data.tests.length} ta`],
    ['Urinishlar', `${data.attempts.length} ta`]
  ]);

  const gSelect = $('journalGroupFilter');
  const tGroupSelect = $('testGroupInput');
  clear(gSelect);
  clear(tGroupSelect);
  gSelect.appendChild(el('option', '', 'Barcha guruhlar')).value = '';
  tGroupSelect.appendChild(el('option', '', 'Barcha guruhlar')).value = '';
  data.groups.forEach((g) => {
    const o1 = el('option', '', `${g.name} (${g.subject})`);
    o1.value = g.id;
    gSelect.appendChild(o1);
    const o2 = el('option', '', `${g.name} (${g.subject})`);
    o2.value = g.id;
    tGroupSelect.appendChild(o2);
  });

  renderJournalTable();
  renderStudentsTable();
  renderTestsList();
  renderPaymentsTable();
  renderOmrPreview();
}

function renderJournalTable() {
  if (!centerCache) return;
  const groupId = $('journalGroupFilter').value;
  const tbody = $('journalTbody');
  clear(tbody);
  const todayStr = new Date().toISOString().slice(0, 10);
  const filtered = centerCache.students.filter((s) => !groupId || s.group_id === groupId);

  filtered.forEach((stu) => {
    const tr = el('tr');
    tr.appendChild(el('td', '', stu.full_name));
    tr.appendChild(el('td', '', stu.group_name || 'Guruhsiz'));

    const dateTd = el('td');
    const dateInput = el('input');
    dateInput.type = 'date';
    dateInput.value = todayStr;
    dateTd.appendChild(dateInput);
    tr.appendChild(dateTd);

    const statusTd = el('td');
    const statusSel = el('select');
    [['KELDI', 'Keldi (K)'], ['KELMADI', 'Kelmadi (Y)'], ['KECHIKDI', 'Kechikdi (Kch)'], ['SABABLI', 'Sababli (S)']].forEach(([val, lbl]) => {
      const opt = el('option', '', lbl);
      opt.value = val;
      statusSel.appendChild(opt);
    });
    statusTd.appendChild(statusSel);
    tr.appendChild(statusTd);

    const scoreTd = el('td');
    const scoreIn = el('input');
    scoreIn.type = 'number';
    scoreIn.min = '0';
    scoreIn.max = '100';
    scoreIn.placeholder = '0-100';
    scoreTd.appendChild(scoreIn);
    tr.appendChild(scoreTd);

    const btnTd = el('td');
    const saveBtn = el('button', 'btn btn-primary btn-sm', 'Saqlash');
    saveBtn.type = 'button';
    saveBtn.onclick = async () => {
      try {
        await api('/api/center/journal/save', {
          method: 'POST',
          body: JSON.stringify({
            studentId: stu.id,
            date: dateInput.value,
            status: statusSel.value,
            score: scoreIn.value === '' ? null : Number(scoreIn.value)
          })
        });
        showToast(`${stu.full_name} — jurnal saqlandi.`);
      } catch (err) {
        showToast(err.message);
      }
    };
    btnTd.appendChild(saveBtn);
    tr.appendChild(btnTd);
    tbody.appendChild(tr);
  });
}

function renderStudentsTable() {
  if (!centerCache) return;
  const tbody = $('studentsTbody');
  clear(tbody);
  const pSelect = $('paymentStudentSelect');
  clear(pSelect);
  centerCache.students.forEach((stu) => {
    const tr = el('tr');
    tr.appendChild(el('td', '', stu.full_name));
    tr.appendChild(el('td', '', stu.group_name || 'Guruhsiz'));
    tr.appendChild(el('td', '', stu.phone || '—'));
    tr.appendChild(el('td', '', formatSoum(stu.monthly_fee || 0)));
    tr.appendChild(el('td', '', `${stu.portal_login || '—'} / ${stu.portal_code || '—'}`));
    tbody.appendChild(tr);

    const opt = el('option', '', `${stu.full_name} (${stu.group_name || 'Guruhsiz'})`);
    opt.value = stu.id;
    pSelect.appendChild(opt);
  });
}

function formatTestScheduleUz(t) {
  const mode = String(t.availabilityMode || t.availability_mode || 'DOIMIY').toUpperCase();
  const dur = Number(t.durationMinutes || t.duration_minutes || 30);
  if (mode !== 'CHEGARALANGAN') return `Doimiy • ${dur} daq`;
  const wStart = Number(t.windowStartEpoch || t.window_start_epoch || 0);
  const wEnd = Number(t.windowEndEpoch || t.window_end_epoch || 0);
  if (!wEnd) return `Doimiy • ${dur} daq`;
  const fmtDate = (sec) => {
    const d = new Date(sec * 1000);
    const pad = (n) => String(n).padStart(2, '0');
    return `${pad(d.getDate())}.${pad(d.getMonth() + 1)} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
  };
  const nowSec = Math.floor(Date.now() / 1000);
  const status = wStart > 0 && nowSec < wStart ? 'Kutilmoqda' : nowSec >= wEnd ? 'Tugagan' : 'Hozir ochiq';
  return `Vaqtli (${fmtDate(wStart)} – ${fmtDate(wEnd)}) • ${dur} daq • ${status}`;
}

function getTestWindowStatus(t) {
  const mode = String(t.availabilityMode || t.availability_mode || 'DOIMIY').toUpperCase();
  const wStart = Number(t.windowStartEpoch || t.window_start_epoch || 0);
  const wEnd = Number(t.windowEndEpoch || t.window_end_epoch || 0);
  if (mode !== 'CHEGARALANGAN' || !wEnd) return 'OPEN';
  const nowSec = Math.floor(Date.now() / 1000);
  if (wStart > 0 && nowSec < wStart) return 'UPCOMING';
  if (nowSec >= wEnd) return 'EXPIRED';
  return 'OPEN';
}

function renderTestsList() {
  if (!centerCache) return;
  const wrap = $('centerTestsList');
  clear(wrap);
  centerCache.tests.forEach((t) => {
    const card = el('div', 'item-card row-between');
    const left = el('div');
    left.appendChild(el('strong', '', t.title));
    left.appendChild(el('div', 'muted', `${t.subject} • ${t.question_count} savol • ${formatTestScheduleUz(t)}`));
    card.appendChild(left);

    const btn = el('button', 'btn btn-outline btn-sm', 'Blankani yuklash');
    btn.type = 'button';
    btn.onclick = () => {
      const qs = Array.isArray(t.questions_json) ? t.questions_json : [];
      const closed = qs.filter((q) => (q.type || 'YOPIQ').toUpperCase() !== 'OCHIQ');
      const open = qs.filter((q) => (q.type || '').toUpperCase() === 'OCHIQ');
      $('blankTitle').value = t.title;
      $('blankClosedCount').value = String(Math.max(5, closed.length || t.question_count));
      $('blankOpenCount').value = String(open.length);
      renderOmrPreview();
    };
    card.appendChild(btn);
    wrap.appendChild(card);
  });
}

function renderPaymentsTable() {
  if (!centerCache) return;
  const tbody = $('paymentsTbody');
  clear(tbody);
  centerCache.payments.forEach((p) => {
    const tr = el('tr');
    tr.appendChild(el('td', '', p.student_name));
    tr.appendChild(el('td', '', p.month_key));
    tr.appendChild(el('td', '', formatSoum(p.paid_amount)));
    tr.appendChild(el('td', '', formatSoum(p.debt_amount)));
    tr.appendChild(el('td', '', p.payment_date));
    tbody.appendChild(tr);
  });
}

function renderOmrPreview() {
  const closedCount = Math.min(60, Math.max(5, Number($('blankClosedCount').value || 30)));
  const optionCount = Number($('blankOptionCount').value || 4) === 5 ? 5 : 4;
  const openCount = Math.min(15, Math.max(0, Number($('blankOpenCount').value || 0)));
  const title = $('blankTitle').value.trim() || 'OMR Javob Varaqasi';
  const letters = optionCount === 5 ? ['A', 'B', 'C', 'D', 'E'] : ['A', 'B', 'C', 'D'];

  const container = $('omrPrintableContainer');
  clear(container);

  // Page 1: Yopiq test bubbles ONLY
  const page1 = el('div', 'omr-page');
  const topCorners = el('div', 'omr-corners');
  topCorners.appendChild(el('div', 'omr-fiducial'));
  topCorners.appendChild(el('strong', '', `${title} — 1-Bet (Yopiq test)`));
  topCorners.appendChild(el('div', 'omr-fiducial'));
  page1.appendChild(topCorners);
  page1.appendChild(el('p', '', "O'quvchi F.I.O.: ____________________________________   Guruh: ____________   Sana: ____.____.202__"));

  const cols = el('div', 'omr-cols');
  const half = Math.ceil(closedCount / 2);
  [0, 1].forEach((colIdx) => {
    const col = el('div');
    const start = colIdx === 0 ? 1 : half + 1;
    const end = colIdx === 0 ? half : closedCount;
    for (let q = start; q <= end; q++) {
      const row = el('div', 'omr-row');
      row.appendChild(el('span', 'omr-qnum', `${q}.`));
      letters.forEach((lt) => row.appendChild(el('span', 'omr-bubble', lt)));
      col.appendChild(row);
    }
    cols.appendChild(col);
  });
  page1.appendChild(cols);

  const botCorners = el('div', 'omr-corners');
  botCorners.style.marginTop = '24px';
  botCorners.appendChild(el('div', 'omr-fiducial'));
  botCorners.appendChild(el('small', '', "TA'LIM NAZORATI OMR • 1-Bet"));
  botCorners.appendChild(el('div', 'omr-fiducial'));
  page1.appendChild(botCorners);
  container.appendChild(page1);

  // Page 2 (Orqa bet): Ochiq yozma savollar ONLY when openCount > 0
  if (openCount > 0) {
    const page2 = el('div', 'omr-page');
    page2.appendChild(el('h3', '', `${title} — 2-Bet (Orqa taraf: Ochiq yozma savollar)`));
    page2.appendChild(el('p', '', "Yechimlar va yakuniy javobni quyidagi kataklarga aniq yozing:"));
    for (let i = 1; i <= openCount; i++) {
      const qNum = closedCount + i;
      const item = el('div');
      item.style.marginTop = '10px';
      item.appendChild(el('strong', '', `${qNum}-savol (Ochiq):`));
      item.appendChild(el('div', 'omr-open-box'));
      page2.appendChild(item);
    }
    container.appendChild(page2);
  }
}

// --- PARENT PORTAL ---
function renderParentPortal() {
  if (!parentCache) return;
  const s = parentCache.snapshot || parentCache.student || {};
  $('parentStudentName').textContent = s.student_name || s.full_name || "O'quvchi kabineti";
  $('parentMeta').textContent = `${s.center_name || "O'quv markazi"} • Guruh: ${s.group_name || '—'}`;
  renderKpis($('parentKpiGrid'), [
    ['Umumiy reyting', `${Number(s.overall_rating_score || 0).toFixed(1)} ball`],
    ["Test o'rtachasi", `${Number(s.average_test_percent || 0).toFixed(1)}%`],
    ['Davomat', `${Number(s.attendance_percent || 0).toFixed(0)}%`],
    ['Joriy qarz', formatSoum(s.current_month_debt || 0)]
  ]);

  const rankBox = $('parentRanking');
  if (rankBox) {
    clear(rankBox);
    const size = Number(s.group_size || 0);
    const rank = Number(s.group_rank || 0);
    let top = [];
    try { top = JSON.parse(s.group_top_json || '[]'); } catch (e) { top = []; }
    if (size > 0 && rank > 0) {
      const head = el('div', 'row-between');
      head.appendChild(el('strong', '', "Guruh reytingi"));
      head.appendChild(el('span', 'muted', `${rank} / ${size}`));
      rankBox.appendChild(head);
      top.forEach((t) => {
        const row = el('div', 'row-between');
        row.appendChild(el('span', t.isMe ? '' : 'muted', `${t.place}. ${t.label}`));
        row.appendChild(el('span', '', `${Number(t.score || 0).toFixed(1)} ball`));
        rankBox.appendChild(row);
      });
      rankBox.appendChild(el('div', 'muted', "Ballar guruhdagi o'quvchilar orasida hisoblanadi. Boshqalarning ismi yashirilgan."));
    } else {
      rankBox.appendChild(el('div', 'muted', 'Guruh reytingi hali hisoblanmagan.'));
    }
    // Markaz bo'yicha umumiy reyting
    const cSize = Number(s.center_size || 0);
    const cRank = Number(s.center_rank || 0);
    let cTop = [];
    try { cTop = JSON.parse(s.center_top_json || '[]'); } catch (e) { cTop = []; }
    if (cSize > 0 && cRank > 0) {
      const chead = el('div', 'row-between');
      chead.appendChild(el('strong', '', 'Markaz reytingi'));
      chead.appendChild(el('span', 'muted', `${cRank} / ${cSize}`));
      rankBox.appendChild(chead);
      cTop.forEach((t) => {
        const row = el('div', 'row-between');
        row.appendChild(el('span', t.isMe ? '' : 'muted', `${t.place}. ${t.label}`));
        row.appendChild(el('span', '', `${Number(t.score || 0).toFixed(1)} ball`));
        rankBox.appendChild(row);
      });
    }
  }

  const testsWrap = $('parentTestsList');
  clear(testsWrap);
  (parentCache.tests || []).forEach((t) => {
    const card = el('div', 'item-card row-between');
    const info = el('div');
    info.appendChild(el('strong', '', t.title));
    const latest = t.latestAttempt ? ` • Oxirgi natija: ${Number(t.latestAttempt.percentage || 0).toFixed(1)}%` : '';
    info.appendChild(el('div', 'muted', `${t.subject} • ${t.questions.length} savol • ${formatTestScheduleUz(t)}${latest}`));
    card.appendChild(info);

    const wStatus = getTestWindowStatus(t);
    const btnText = wStatus === 'UPCOMING'
      ? 'Hali boshlanmagan'
      : wStatus === 'EXPIRED'
        ? 'Muddati tugagan'
        : t.latestAttempt ? 'Qayta ishlash' : 'Testni boshlash';
    const startBtn = el('button', 'btn btn-primary btn-sm', btnText);
    startBtn.type = 'button';
    startBtn.disabled = wStatus !== 'OPEN';
    startBtn.onclick = () => openParentRunner(t);
    card.appendChild(startBtn);
    testsWrap.appendChild(card);
  });

  const histWrap = $('parentHistoryList');
  clear(histWrap);
  const recentTests = (() => {
    try { return JSON.parse(s.recent_tests_json || '[]'); } catch { return []; }
  })();
  recentTests.forEach((rt) => {
    const card = el('div', 'item-card');
    card.appendChild(el('strong', '', `${rt.title} — ${rt.pct}%`));
    card.appendChild(el('div', 'muted', `${rt.correct}/${rt.total} to'g'ri • ${rt.mode}`));
    histWrap.appendChild(card);
  });
}

function stopRunnerTimer() {
  if (runnerTimerInterval) {
    clearInterval(runnerTimerInterval);
    runnerTimerInterval = null;
  }
}

async function submitParentRunner() {
  if (!activeRunnerTest) return;
  stopRunnerTimer();
  const answers = activeRunnerTest.questions.map((q, idx) => {
    const isOpen = String(q.type || 'YOPIQ').toUpperCase() === 'OCHIQ';
    if (isOpen) {
      const inp = document.querySelector(`#runnerQuestionsWrap input[data-q-idx="${idx}"]`);
      return inp ? inp.value.trim() : '';
    }
    const checked = document.querySelector(`#runnerQuestionsWrap input[name="runner_q_${idx}"]:checked`);
    return checked ? checked.value : '';
  });

  try {
    const res = await api('/api/parent/submit-test', {
      method: 'POST',
      body: JSON.stringify({ testId: activeRunnerTest.id, answers })
    });
    showToast(`Natija: ${res.correctCount}/${res.totalCount} (${res.percentage}%)`);
    $('parentTestRunnerCard').classList.add('hidden');
    activeRunnerTest = null;
  } catch (err) {
    showToast(err.message);
  }
}

function openParentRunner(test) {
  stopRunnerTimer();
  activeRunnerTest = test;
  $('parentTestRunnerCard').classList.remove('hidden');
  $('runnerTitle').textContent = `${test.title} (${test.questions.length} savol)`;
  const wrap = $('runnerQuestionsWrap');
  clear(wrap);

  const nowSec = Math.floor(Date.now() / 1000);
  const baseSec = Math.max(60, Math.min(360 * 60, Number(test.durationMinutes || 30) * 60));
  const mode = String(test.availabilityMode || 'DOIMIY').toUpperCase();
  const wEnd = Number(test.windowEndEpoch || 0);
  let remainingSec = (mode === 'CHEGARALANGAN' && wEnd > nowSec)
    ? Math.min(baseSec, Math.max(1, wEnd - nowSec))
    : baseSec;

  const badge = $('runnerTimerBadge');
  const updateTimerUi = () => {
    const m = Math.floor(remainingSec / 60);
    const s = remainingSec % 60;
    badge.textContent = `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
    badge.className = remainingSec < 60 ? 'pill pill-danger' : 'pill pill-success';
  };
  updateTimerUi();
  runnerTimerInterval = setInterval(() => {
    remainingSec--;
    updateTimerUi();
    if (remainingSec <= 0) {
      submitParentRunner();
    }
  }, 1000);

  test.questions.forEach((q, idx) => {
    const box = el('div', 'item-card stack-xs');
    box.appendChild(el('strong', '', `${idx + 1}. ${q.text}`));
    const isOpen = String(q.type || 'YOPIQ').toUpperCase() === 'OCHIQ';
    if (isOpen) {
      const inp = el('input');
      inp.type = 'text';
      inp.dataset.qIdx = String(idx);
      inp.placeholder = 'Javobingizni yozing...';
      box.appendChild(inp);
    } else {
      const row = el('div', 'row-wrap');
      const opts = [['A', q.optionA], ['B', q.optionB], ['C', q.optionC], ['D', q.optionD]];
      if (q.optionE) opts.push(['E', q.optionE]);
      opts.forEach(([lt, text]) => {
        const lbl = el('label');
        lbl.style.display = 'inline-flex';
        lbl.style.alignItems = 'center';
        lbl.style.gap = '6px';
        lbl.style.margin = '0';
        const radio = el('input');
        radio.type = 'radio';
        radio.name = `runner_q_${idx}`;
        radio.value = lt;
        radio.style.width = 'auto';
        lbl.appendChild(radio);
        lbl.appendChild(document.createTextNode(`${lt}) ${text}`));
        row.appendChild(lbl);
      });
      box.appendChild(row);
    }
    wrap.appendChild(box);
  });
}

// --- EVENT WIRING ---
document.querySelectorAll('.role-tab').forEach((btn) => {
  btn.addEventListener('click', () => {
    currentRole = btn.dataset.role;
    updateAuthRoleUi();
  });
});

$('themeToggleBtn').addEventListener('click', () => {
  document.body.classList.toggle('theme-light');
});

$('signOutBtn').addEventListener('click', () => {
  authToken = null;
  centerCache = null;
  parentCache = null;
  $('authCode').value = '';
  showWorkspace('authView');
  updateAuthRoleUi();
});

$('authForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  const errBox = $('authError');
  errBox.classList.add('hidden');
  const login = $('authLogin').value.trim();
  const code = $('authCode').value.trim();
  try {
    if (currentRole === 'SUPER_ADMIN') {
      const res = await api('/api/super-admin/login', {
        method: 'POST',
        body: JSON.stringify({ code, setupFirstTime: !superAdminConfigured })
      });
      authToken = res.token;
      showWorkspace('superAdminView');
      await loadSuperAdmin();
    } else if (currentRole === 'ADMIN' || currentRole === 'TEACHER') {
      const res = await api('/api/center/login', {
        method: 'POST',
        body: JSON.stringify({ mode: currentRole, login, code })
      });
      authToken = res.token;
      showWorkspace('centerView');
      await loadCenterDashboard();
    } else {
      const res = await api('/api/parent/login', {
        method: 'POST',
        body: JSON.stringify({ login, code })
      });
      authToken = res.token;
      parentCache = res;
      showWorkspace('parentView');
      renderParentPortal();
    }
  } catch (err) {
    errBox.textContent = err.message;
    errBox.classList.remove('hidden');
  }
});

$('saRefreshBtn').addEventListener('click', () => loadSuperAdmin().catch((e) => showToast(e.message)));
$('saSearchInput').addEventListener('input', renderSuperAdminCenters);
$('saNewCenterToggle').addEventListener('click', () => $('saCreateCenterCard').classList.toggle('hidden'));
$('saCancelCreateBtn').addEventListener('click', () => $('saCreateCenterCard').classList.add('hidden'));

$('saCreateCenterForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  try {
    await api('/api/super-admin/centers', {
      method: 'POST',
      body: JSON.stringify({
        name: $('saCenterName').value,
        adminCode: $('saCenterCode').value,
        plan: $('saCenterPlan').value,
        maxStudents: Number($('saCenterQuota').value || 500),
        renderPortalUrl: $('saCenterPortalUrl').value
      })
    });
    e.target.reset();
    $('saCreateCenterCard').classList.add('hidden');
    showToast('Yangi markaz yaratildi!');
    await loadSuperAdmin();
  } catch (err) {
    showToast(err.message);
  }
});

$('saBroadcastForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  try {
    await api('/api/super-admin/broadcast', {
      method: 'POST',
      body: JSON.stringify({
        title: $('saAnnTitle').value,
        message: $('saAnnMessage').value,
        targetPlan: $('saAnnPlan').value
      })
    });
    e.target.reset();
    showToast("Global e'lon barcha faol markazlarga yuborildi.");
    await loadSuperAdmin();
  } catch (err) {
    showToast(err.message);
  }
});

document.querySelectorAll('.subnav-btn').forEach((btn) => {
  btn.addEventListener('click', () => {
    document.querySelectorAll('.subnav-btn').forEach((b) => b.classList.toggle('active', b === btn));
    const tab = btn.dataset.tab;
    $('centerTabJournal').classList.toggle('hidden', tab !== 'journal');
    $('centerTabStudents').classList.toggle('hidden', tab !== 'students');
    $('centerTabTests').classList.toggle('hidden', tab !== 'tests');
    $('centerTabPayments').classList.toggle('hidden', tab !== 'payments');
  });
});

$('centerRefreshBtn').addEventListener('click', () => loadCenterDashboard().catch((e) => showToast(e.message)));
$('journalGroupFilter').addEventListener('change', renderJournalTable);
$('renderBlankBtn').addEventListener('click', renderOmrPreview);
$('printBlankBtn').addEventListener('click', () => {
  renderOmrPreview();
  window.print();
});

$('testAvailabilityMode').addEventListener('change', (e) => {
  const isLimited = e.target.value === 'CHEGARALANGAN';
  $('testWindowFields').classList.toggle('hidden', !isLimited);
  if (isLimited && !$('testWindowDate').value) {
    $('testWindowDate').value = new Date().toISOString().slice(0, 10);
  }
});

function parseWebCsvLine(line, delim) {
  const out = [];
  let cur = '';
  let inQuotes = false;
  for (let i = 0; i < line.length; i++) {
    const ch = line[i];
    if (ch === '"') {
      if (inQuotes && line[i + 1] === '"') {
        cur += '"';
        i++;
      } else {
        inQuotes = !inQuotes;
      }
    } else if (ch === delim && !inQuotes) {
      out.push(cur.trim());
      cur = '';
    } else {
      cur += ch;
    }
  }
  out.push(cur.trim());
  return out;
}

function parseQuestionsFromWebFile(rawText) {
  const lines = rawText.replace(/^\uFEFF/, '').split(/\r?\n/).map((l) => l.trim()).filter(Boolean);
  if (lines.length === 0) return [];
  const sample = lines.slice(0, 5).join('\n');
  const delim = sample.includes('\t') ? '\t' : sample.includes(';') ? ';' : sample.includes('|') ? '|' : sample.includes(',') ? ',' : '';
  const parsed = [];
  if (delim) {
    lines.forEach((line, i) => {
      const cols = parseWebCsvLine(line, delim);
      if (i === 0 && /savol|question/i.test(cols[0] || '')) return;
      if (cols.length >= 6) {
        const hasE = cols.length >= 7 && /^[A-E]$/i.test(cols[6] || '');
        const ans = (hasE ? cols[6] : cols[5] || 'A').trim();
        parsed.push({
          type: 'YOPIQ',
          text: cols[0] || `${parsed.length + 1}-savol`,
          optionA: cols[1] || 'A',
          optionB: cols[2] || 'B',
          optionC: cols[3] || 'C',
          optionD: cols[4] || 'D',
          optionE: hasE ? cols[5] : '',
          correctOption: ans.toUpperCase()
        });
      } else if (cols.length >= 2) {
        parsed.push({
          type: 'OCHIQ',
          text: cols[0],
          correctOption: cols[1]
        });
      }
    });
  }
  return parsed;
}

$('testImportFileInput').addEventListener('change', async (e) => {
  const file = e.target.files?.[0];
  if (!file) {
    importedWebQuestions = [];
    $('testImportStatus').textContent = '';
    return;
  }
  const text = await file.text();
  importedWebQuestions = parseQuestionsFromWebFile(text);
  $('testImportStatus').textContent = importedWebQuestions.length > 0
    ? `${importedWebQuestions.length} ta savol fayldan tayyorlandi.`
    : "Savollar topilmadi (CSV/TXT ustunlari: Savol, A, B, C, D, Javob).";
});

$('centerCreateTestForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  const title = $('testTitleInput').value.trim();
  const subject = $('testSubjectInput').value.trim() || 'Umumiy';
  const groupId = $('testGroupInput').value;
  const durationMinutes = Math.min(360, Math.max(1, Number($('testDurationInput').value || 30)));
  const availabilityMode = $('testAvailabilityMode').value || 'DOIMIY';

  let windowStartEpoch = 0;
  let windowEndEpoch = 0;
  if (availabilityMode === 'CHEGARALANGAN') {
    const dStr = $('testWindowDate').value || new Date().toISOString().slice(0, 10);
    const sStr = $('testWindowStart').value || '19:00';
    const eStr = $('testWindowEnd').value || '20:00';
    const sMs = new Date(`${dStr}T${sStr}:00`).getTime();
    const eMs = new Date(`${dStr}T${eStr}:00`).getTime();
    if (!Number.isFinite(sMs) || !Number.isFinite(eMs) || eMs <= sMs) {
      showToast("Chegaralangan test uchun sana va vaqtni to'g'ri kiriting (tugash boshlanishdan keyin bo'lsin).");
      return;
    }
    windowStartEpoch = Math.floor(sMs / 1000);
    windowEndEpoch = Math.floor(eMs / 1000);
  }

  let questions = importedWebQuestions.slice();
  if (questions.length === 0) {
    const closedCount = Math.min(60, Math.max(1, Number($('testClosedCountInput').value || 30)));
    const openCount = Math.min(15, Math.max(0, Number($('testOpenCountInput').value || 0)));
    const closedLetters = $('testClosedKeysInput').value.toUpperCase().replace(/[^A-E]/g, '');
    const openKeys = $('testOpenKeysInput').value.split(',').map((s) => s.trim()).filter(Boolean);

    for (let i = 0; i < closedCount; i++) {
      questions.push({
        type: 'YOPIQ',
        text: `${i + 1}-savol (Yopiq)`,
        optionA: 'A', optionB: 'B', optionC: 'C', optionD: 'D', optionE: 'E',
        correctOption: closedLetters[i] || 'A'
      });
    }
    for (let j = 0; j < openCount; j++) {
      questions.push({
        type: 'OCHIQ',
        text: `${closedCount + j + 1}-savol (Ochiq yozma)`,
        correctOption: openKeys[j] || "TO'G'RI"
      });
    }
  }

  try {
    await api('/api/center/tests/create', {
      method: 'POST',
      body: JSON.stringify({
        title,
        subject,
        groupId,
        durationMinutes,
        availabilityMode,
        windowStartEpoch,
        windowEndEpoch,
        questions
      })
    });
    e.target.reset();
    importedWebQuestions = [];
    $('testImportStatus').textContent = '';
    $('testWindowFields').classList.add('hidden');
    showToast('Test Neon bazasiga saqlandi!');
    await loadCenterDashboard();
  } catch (err) {
    showToast(err.message);
  }
});

$('centerPaymentForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  try {
    await api('/api/center/payments/save', {
      method: 'POST',
      body: JSON.stringify({
        studentId: $('paymentStudentSelect').value,
        paidAmount: Number($('paymentAmountInput').value || 0),
        note: $('paymentNoteInput').value
      })
    });
    e.target.reset();
    showToast("To'lov qayd etildi!");
    await loadCenterDashboard();
  } catch (err) {
    showToast(err.message);
  }
});

$('runnerCloseBtn').addEventListener('click', () => {
  stopRunnerTimer();
  $('parentTestRunnerCard').classList.add('hidden');
  activeRunnerTest = null;
});

$('runnerSubmitBtn').addEventListener('click', submitParentRunner);

refreshHealth();
updateAuthRoleUi();
