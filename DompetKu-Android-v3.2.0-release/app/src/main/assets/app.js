// DompetKu v3.2.0 — Full Application Controller
const STORAGE_KEY = "dompetku_apk_v1";
const PRE_V3_SNAPSHOT_KEY = "dompetku_apk_v1_pre_v3_backup";
const DRAFT_KEY = "dompetku_tx_draft_v3";
const MONTH_SHORT_ID = ["Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des"];
const MONTH_FULL_ID = ["Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli", "Agustus", "September", "Oktober", "November", "Desember"];
const WEEKDAY_SHORT_ID = ["Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab"];
const WEEKDAY_FULL_ID = ["Minggu", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu"];
const TF_LABELS = {
  daily: "Harian", weekly: "Mingguan", monthly: "Bulanan",
  three_months: "3 Bulan", yearly: "Tahunan", custom: "Custom"
};

const DEFAULT_MONTHLY_BUDGET_LINES = [
  { id: "bl_kos", activity: "KOS", categoryId: "c_ck_33", subcategoryName: "Kos", qty: 1, unitPrice: 2200000 },
  { id: "bl_makan_kerja", activity: "Makan (Hari Kerja)", categoryId: "c_food", subcategoryName: "Makan (Hari Kerja)", qty: 23, unitPrice: 25000 },
  { id: "bl_makan_libur", activity: "Makan (Hari Libur)", categoryId: "c_food", subcategoryName: "Makan (Hari Libur)", qty: 8, unitPrice: 50000 },
  { id: "bl_bensin", activity: "Bensin (Pertamax)", categoryId: "c_trans", subcategoryName: "Bensin", qty: 4, unitPrice: 100000 },
  { id: "bl_listrik", activity: "Listrik", categoryId: "c_bill", subcategoryName: "Listrik", qty: 1, unitPrice: 300000 },
  { id: "bl_laundry", activity: "Laundry", categoryId: "c_laundry", subcategoryName: "Cuci Setrika", qty: 6, unitPrice: 50000 },
  { id: "bl_paket_data", activity: "Paket Data", categoryId: "c_ck_37", subcategoryName: "Paket Data", qty: 1, unitPrice: 100000 },
  { id: "bl_potong_rambut", activity: "Potong Rambut", categoryId: "c_ck_23", subcategoryName: "Potong Rambut", qty: 1, unitPrice: 50000 },
  { id: "bl_belanja_bulanan", activity: "Belanja Bulanan", categoryId: "c_shop", subcategoryName: "Belanja Bulanan", qty: 1, unitPrice: 500000 },
  { id: "bl_genshin", activity: "Genshin", categoryId: "c_fun", subcategoryName: "Genshin", qty: 1, unitPrice: 100000 },
  { id: "bl_hsr", activity: "HSR", categoryId: "c_fun", subcategoryName: "HSR", qty: 1, unitPrice: 100000 },
  { id: "bl_galon", activity: "Galon Air", categoryId: "c_shop", subcategoryName: "Galon Air", qty: 2, unitPrice: 25000 },
  { id: "bl_jajan", activity: "Jajan", categoryId: "c_ck_17", subcategoryName: "Jajan", qty: 1, unitPrice: 800000 }
];

const DEFAULT_CATEGORIES = [
  { id: "c_food", name: "Makanan", type: "expense", icon: "🍜", color: "#E11D48", sortOrder: 0, archived: false, subcategories: [
    { id: "sub_food_0", name: "Makan (Hari Kerja)", archived: false },
    { id: "sub_food_1", name: "Makan (Hari Libur)", archived: false },
    { id: "sub_food_2", name: "Makan Siang", archived: false },
    { id: "sub_food_3", name: "Makan Malam", archived: false },
    { id: "sub_food_4", name: "Sarapan", archived: false }
  ]},
  { id: "c_ck_17", name: "Jajan / Cemilan", type: "expense", icon: "🍿", color: "#D97706", sortOrder: 1, archived: false, subcategories: [
    { id: "sub_snack_0", name: "Jajan", archived: false },
    { id: "sub_snack_1", name: "Kopi", archived: false },
    { id: "sub_snack_2", name: "Snack", archived: false }
  ]},
  { id: "c_trans", name: "Transportasi", type: "expense", icon: "🚗", color: "#2563EB", sortOrder: 2, archived: false, subcategories: [
    { id: "sub_trans_0", name: "Bensin", archived: false },
    { id: "sub_trans_1", name: "GoRide", archived: false },
    { id: "sub_trans_2", name: "GoCar", archived: false },
    { id: "sub_trans_3", name: "Tiket KAI", archived: false },
    { id: "sub_trans_4", name: "Cuci Motor", archived: false }
  ]},
  { id: "c_shop", name: "Belanja", type: "expense", icon: "🛍️", color: "#DB2777", sortOrder: 3, archived: false, subcategories: [
    { id: "sub_shop_0", name: "Belanja Bulanan", archived: false },
    { id: "sub_shop_1", name: "Galon Air", archived: false },
    { id: "sub_shop_2", name: "Kebutuhan Harian", archived: false }
  ]},
  { id: "c_bill", name: "Tagihan", type: "expense", icon: "⚡", color: "#CA8A04", sortOrder: 4, archived: false, subcategories: [
    { id: "sub_bill_0", name: "Listrik", archived: false },
    { id: "sub_bill_1", name: "Internet / WiFi", archived: false },
    { id: "sub_bill_2", name: "Air", archived: false }
  ]},
  { id: "c_laundry", name: "Laundry", type: "expense", icon: "🧺", color: "#0D9488", sortOrder: 5, archived: false, subcategories: [
    { id: "sub_laundry_0", name: "Cuci Setrika", archived: false },
    { id: "sub_laundry_1", name: "Cuci Kilat", archived: false }
  ]},
  { id: "c_fun", name: "Hiburan", type: "expense", icon: "🎮", color: "#7C3AED", sortOrder: 6, archived: false, subcategories: [
    { id: "sub_fun_0", name: "Genshin", archived: false },
    { id: "sub_fun_1", name: "HSR", archived: false },
    { id: "sub_fun_2", name: "Top Up Game", archived: false },
    { id: "sub_fun_3", name: "Streaming", archived: false }
  ]},
  { id: "c_health", name: "Kesehatan", type: "expense", icon: "💊", color: "#DC2626", sortOrder: 7, archived: false, subcategories: [
    { id: "sub_health_0", name: "BPJS", archived: false },
    { id: "sub_health_1", name: "Apotek / Obat", archived: false }
  ]},
  { id: "c_ck_33", name: "Rumah / Kos", type: "expense", icon: "🏠", color: "#EA580C", sortOrder: 8, archived: false, subcategories: [
    { id: "sub_home_0", name: "Kos", archived: false },
    { id: "sub_home_1", name: "Perawatan", archived: false }
  ]},
  { id: "c_ck_37", name: "Pulsa & Data", type: "expense", icon: "📶", color: "#0284C7", sortOrder: 9, archived: false, subcategories: [
    { id: "sub_pulsa_0", name: "Paket Data", archived: false },
    { id: "sub_pulsa_1", name: "Pulsa", archived: false }
  ]},
  { id: "c_ck_23", name: "Perawatan", type: "expense", icon: "💈", color: "#DB2777", sortOrder: 10, archived: false, subcategories: [
    { id: "sub_care_0", name: "Potong Rambut", archived: false }
  ]},
  { id: "c_edu", name: "Pendidikan", type: "expense", icon: "📚", color: "#4F46E5", sortOrder: 11, archived: false, subcategories: [] },
  { id: "c_other_e", name: "Lainnya", type: "expense", icon: "📦", color: "#64748B", sortOrder: 12, archived: false, subcategories: [] },
  { id: "c_salary", name: "Gaji", type: "income", icon: "💼", color: "#157A4B", sortOrder: 13, archived: false, subcategories: [
    { id: "sub_sal_0", name: "Gaji Bulanan", archived: false },
    { id: "sub_sal_1", name: "Tunjangan", archived: false }
  ]},
  { id: "c_bonus", name: "Bonus", type: "income", icon: "🎉", color: "#0D9488", sortOrder: 14, archived: false, subcategories: [
    { id: "sub_bon_0", name: "Konsinyering", archived: false },
    { id: "sub_bon_1", name: "Beras", archived: false }
  ]},
  { id: "c_transfer_in", name: "Transfer Masuk", type: "income", icon: "💸", color: "#059669", sortOrder: 15, archived: false, subcategories: [
    { id: "sub_tin_0", name: "Keluarga", archived: false },
    { id: "sub_tin_1", name: "Reimburse", archived: false }
  ]},
  { id: "c_gift", name: "Hadiah", type: "income", icon: "🎁", color: "#7C3AED", sortOrder: 16, archived: false, subcategories: [] },
  { id: "c_other_i", name: "Lainnya", type: "income", icon: "✨", color: "#64748B", sortOrder: 17, archived: false, subcategories: [] }
];

// Runtime State (NOTE: balanceVisible is NEVER persisted — always false on cold start [1])
let state = null;
let bootstrapCfg = null;
let balanceVisible = false;
let currentTab = "dashboard";
let currentPeriod = "daily";
let periodStepOffset = 0;
let dashChartType = "donut";
let editingTxId = null;
let editingPocketId = null;
let editingBalancePocketId = null;
let editingCatId = null;
let selectedTxType = "expense";
let catMgmtTab = "expense";
let budgetModalTf = "daily";
let draftMonthlyLines = [];
let pendingRestoreCandidate = null;
let activeInsights = [];
let activeInsightIndex = 0;
let activeReminders = [];
let reminderTabMode = "at_time";
let reminderCountdownTimer = null;
let exportFormat = "xlsx";
let exportTimeframe = "monthly";
let lastDriveDiagText = "";
let nativeTodayIso = null;
let activeCustomTfId = "";
let editingCustomTfId = null;
const MAX_CUSTOM_TIMEFRAMES = 10;
const expandedCatIds = new Set();
let subcatDialogState = null;
let budgetEditorMode = "category";
let draftBudgetByCat = {};
let topCatActivePage = 0; // 0 = Top Pengeluaran, 1 = Top Pemasukan
let topCatPeriodTotals = { expense: 0, income: 0 };

function ico(keyOrEmoji, size = 18, fallback = "tag", catId = null) {
  return window.DompetKuIcons ? window.DompetKuIcons.render(keyOrEmoji, size, "", fallback, catId) : "";
}
function formatFullIndonesianDate(iso) {
  const dt = parseLocalDate(iso || nativeTodayIso || localDateIso());
  return `${WEEKDAY_FULL_ID[dt.getDay()]}, ${dt.getDate()} ${MONTH_FULL_ID[dt.getMonth()]} ${dt.getFullYear()}`;
}

// [2] 6-Digit PIN Flow State
let pinFlow = null; // "unlock" | "migrate_verify" | "create_first" | "create_confirm" | "change_verify" | "disable_verify"
let pinExpectedLen = 6;
let pinBuffer = "";
let pinPendingNew = "";
let pinLockoutInterval = null;

/* ==================== [3] GLOBAL SIGN COLOR RULE ==================== */
const SPENDING_UP_IS_NEGATIVE = true;

function signColor(value) {
  const n = Number(value) || 0;
  if (n > 0) return { tone: "positive", signPrefix: "+", arrowSymbol: "▲", textVar: "var(--sign-pos)", pillCls: "pill-pos", heroPillCls: "pill-hero-pos" };
  if (n < 0) return { tone: "negative", signPrefix: "-", arrowSymbol: "▼", textVar: "var(--sign-neg)", pillCls: "pill-neg", heroPillCls: "pill-hero-neg" };
  return { tone: "neutral", signPrefix: "", arrowSymbol: "•", textVar: "var(--sign-neu)", pillCls: "pill-neu", heroPillCls: "pill-hero-neu" };
}

function incomeTrendMetric(cur, prev) {
  const delta = cur - prev;
  const pct = prev > 0 ? Math.round((delta / prev) * 100) : null;
  const pres = signColor(delta);
  const label = pct === null ? (delta === 0 ? "0%" : "Baru") : `${pct > 0 ? "+" : pct < 0 ? "-" : ""}${Math.abs(pct)}%`;
  return { delta, pct, label, pres };
}

function spendingTrendMetric(cur, prev) {
  const rawDelta = cur - prev;
  const balanceImpact = SPENDING_UP_IS_NEGATIVE ? -rawDelta : rawDelta;
  const pct = prev > 0 ? Math.round((rawDelta / prev) * 100) : null;
  const base = signColor(balanceImpact);
  const arrowSymbol = rawDelta > 0 ? "▲" : rawDelta < 0 ? "▼" : "•";
  const signPrefix = rawDelta > 0 ? "+" : rawDelta < 0 ? "-" : "";
  const label = pct === null ? (rawDelta === 0 ? "0%" : "Baru") : `${pct > 0 ? "+" : pct < 0 ? "-" : ""}${Math.abs(pct)}%`;
  return { delta: rawDelta, pct, label, pres: { ...base, arrowSymbol, signPrefix } };
}

/* ==================== [5] SHARED CURRENCY & DATE FORMATTERS ==================== */
function formatNumberId(val) {
  const n = Math.round(Number(val) || 0);
  const sign = n < 0 ? "-" : "";
  return sign + Math.abs(n).toString().replace(/\B(?=(\d{3})+(?!\d))/g, ".");
}

function formatIdr(val, showPlus = false) {
  const n = Math.round(Number(val) || 0);
  const absF = formatNumberId(Math.abs(n));
  if (n < 0) return `-Rp ${absF}`;
  if (n > 0 && showPlus) return `+Rp ${absF}`;
  return `Rp ${absF}`;
}

function formatCompact(val, includePrefix = false) {
  const n = Math.round(Number(val) || 0);
  const sign = n < 0 ? "-" : "";
  const prefix = includePrefix ? "Rp " : "";
  const abs = Math.abs(n);
  const fmtScaled = (div, suf) => {
    const r = Math.round((abs / div) * 10) / 10;
    return Math.abs(r - Math.round(r)) < 0.05 ? `${Math.round(r)}${suf}` : `${r.toFixed(1).replace(".", ",")}${suf}`;
  };
  let body;
  if (abs >= 1e9) body = fmtScaled(1e9, "M");
  else if (abs >= 1e6) body = fmtScaled(1e6, "jt");
  else if (abs >= 10000) body = `${Math.round(abs / 1000)}rb`;
  else if (abs >= 1000) body = fmtScaled(1000, "rb");
  else body = String(abs);
  return `${sign}${prefix}${body}`;
}

function parseRawAmount(str, allowNegative = false) {
  if (!str) return 0;
  const trimmed = String(str).trim();
  const isNeg = allowNegative && (trimmed.startsWith("-") || trimmed.startsWith("−"));
  const digits = trimmed.replace(/\D/g, "").replace(/^0+/, "").slice(0, 15);
  if (!digits) return 0;
  const mag = Number(digits) || 0;
  return mag === 0 ? 0 : (isNeg ? -mag : mag);
}

function formatInputWithCursor(rawText, cursorPos, allowNegative = false) {
  const text = String(rawText || "");
  const safeCursor = Math.max(0, Math.min(cursorPos || 0, text.length));
  const trimmedStart = text.trimStart();
  const hasMinus = allowNegative && (trimmedStart.startsWith("-") || trimmedStart.startsWith("−"));
  let digitsBefore = 0, rawDigits = "";
  for (let i = 0; i < text.length; i++) {
    const ch = text[i];
    if (ch >= "0" && ch <= "9") { rawDigits += ch; if (i < safeCursor) digitsBefore++; }
  }
  if (!rawDigits) return hasMinus ? { display: "-", cursor: 1, raw: 0 } : { display: "", cursor: 0, raw: 0 };
  let firstNZ = -1;
  for (let i = 0; i < rawDigits.length; i++) { if (rawDigits[i] !== "0") { firstNZ = i; break; } }
  let cleanDigits = firstNZ === -1 ? "0" : rawDigits.slice(firstNZ);
  const stripped = firstNZ === -1 ? rawDigits.length - 1 : firstNZ;
  cleanDigits = cleanDigits.slice(0, 15);
  const adjBefore = Math.max(0, Math.min(digitsBefore - stripped, cleanDigits.length));
  const mag = Number(cleanDigits) || 0;
  const display = (hasMinus && mag > 0) ? ("-" + formatNumberId(mag)) : (hasMinus && mag === 0 ? "-" : formatNumberId(mag));
  let newCursor = (hasMinus && display.startsWith("-")) ? 1 : 0;
  if (adjBefore > 0 && mag > 0) {
    let seen = 0;
    for (let i = 0; i < display.length; i++) {
      if (display[i] >= "0" && display[i] <= "9") { seen++; if (seen === adjBefore) { newCursor = i + 1; break; } }
    }
  }
  return { display, cursor: newCursor, raw: mag === 0 ? 0 : (hasMinus ? -mag : mag) };
}

function syncSignedFieldVisual(inputEl, toggleBtnId) {
  if (!inputEl) return;
  const isNeg = inputEl.value.trim().startsWith("-");
  inputEl.classList.toggle("is-neg", isNeg);
  const btn = toggleBtnId ? document.getElementById(toggleBtnId) : null;
  if (btn) btn.classList.toggle("is-neg", isNeg);
}

function toggleSignedField(inputId, toggleBtnId, onAfter) {
  const inputEl = document.getElementById(inputId);
  if (!inputEl) return;
  const trimmed = inputEl.value.trim();
  const isNeg = trimmed.startsWith("-") || trimmed.startsWith("−");
  const mag = Math.abs(parseRawAmount(trimmed, true));
  if (mag === 0) {
    inputEl.value = isNeg ? "" : "-";
  } else {
    inputEl.value = isNeg ? formatNumberId(mag) : ("-" + formatNumberId(mag));
  }
  syncSignedFieldVisual(inputEl, toggleBtnId);
  inputEl.focus();
  if (onAfter) onAfter(parseRawAmount(inputEl.value, true));
}

function attachLiveIdrInput(inputEl, allowNegFn = () => false, onChange = null) {
  inputEl.addEventListener("input", () => {
    const allowNeg = typeof allowNegFn === "function" ? allowNegFn() : !!allowNegFn;
    const pos = inputEl.selectionStart != null ? inputEl.selectionStart : inputEl.value.length;
    const res = formatInputWithCursor(inputEl.value, pos, allowNeg);
    inputEl.value = res.display;
    try { inputEl.setSelectionRange(res.cursor, res.cursor); } catch (_) {}
    if (onChange) onChange(res.raw);
  });
}

function pad2(n) { return String(n).padStart(2, "0"); }
function localDateIso(d = new Date()) { return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`; }
function localTimeHm(d = new Date()) { return `${pad2(d.getHours())}:${pad2(d.getMinutes())}`; }
function parseLocalDate(iso) { const [y, m, d] = (iso || localDateIso()).split("-").map(Number); return new Date(y, (m || 1) - 1, d || 1); }
function toTimestampEpochMs(dateIso, timeHm) {
  const [y, m, d] = (dateIso || localDateIso()).split("-").map(Number);
  const [hh, mm] = (timeHm || "12:00").split(":").map(Number);
  return new Date(y, (m || 1) - 1, d || 1, hh || 0, mm || 0, 0, 0).getTime();
}
function formatDayMonthYear(iso) { const [y, m, d] = (iso || localDateIso()).split("-").map(Number); return `${pad2(d)} ${MONTH_SHORT_ID[(m || 1) - 1]} ${y}`; }
function formatWeekdayDate(iso) {
  const dt = parseLocalDate(iso);
  return `${WEEKDAY_SHORT_ID[dt.getDay()]}, ${pad2(dt.getDate())} ${MONTH_SHORT_ID[dt.getMonth()]} ${dt.getFullYear()}`;
}
function formatEpochReadable(epochMs) {
  if (!epochMs || epochMs <= 0) return "Belum pernah";
  const d = new Date(Number(epochMs));
  return `${pad2(d.getDate())} ${MONTH_SHORT_ID[d.getMonth()]} ${d.getFullYear()} ${pad2(d.getHours())}:${pad2(d.getMinutes())}`;
}
function escapeHtml(s) {
  return String(s || "").replace(/[&<>"']/g, m => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[m]));
}

/* ==================== T15 SAVED CUSTOM TIMEFRAMES + DATE RANGE RESOLVER ==================== */
function autoNameCustomRange(startIso, endIso) {
  const s = parseLocalDate(startIso), e = parseLocalDate(endIso);
  const sMon = MONTH_SHORT_ID[s.getMonth()], eMon = MONTH_SHORT_ID[e.getMonth()];
  if (startIso === endIso) return `${s.getDate()} ${sMon} ${s.getFullYear()}`;
  if (s.getFullYear() === e.getFullYear()) return `${s.getDate()} ${sMon} - ${e.getDate()} ${eMon} ${e.getFullYear()}`;
  return `${s.getDate()} ${sMon} ${s.getFullYear()} - ${e.getDate()} ${eMon} ${e.getFullYear()}`;
}

function getActiveCustomTimeframe() {
  const list = state?.customTimeframes || [];
  if (!list.length) return null;
  return list.find(x => x.id === activeCustomTfId) || list[0];
}

function renderCustomRangeBar() {
  const box = document.getElementById("customRangeBox");
  const chipsEl = document.getElementById("customRangeChips");
  const datesEl = document.getElementById("customRangeActiveDates");
  if (!box || !chipsEl) return;
  box.classList.toggle("show", currentPeriod === "custom");
  const list = state.customTimeframes || [];
  const active = getActiveCustomTimeframe();
  if (active) activeCustomTfId = active.id;

  const chipsHtml = list.map(item =>
    `<button type="button" class="chip ${active && active.id === item.id ? "active" : ""}" onclick="selectCustomTimeframe('${item.id}')">${escapeHtml(item.name)}</button>`
  ).join("");
  const addBtn = list.length < MAX_CUSTOM_TIMEFRAMES
    ? `<button type="button" class="chip" onclick="openCustomTfManagerModal(true)">+ Tambah rentang</button>`
    : "";
  chipsEl.innerHTML = chipsHtml + addBtn;
  datesEl.textContent = active
    ? `${formatDayMonthYear(active.startDate)} – ${formatDayMonthYear(active.endDate)}`
    : "Belum ada rentang kustom — ketuk + Tambah rentang";
}

function selectCustomTimeframe(id) {
  activeCustomTfId = id;
  currentPeriod = "custom";
  periodStepOffset = 0;
  state.settings.lastTimeframe = "custom";
  state.settings.lastCustomTimeframeId = id;
  saveState();
  renderAll();
}

function openCustomTfManagerModal(focusAdd = false) {
  resetCustomTfForm();
  renderCustomTfList();
  window.SheetStack.open("customTfModal");
  if (focusAdd) setTimeout(() => document.getElementById("ctfName").focus(), 140);
}

function resetCustomTfForm() {
  editingCustomTfId = null;
  document.getElementById("ctfFormTitle").textContent = "Tambah Rentang Baru";
  document.getElementById("ctfName").value = "";
  const today = nativeTodayIso || localDateIso();
  document.getElementById("ctfStart").value = localDateIso(new Date(parseLocalDate(today).getTime() - 14 * 86400000));
  document.getElementById("ctfEnd").value = today;
  document.getElementById("btnCtfCancelEdit").style.display = "none";
  document.getElementById("btnCtfSave").textContent = "Simpan Rentang";
  const err = document.getElementById("errCtfRange");
  err.textContent = ""; err.classList.remove("show");
}

function renderCustomTfList() {
  const el = document.getElementById("customTfList");
  const list = state.customTimeframes || [];
  if (!list.length) {
    el.innerHTML = `<div class="empty-state" style="padding:12px;">Belum ada rentang tersimpan (maks. ${MAX_CUSTOM_TIMEFRAMES}).</div>`;
    return;
  }
  el.innerHTML = list.map(item => `
    <div class="custom-tf-card ${activeCustomTfId === item.id ? "active" : ""}">
      <div style="flex:1;min-width:0;cursor:pointer;" onclick="selectCustomTimeframe('${item.id}');closeSingleModal('customTfModal');">
        <div class="tx-title">${escapeHtml(item.name)}</div>
        <div class="tx-sub">${formatDayMonthYear(item.startDate)} – ${formatDayMonthYear(item.endDate)}</div>
      </div>
      <div style="display:flex;gap:4px;">
        <button type="button" class="btn btn-soft btn-sm" onclick="editCustomTimeframe('${item.id}')">Edit</button>
        <button type="button" class="btn btn-danger btn-sm" onclick="deleteCustomTimeframe('${item.id}')">Hapus</button>
      </div>
    </div>`).join("");
}

function editCustomTimeframe(id) {
  const item = (state.customTimeframes || []).find(x => x.id === id);
  if (!item) return;
  editingCustomTfId = id;
  document.getElementById("ctfFormTitle").textContent = "Edit Rentang Kustom";
  document.getElementById("ctfName").value = item.name;
  document.getElementById("ctfStart").value = item.startDate;
  document.getElementById("ctfEnd").value = item.endDate;
  document.getElementById("btnCtfCancelEdit").style.display = "block";
  document.getElementById("btnCtfSave").textContent = "Perbarui";
}

function launchNativeDateRangePicker() {
  const s = document.getElementById("ctfStart").value || localDateIso();
  const e = document.getElementById("ctfEnd").value || localDateIso();
  if (window.AndroidBridge && window.AndroidBridge.openMaterialDateRangePicker) {
    window.AndroidBridge.openMaterialDateRangePicker(s, e);
  } else {
    document.getElementById("ctfStart").focus();
  }
}

window.onNativeDateRangePicked = function (info) {
  if (!info || !info.startDate || !info.endDate) return;
  document.getElementById("ctfStart").value = info.startDate;
  document.getElementById("ctfEnd").value = info.endDate;
  const nameIn = document.getElementById("ctfName");
  if (!nameIn.value.trim()) nameIn.value = info.autoName || autoNameCustomRange(info.startDate, info.endDate);
};

function saveCustomTimeframe() {
  const startDate = document.getElementById("ctfStart").value;
  const endDate = document.getElementById("ctfEnd").value;
  const err = document.getElementById("errCtfRange");
  err.textContent = ""; err.classList.remove("show");
  if (!startDate || !endDate || startDate > endDate) {
    err.textContent = "Tanggal mulai harus lebih awal atau sama dengan tanggal selesai.";
    err.classList.add("show");
    return;
  }
  state.customTimeframes = state.customTimeframes || [];
  const name = document.getElementById("ctfName").value.trim() || autoNameCustomRange(startDate, endDate);
  const now = Date.now();
  if (editingCustomTfId) {
    const item = state.customTimeframes.find(x => x.id === editingCustomTfId);
    if (item) { item.name = name; item.startDate = startDate; item.endDate = endDate; item.updatedAtEpochMs = now; }
    activeCustomTfId = editingCustomTfId;
  } else {
    if (state.customTimeframes.length >= MAX_CUSTOM_TIMEFRAMES) {
      err.textContent = `Maksimal ${MAX_CUSTOM_TIMEFRAMES} rentang kustom tersimpan.`;
      err.classList.add("show");
      return;
    }
    const newItem = { id: `ctf_${now}`, name, startDate, endDate, createdAtEpochMs: now, updatedAtEpochMs: now };
    state.customTimeframes.push(newItem);
    activeCustomTfId = newItem.id;
  }
  currentPeriod = "custom";
  state.settings.lastTimeframe = "custom";
  state.settings.lastCustomTimeframeId = activeCustomTfId;
  saveState();
  resetCustomTfForm();
  renderCustomTfList();
  window.DompetKuCharts.invalidateCache();
  renderAll();
  toast("Rentang kustom disimpan ✓");
}

function deleteCustomTimeframe(id) {
  window.AppSheet.confirm({
    title: "Hapus Rentang Kustom",
    message: "Rentang kustom ini akan dihapus dari daftar tersimpan.",
    confirmLabel: "Hapus",
    danger: true,
    onConfirm: () => {
      state.customTimeframes = (state.customTimeframes || []).filter(x => x.id !== id);
      if (activeCustomTfId === id) {
        activeCustomTfId = state.customTimeframes[0]?.id || "";
        state.settings.lastCustomTimeframeId = activeCustomTfId;
        if (!activeCustomTfId && currentPeriod === "custom") {
          currentPeriod = "monthly";
          state.settings.lastTimeframe = "monthly";
        }
      }
      saveState();
      renderCustomTfList();
      window.DompetKuCharts.invalidateCache();
      renderAll();
      toast("Rentang kustom dihapus");
    }
  });
}

function resolveRangePair(timeframe = currentPeriod, offset = periodStepOffset) {
  if (timeframe === "custom") {
    const active = getActiveCustomTimeframe();
    const fallbackToday = nativeTodayIso || localDateIso();
    const s = active ? active.startDate : localDateIso(new Date(parseLocalDate(fallbackToday).getTime() - 30 * 86400000));
    const e = active ? active.endDate : fallbackToday;
    const startDate = s <= e ? s : e, endDate = s <= e ? e : s;
    const d1 = parseLocalDate(startDate), d2 = parseLocalDate(endDate);
    const span = Math.max(1, Math.round((d2 - d1) / 86400000) + 1);
    const pe = new Date(d1.getFullYear(), d1.getMonth(), d1.getDate() - 1);
    const ps = new Date(pe.getFullYear(), pe.getMonth(), pe.getDate() - span + 1);
    return {
      current: { timeframe: "custom", customId: active?.id || "", startDate, endDate, startEpochMs: d1.getTime(), endEpochMsExclusive: new Date(d2.getFullYear(), d2.getMonth(), d2.getDate() + 1).getTime(), label: active ? active.name : autoNameCustomRange(startDate, endDate), stepOffset: 0, isCurrentPeriod: true },
      previous: { timeframe: "custom", startDate: localDateIso(ps), endDate: localDateIso(pe), startEpochMs: ps.getTime(), endEpochMsExclusive: new Date(pe.getFullYear(), pe.getMonth(), pe.getDate() + 1).getTime(), label: "", stepOffset: -1, isCurrentPeriod: false }
    };
  }
  if (window.AndroidBridge && window.AndroidBridge.resolveDateRangeJson) {
    try { return JSON.parse(window.AndroidBridge.resolveDateRangeJson(timeframe, offset)); } catch (_) {}
  }
  return { current: resolveJsRange(timeframe, offset, new Date()), previous: resolveJsRange(timeframe, offset - 1, new Date()) };
}

function resolveJsRange(tf, off, anchorDate) {
  let s, e, label;
  if (tf === "daily") {
    const t = new Date(anchorDate.getFullYear(), anchorDate.getMonth(), anchorDate.getDate() + off);
    s = t; e = t; label = formatDayMonthYear(localDateIso(t));
  } else if (tf === "weekly") {
    const day = anchorDate.getDate();
    const bIdx = day <= 7 ? 0 : day <= 14 ? 1 : day <= 21 ? 2 : 3;
    const lin = anchorDate.getFullYear() * 48 + anchorDate.getMonth() * 4 + bIdx + off;
    const ty = Math.floor(lin / 48), rem = ((lin % 48) + 48) % 48, tm = Math.floor(rem / 4), tb = rem % 4;
    const lastDom = new Date(ty, tm + 1, 0).getDate();
    const sd = tb === 0 ? 1 : tb === 1 ? 8 : tb === 2 ? 15 : 22;
    const ed = tb === 0 ? 7 : tb === 1 ? 14 : tb === 2 ? 21 : lastDom;
    s = new Date(ty, tm, sd); e = new Date(ty, tm, ed);
    label = `${pad2(sd)}–${pad2(ed)} ${MONTH_SHORT_ID[tm]} ${ty}`;
  } else if (tf === "monthly") {
    const mDate = new Date(anchorDate.getFullYear(), anchorDate.getMonth() + off, 1);
    s = mDate; e = new Date(mDate.getFullYear(), mDate.getMonth() + 1, 0);
    label = `${MONTH_FULL_ID[mDate.getMonth()]} ${mDate.getFullYear()}`;
  } else if (tf === "three_months") {
    const anchor = new Date(anchorDate.getFullYear(), anchorDate.getMonth() + off * 3, 1);
    s = new Date(anchor.getFullYear(), anchor.getMonth() - 2, 1);
    e = new Date(anchor.getFullYear(), anchor.getMonth() + 1, 0);
    label = `${MONTH_SHORT_ID[s.getMonth()]} ${s.getFullYear()} – ${MONTH_SHORT_ID[e.getMonth()]} ${e.getFullYear()}`;
  } else {
    const ty = anchorDate.getFullYear() + off;
    s = new Date(ty, 0, 1); e = new Date(ty, 11, 31); label = `Tahun ${ty}`;
  }
  return {
    timeframe: tf, startDate: localDateIso(s), endDate: localDateIso(e),
    startEpochMs: s.getTime(), endEpochMsExclusive: new Date(e.getFullYear(), e.getMonth(), e.getDate() + 1).getTime(),
    label, stepOffset: off, isCurrentPeriod: off === 0
  };
}

function isTxInRange(tx, range) {
  if (tx.timestampEpochMs && tx.timestampEpochMs > 0 && range.startEpochMs && range.endEpochMsExclusive) {
    return tx.timestampEpochMs >= range.startEpochMs && tx.timestampEpochMs < range.endEpochMsExclusive;
  }
  return tx.date >= range.startDate && tx.date <= range.endDate;
}

function getTransactionsInRange(range) {
  return state.transactions.filter(t => isTxInRange(t, range)).sort((a, b) => (b.timestampEpochMs || 0) - (a.timestampEpochMs || 0));
}

/* ==================== STATE, SCHEMA v3 MIGRATION & DEFAULT BUDGET [17] ==================== */
function rollupMonthlyLines(lines) {
  const byCat = {};
  let total = 0;
  (lines || []).forEach(l => {
    const amt = Math.max(0, Number(l.qty || 0)) * Math.max(0, Number(l.unitPrice || 0));
    l.amount = amt;
    total += amt;
    if (amt > 0 && l.categoryId) byCat[l.categoryId] = (byCat[l.categoryId] || 0) + amt;
  });
  return { total, byCat };
}

function deriveBudgetSuggestions(monthlyTotal) {
  const m = Math.max(0, Number(monthlyTotal || 0));
  return {
    daily: Math.round(m / 30),
    weekly: Math.round(m / 4),
    monthly: m,
    three_months: m * 3,
    yearly: m * 12
  };
}

function createDefaultBudgetsV3() {
  const lines = JSON.parse(JSON.stringify(DEFAULT_MONTHLY_BUDGET_LINES));
  const { total, byCat } = rollupMonthlyLines(lines);
  return {
    monthlyCustomized: false,
    monthlyLines: lines,
    byTimeframe: {
      daily: { overall: 0, byCategory: {} },
      weekly: { overall: 0, byCategory: {} },
      monthly: { overall: total, byCategory: byCat },
      three_months: { overall: 0, byCategory: {} },
      yearly: { overall: 0, byCategory: {} }
    }
  };
}

function createFreshState() {
  return {
    schemaVersion: 4,
    subcategoriesSeeded: true,
    customTimeframes: [],
    pockets: [
      { id: "p_cash", name: "Tunai", icon: "💵", color: "#0B6E4F", initialBalance: 0, sortOrder: 0, archived: false, shared: false },
      { id: "p_bni", name: "Bank BNI", icon: "🏛️", color: "#EA580C", sortOrder: 1, initialBalance: 0, archived: false, shared: false },
      { id: "p_gopay", name: "GoPay", icon: "📱", color: "#0284C7", sortOrder: 2, initialBalance: 0, archived: false, shared: false },
      { id: "p_jago", name: "Bank Jago", icon: "🦁", color: "#D97706", sortOrder: 3, initialBalance: 0, archived: false, shared: false }
    ],
    categories: JSON.parse(JSON.stringify(DEFAULT_CATEGORIES)),
    transactions: [],
    budgets: createDefaultBudgetsV3(),
    smartDefaults: { lastSubcategoryByCategory: {} },
    backupMeta: { lastDriveBackupAt: 0, lastLocalBackupAt: 0 },
    recurring: [],
    debts: [],
    settings: { dark: false, currency: "IDR", hideBalance: true, lastTimeframe: "daily", lastCustomTimeframeId: "" }
  };
}

function createDemoState() {
  const s = createFreshState();
  const today = localDateIso();
  const yest = localDateIso(new Date(Date.now() - 86400000));
  s.pockets[0].initialBalance = 500000;
  s.pockets[1].initialBalance = 6500000;
  s.transactions = [
    { id: "demo_1", date: today, time: "08:15", timestampEpochMs: toTimestampEpochMs(today, "08:15"), type: "expense", amount: 25000, pocketId: "p_cash", toPocketId: null, categoryId: "c_food", subcat: "Makan (Hari Kerja)", note: "Sarapan & kopi", tags: ["#harian"] },
    { id: "demo_2", date: today, time: "12:30", timestampEpochMs: toTimestampEpochMs(today, "12:30"), type: "expense", amount: 45000, pocketId: "p_gopay", toPocketId: null, categoryId: "c_ck_17", subcat: "Jajan", note: "Kopi susu siang", tags: ["#kantor"] },
    { id: "demo_3", date: yest, time: "09:00", timestampEpochMs: toTimestampEpochMs(yest, "09:00"), type: "income", amount: 6718720, pocketId: "p_bni", toPocketId: null, categoryId: "c_salary", subcat: "Gaji Bulanan", note: "Gaji Bulanan", tags: [] }
  ];
  return s;
}

function migrateStateInJs(rawObj) {
  const s = JSON.parse(JSON.stringify(rawObj));
  s.schemaVersion = 4;
  if (!Array.isArray(s.pockets)) s.pockets = [];
  s.pockets.forEach((p, i) => {
    if (typeof p.sortOrder !== "number") p.sortOrder = i;
    if (typeof p.archived !== "boolean") p.archived = false;
  });
  if (!Array.isArray(s.transactions)) s.transactions = [];
  if (!Array.isArray(s.categories)) s.categories = JSON.parse(JSON.stringify(DEFAULT_CATEGORIES));
  if (!s.categories.some(c => c.id === "c_ck_23")) {
    s.categories.push({ id: "c_ck_23", name: "Perawatan", type: "expense", icon: "💈", color: "#DB2777", sortOrder: s.categories.length, archived: false, subcategories: [{ id: "sub_care_0", name: "Potong Rambut", archived: false }] });
  }

  const observedSub = {};
  s.transactions.forEach(t => {
    if (!t.time) t.time = "12:00";
    if (!t.timestampEpochMs || t.timestampEpochMs <= 0) t.timestampEpochMs = toTimestampEpochMs(t.date || localDateIso(), t.time);
    if (!Array.isArray(t.tags)) t.tags = [];
    if (t.categoryId && t.subcat && String(t.subcat).trim()) {
      observedSub[t.categoryId] = observedSub[t.categoryId] || new Set();
      observedSub[t.categoryId].add(String(t.subcat).trim());
    }
  });

  const defById = {};
  DEFAULT_CATEGORIES.forEach(dc => { defById[dc.id] = dc; });
  s.categories.forEach((c, i) => {
    if (typeof c.sortOrder !== "number") c.sortOrder = i;
    if (typeof c.archived !== "boolean") c.archived = false;
    if (!Array.isArray(c.subcategories)) c.subcategories = [];
    const seen = new Set(c.subcategories.map(sc => sc.name.toLowerCase()));
    if ((!s.subcategoriesSeeded || c.subcategories.length === 0) && defById[c.id]) {
      defById[c.id].subcategories.forEach((sc, idx) => {
        if (!seen.has(sc.name.toLowerCase())) { seen.add(sc.name.toLowerCase()); c.subcategories.push({ id: `sub_${c.id}_${idx}`, name: sc.name, archived: false }); }
      });
    }
    if (observedSub[c.id]) {
      let k = 0;
      observedSub[c.id].forEach(name => {
        if (!seen.has(name.toLowerCase())) { seen.add(name.toLowerCase()); c.subcategories.push({ id: `sub_${c.id}_obs_${k++}`, name, archived: false }); }
      });
    }
  });
  s.subcategoriesSeeded = true;

  // Budgets v1/v2 -> v3: preserve user-customized monthly budget; seed Rp 5.875.000 only if uncustomized
  if (!s.budgets || !s.budgets.byTimeframe) {
    const oldOverall = Number(s.budgets?.overall || 0);
    const oldByCat = s.budgets?.byCategory || {};
    s.budgets = {
      monthlyCustomized: false,
      monthlyLines: [],
      byTimeframe: {
        daily: { overall: 0, byCategory: {} },
        weekly: { overall: 0, byCategory: {} },
        monthly: { overall: oldOverall, byCategory: { ...oldByCat } },
        three_months: { overall: 0, byCategory: {} },
        yearly: { overall: 0, byCategory: {} }
      }
    };
  }
  ["daily", "weekly", "monthly", "three_months", "yearly"].forEach(tf => {
    if (!s.budgets.byTimeframe[tf]) s.budgets.byTimeframe[tf] = { overall: 0, byCategory: {} };
    if (!s.budgets.byTimeframe[tf].byCategory) s.budgets.byTimeframe[tf].byCategory = {};
  });

  const mOverall = Number(s.budgets.byTimeframe.monthly.overall || 0);
  const hasLines = Array.isArray(s.budgets.monthlyLines) && s.budgets.monthlyLines.length > 0;
  const isPlaceholder = !s.budgets.monthlyCustomized && (mOverall === 0 || mOverall === 4500000);
  if (!hasLines && isPlaceholder) {
    const defLines = JSON.parse(JSON.stringify(DEFAULT_MONTHLY_BUDGET_LINES));
    const { total, byCat } = rollupMonthlyLines(defLines);
    s.budgets.monthlyLines = defLines;
    s.budgets.byTimeframe.monthly = { overall: total, byCategory: byCat };
    s.budgets.monthlyCustomized = false;
  } else if (!Array.isArray(s.budgets.monthlyLines)) {
    s.budgets.monthlyLines = [];
  }

  // [2] Extract & erase any legacy plaintext PIN from settings + T11 v4 defaults
  if (!s.settings) s.settings = { dark: false, currency: "IDR" };
  if (s.settings.pin && String(s.settings.pin).trim()) {
    const legacyPin = String(s.settings.pin).trim();
    if (window.AndroidBridge && window.AndroidBridge.stageLegacyPin) {
      window.AndroidBridge.stageLegacyPin(legacyPin);
    }
    delete s.settings.pin;
  }
  if (typeof s.settings.hideBalance !== "boolean") s.settings.hideBalance = true;
  const validTfs = ["daily", "weekly", "monthly", "three_months", "yearly", "custom"];
  if (!validTfs.includes(s.settings.lastTimeframe)) s.settings.lastTimeframe = "daily";
  if (typeof s.settings.lastCustomTimeframeId !== "string") s.settings.lastCustomTimeframeId = "";
  if (!Array.isArray(s.customTimeframes)) s.customTimeframes = [];
  s.customTimeframes = s.customTimeframes
    .filter(x => x && x.startDate && x.endDate && x.startDate <= x.endDate)
    .slice(0, MAX_CUSTOM_TIMEFRAMES)
    .map((x, idx) => ({
      id: x.id || `ctf_${idx}`,
      name: (x.name || "").trim() || autoNameCustomRange(x.startDate, x.endDate),
      startDate: x.startDate, endDate: x.endDate,
      createdAtEpochMs: Number(x.createdAtEpochMs || 0),
      updatedAtEpochMs: Number(x.updatedAtEpochMs || 0)
    }));

  if (!s.smartDefaults) s.smartDefaults = { lastSubcategoryByCategory: {} };
  if (!s.smartDefaults.lastSubcategoryByCategory) s.smartDefaults.lastSubcategoryByCategory = {};
  if (!s.backupMeta) s.backupMeta = { lastDriveBackupAt: 0, lastLocalBackupAt: 0 };
  if (!Array.isArray(s.recurring)) s.recurring = [];
  if (!Array.isArray(s.debts)) s.debts = [];
  return s;
}

function loadState() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw);
      if ((parsed.schemaVersion || 1) < 4) {
        if (!localStorage.getItem(PRE_V3_SNAPSHOT_KEY)) localStorage.setItem(PRE_V3_SNAPSHOT_KEY, raw);
        if (window.AndroidBridge && window.AndroidBridge.migrateStateJson) {
          state = migrateStateInJs(JSON.parse(window.AndroidBridge.migrateStateJson(raw)));
        } else {
          state = migrateStateInJs(parsed);
        }
        saveState();
      } else {
        state = migrateStateInJs(parsed);
      }
      return;
    }
  } catch (e) {
    console.error("Failed loading state:", e);
  }
  state = createFreshState();
  saveState();
}

function saveState() { localStorage.setItem(STORAGE_KEY, JSON.stringify(state)); }

function toast(msg) {
  if (window.AndroidBridge && window.AndroidBridge.showToast) { window.AndroidBridge.showToast(msg); return; }
  const el = document.getElementById("toast");
  el.textContent = msg; el.classList.add("show");
  clearTimeout(window._toastTimer);
  window._toastTimer = setTimeout(() => el.classList.remove("show"), 2600);
}

function getCat(id) { return state.categories.find(c => c.id === id) || { id: "c_other_e", name: "Lainnya", icon: "📦", color: "#64748B", type: "expense", subcategories: [] }; }
function getPocket(id) { return state.pockets.find(p => p.id === id) || { id: "p_cash", name: "Kantong", icon: "👛", color: "#0B6E4F", initialBalance: 0 }; }

function getPocketBalance(pocketId) {
  const p = state.pockets.find(x => x.id === pocketId);
  if (!p) return 0;
  let bal = Number(p.initialBalance) || 0;
  for (const t of state.transactions) {
    const amt = Number(t.amount) || 0;
    if (t.type === "income" && t.pocketId === pocketId) bal += amt;
    else if (t.type === "expense" && t.pocketId === pocketId) bal -= amt;
    else if (t.type === "transfer") { if (t.pocketId === pocketId) bal -= amt; if (t.toPocketId === pocketId) bal += amt; }
    else if (t.type === "adjustment" && t.pocketId === pocketId) bal += amt;
    else if (t.type === "investment" && t.pocketId === pocketId) bal += (t.invDir === "in" ? amt : -amt);
  }
  return bal;
}

function getTotalBalance() {
  return state.pockets.filter(p => !p.archived).reduce((s, p) => s + getPocketBalance(p.id), 0);
}

/* ==================== R4: MODERN HIDDEN-AMOUNT SHAPE MASK (6 CIRCLES 3+3, ZERO JUMP) ==================== */
function renderHiddenAmountMaskHtml(sizePx = 6) {
  const r = sizePx / 2;
  const g = sizePx;          // 6dp gap between circles
  const step = sizePx + g;   // 12dp pitch
  const wideGap = sizePx * 2;// 12dp gap between 3+3 groups
  const xs = [
    r, r + step, r + step * 2,
    r + step * 2 + sizePx + wideGap,
    r + step * 3 + sizePx + wideGap,
    r + step * 4 + sizePx + wideGap
  ];
  const w = Math.ceil(xs[5] + r);
  const h = sizePx + 2;
  const cy = h / 2;
  const circles = xs.map(x => `<circle cx="${x}" cy="${cy}" r="${r}" fill="currentColor"/>`).join("");
  return `<span class="amt-mask-row" aria-label="Nominal tersembunyi"><span class="amt-mask-prefix">Rp</span><svg class="amt-mask-svg" viewBox="0 0 ${w} ${h}" width="${w}" height="${h}" aria-hidden="true">${circles}</svg></span>`;
}

function formatMaskedAmountHtml(amount, visible, dotSize = 6) {
  return visible ? escapeHtml(formatIdr(amount)) : renderHiddenAmountMaskHtml(dotSize);
}

function renderBalanceVisibilityUI(animate = false) {
  const balEl = document.getElementById("heroBalance");
  const btn = document.getElementById("btnToggleBalance");
  const iconSlot = document.getElementById("eyeIconSlot");
  const pocketsEyeSlot = document.getElementById("pocketsEyeIconSlot");
  const pocketsEyeBtn = document.getElementById("btnTogglePocketsBalance");
  const totalBal = getTotalBalance();

  const applyAll = () => {
    balEl.innerHTML = formatMaskedAmountHtml(totalBal, balanceVisible, 7);
    balEl.classList.toggle("is-neg-val", balanceVisible && totalBal < 0);
    iconSlot.innerHTML = ico(balanceVisible ? "eye" : "eye-off", 20);
    btn.setAttribute("aria-label", balanceVisible ? "Sembunyikan total saldo aktif" : "Tampilkan total saldo aktif");
    if (pocketsEyeSlot) pocketsEyeSlot.innerHTML = ico(balanceVisible ? "eye" : "eye-off", 19);
    if (pocketsEyeBtn) pocketsEyeBtn.setAttribute("aria-label", balanceVisible ? "Sembunyikan saldo kantong" : "Tampilkan saldo kantong");
    balEl.classList.remove("is-fading");

    // Sync wallet balances on Kantong tab with the same shape mask
    const totEl = document.getElementById("pocketsTotalNow");
    if (totEl) {
      totEl.innerHTML = formatMaskedAmountHtml(totalBal, balanceVisible, 6);
      totEl.classList.toggle("is-neg-val", balanceVisible && totalBal < 0);
      totEl.classList.remove("is-fading");
    }
    document.querySelectorAll("[data-pocket-bal]").forEach(el => {
      const val = Number(el.getAttribute("data-pocket-bal") || 0);
      el.innerHTML = formatMaskedAmountHtml(val, balanceVisible, 5.5);
      el.classList.toggle("is-neg", balanceVisible && val < 0);
      el.classList.remove("is-fading");
    });
  };

  if (animate) {
    balEl.classList.add("is-fading");
    const totEl = document.getElementById("pocketsTotalNow");
    if (totEl) totEl.classList.add("is-fading");
    document.querySelectorAll("[data-pocket-bal]").forEach(el => el.classList.add("is-fading"));
    setTimeout(applyAll, 110);
  } else {
    applyAll();
  }
}

function toggleBalanceVisibilityUI(ev) {
  if (ev && ev.stopPropagation) ev.stopPropagation();
  if (window.AndroidBridge && window.AndroidBridge.toggleBalanceVisibility) {
    balanceVisible = !!window.AndroidBridge.toggleBalanceVisibility();
  } else {
    balanceVisible = !balanceVisible;
  }
  state.settings.hideBalance = !balanceVisible;
  saveState();
  renderBalanceVisibilityUI(true);
}

/* ==================== [11] MULTI-TYPE TAP-TO-CYCLE INSIGHT ENGINE ==================== */
function buildInsightsForPeriod(range, txs, prevTxs, budgetLimit) {
  const expenses = txs.filter(t => t.type === "expense");
  const incomes = txs.filter(t => t.type === "income");
  const corrections = txs.filter(t => t.type === "adjustment");
  const totalExp = expenses.reduce((s, t) => s + Number(t.amount || 0), 0);
  const totalInc = incomes.reduce((s, t) => s + Number(t.amount || 0), 0);
  const prevExp = prevTxs.filter(t => t.type === "expense").reduce((s, t) => s + Number(t.amount || 0), 0);
  const net = totalInc - totalExp;

  if (!expenses.length && !incomes.length && !corrections.length) {
    return [{ icon: "✨", title: "Siap Mencatat", body: `Belum ada transaksi pada periode ${range.label}. Ketuk + Catat untuk mulai melacak arus kas Anda.`, tone: "neutral" }];
  }

  const out = [];
  // 1. Top expense
  if (totalExp > 0) {
    const byCat = {};
    expenses.forEach(t => { const c = getCat(t.categoryId).name; byCat[c] = (byCat[c] || 0) + Number(t.amount || 0); });
    const top = Object.entries(byCat).sort((a, b) => b[1] - a[1])[0];
    if (top) out.push({ icon: "🔥", title: "Pengeluaran Terbesar", body: `Kategori ${top[0]} menyumbang ${Math.round((top[1] / totalExp) * 100)}% pengeluaran (${formatIdr(top[1])}).`, tone: "negative" });
  }
  // 2. Surplus / Defisit
  const netSign = signColor(net);
  out.push({
    icon: net >= 0 ? "📈" : "📉",
    title: net >= 0 ? "Surplus Periode Ini" : "Defisit Periode Ini",
    body: `${netSign.arrowSymbol} ${net >= 0 ? "Surplus" : "Defisit"} ${netSign.signPrefix}${formatIdr(Math.abs(net))} (Masuk ${formatIdr(totalInc)} vs Keluar ${formatIdr(totalExp)}).`,
    tone: netSign.tone
  });
  // 3. Savings rate
  if (totalInc > 0) {
    const rate = Math.round((net / totalInc) * 100);
    out.push({
      icon: "🏦", title: "Rasio Tabungan",
      body: rate >= 0 ? `Rasio tabungan Anda ${rate}% dari pemasukan (${formatIdr(net)} tersimpan).` : `Pengeluaran melebihi pemasukan sebesar ${Math.abs(rate)}% pada periode ini.`,
      tone: rate >= 20 ? "positive" : rate < 0 ? "negative" : "neutral"
    });
  }
  // 4. Period-over-period spending delta
  if (prevExp > 0 && totalExp > 0) {
    const tr = spendingTrendMetric(totalExp, prevExp);
    const verb = tr.delta > 0 ? "naik" : tr.delta < 0 ? "turun" : "stabil";
    out.push({
      icon: tr.pres.tone === "positive" ? "🌿" : "⚡",
      title: "Banding Periode Lalu",
      body: `${tr.pres.arrowSymbol} Pengeluaran ${verb} ${tr.label} (${formatIdr(Math.abs(tr.delta))}) dibanding periode sebelumnya.`,
      tone: tr.pres.tone
    });
  }
  // 5. Top income source
  if (totalInc > 0) {
    const byInc = {};
    incomes.forEach(t => { const c = getCat(t.categoryId).name; byInc[c] = (byInc[c] || 0) + Number(t.amount || 0); });
    const topI = Object.entries(byInc).sort((a, b) => b[1] - a[1])[0];
    if (topI) out.push({ icon: "💼", title: "Sumber Pemasukan Utama", body: `${topI[0]} menyumbang +${formatIdr(topI[1])} (${Math.round((topI[1] / totalInc) * 100)}%).`, tone: "positive" });
  }
  // 6. Busiest spending weekday
  const d1 = parseLocalDate(range.startDate), d2 = parseLocalDate(range.endDate);
  const totalDays = Math.max(1, Math.round((d2 - d1) / 86400000) + 1);
  if (totalDays >= 3 && expenses.length >= 3) {
    const byWd = {};
    expenses.forEach(t => { const wd = parseLocalDate(t.date).getDay(); byWd[wd] = (byWd[wd] || 0) + Number(t.amount || 0); });
    const peak = Object.entries(byWd).sort((a, b) => b[1] - a[1])[0];
    if (peak) out.push({ icon: "📅", title: "Hari Paling Boros", body: `Pengeluaran tertinggi terjadi di hari ${WEEKDAY_FULL_ID[Number(peak[0])]} (${formatIdr(peak[1])}).`, tone: "neutral" });
  }
  // 7. Largest unusual tx
  if (expenses.length >= 2) {
    const avg = totalExp / expenses.length;
    const big = [...expenses].sort((a, b) => Number(b.amount) - Number(a.amount))[0];
    if (big && Number(big.amount) >= avg * 1.8 && Number(big.amount) >= 50000) {
      out.push({ icon: "🔎", title: "Transaksi Terbesar", body: `"${big.note || getCat(big.categoryId).name}" sebesar -${formatIdr(big.amount)} jauh di atas rata-rata (${formatIdr(avg)}).`, tone: "negative" });
    }
  }
  // 8. Budget pace forecast
  if (budgetLimit > 0 && totalExp > 0 && totalDays > 1) {
    const today = new Date();
    const clamped = today < d1 ? d1 : (today > d2 ? d2 : today);
    const elapsed = Math.max(1, Math.round((clamped - d1) / 86400000) + 1);
    const pace = totalExp / elapsed;
    if (totalExp > budgetLimit) {
      out.push({ icon: "🚨", title: "Anggaran Terlampaui", body: `Pengeluaran melewati batas anggaran sebesar -${formatIdr(totalExp - budgetLimit)}.`, tone: "negative" });
    } else if (elapsed < totalDays) {
      const proj = Math.round(pace * totalDays);
      if (proj > budgetLimit) {
        const daysLeft = Math.max(1, Math.floor((budgetLimit - totalExp) / pace));
        const exDate = new Date(clamped.getFullYear(), clamped.getMonth(), clamped.getDate() + daysLeft);
        out.push({ icon: "⏳", title: "Prediksi Anggaran", body: `Dengan laju ${formatIdr(pace)}/hari, anggaran berisiko habis pada ${formatWeekdayDate(localDateIso(exDate))}.`, tone: "negative" });
      } else {
        out.push({ icon: "✅", title: "Laju Anggaran Aman", body: `Proyeksi akhir periode ${formatIdr(proj)} masih di bawah batas ${formatIdr(budgetLimit)}.`, tone: "positive" });
      }
    }
  }
  // 9. Pocket balance highlight
  const activePockets = state.pockets.filter(p => !p.archived).map(p => ({ name: p.name, bal: getPocketBalance(p.id) }));
  const negP = activePockets.find(p => p.bal < 0);
  if (negP) out.push({ icon: "👛", title: "Cek Saldo Kantong", body: `Kantong ${negP.name} bersaldo negatif (${formatIdr(negP.bal)}). Gunakan Edit Saldo di tab Kantong.`, tone: "negative" });
  // 10. Corrections event
  if (corrections.length) {
    const netC = corrections.reduce((s, t) => s + Number(t.amount || 0), 0);
    const cs = signColor(netC);
    out.push({ icon: "⚖️", title: "Aktivitas Koreksi Saldo", body: `Terdapat ${corrections.length} koreksi saldo (${cs.signPrefix}${formatIdr(Math.abs(netC))}); dikecualikan dari statistik belanja.`, tone: "neutral" });
  }
  return out;
}

function renderActiveInsightCard() {
  const el = document.getElementById("insightContainer");
  if (!activeInsights.length) { el.innerHTML = ""; return; }
  const idx = activeInsightIndex % activeInsights.length;
  const item = activeInsights[idx];
  el.innerHTML = `
    <div class="insight-card tone-${item.tone}" onclick="cycleInsight()" role="button" aria-label="Ketuk untuk melihat insight berikutnya">
      <div class="insight-ico">${ico(item.icon, 18, "sparkles")}</div>
      <div class="insight-body-wrap">
        <div class="insight-top">
          <span class="insight-title">${escapeHtml(item.title)}</span>
          <span class="insight-pager-badge">${idx + 1}/${activeInsights.length} • Tap</span>
        </div>
        <div class="insight-text">${escapeHtml(item.body)}</div>
      </div>
    </div>`;
}

function cycleInsight() {
  if (activeInsights.length <= 1) return;
  activeInsightIndex = (activeInsightIndex + 1) % activeInsights.length;
  renderActiveInsightCard();
}

/* ==================== MAIN RENDER PIPELINE ==================== */
function renderAll() {
  const pair = resolveRangePair(currentPeriod, periodStepOffset);
  const range = pair.current, prevRange = pair.previous;

  document.getElementById("headerPeriodLabel").textContent = formatFullIndonesianDate(nativeTodayIso || localDateIso());
  document.getElementById("periodNavLabel").textContent = range.label;
  document.querySelectorAll("#periodBar .chip").forEach(b => b.classList.toggle("active", b.dataset.period === currentPeriod));
  renderCustomRangeBar();
  document.getElementById("timeframeShell").classList.toggle("hidden", currentTab === "pockets" || currentTab === "settings");
  document.getElementById("periodNav").style.display = currentPeriod === "custom" ? "none" : "flex";
  document.getElementById("btnResetToday").style.display = (!range.isCurrentPeriod && currentPeriod !== "custom") ? "inline-block" : "none";

  renderDashboard(range, prevRange);
  renderTransactions(range);
  renderFullCharts(range);
  renderPockets();
  renderSettings();
}

function updateTopCatHeader(animate = false) {
  const titleEl = document.getElementById("topCatTitle");
  const totalEl = document.getElementById("topCatPeriodTotal");
  const tabExp = document.getElementById("topCatTabExp");
  const tabInc = document.getElementById("topCatTabInc");
  const dot0 = document.getElementById("topCatDot0");
  const dot1 = document.getElementById("topCatDot1");
  if (!titleEl || !totalEl) return;

  const apply = () => {
    const isInc = topCatActivePage === 1;
    titleEl.textContent = isInc ? "Top 5 Pemasukan" : "Top 5 Pengeluaran";
    totalEl.textContent = formatIdr(isInc ? topCatPeriodTotals.income : topCatPeriodTotals.expense);
    if (tabExp) tabExp.classList.toggle("active", !isInc);
    if (tabInc) tabInc.classList.toggle("active", isInc);
    if (dot0) dot0.classList.toggle("active", !isInc);
    if (dot1) dot1.classList.toggle("active", isInc);
    titleEl.classList.remove("is-fading");
    totalEl.classList.remove("is-fading");
  };

  if (animate) {
    titleEl.classList.add("is-fading");
    totalEl.classList.add("is-fading");
    setTimeout(apply, 100);
  } else {
    apply();
  }
}

function goToTopCatPage(pageIdx) {
  const clamped = pageIdx === 1 ? 1 : 0;
  const changed = topCatActivePage !== clamped;
  topCatActivePage = clamped;
  updateTopCatHeader(changed);
  const track = document.getElementById("topCatPagerTrack");
  if (track && track.clientWidth > 0) {
    track.scrollTo({ left: clamped * track.clientWidth, behavior: "smooth" });
  }
}

function openDonutOtherSheet(groupedItems, variantTitle, total) {
  const titleEl = document.getElementById("donutOtherTitle");
  const listEl = document.getElementById("donutOtherList");
  if (!titleEl || !listEl) return;
  titleEl.textContent = `Lainnya — ${variantTitle}`;
  if (!groupedItems || !groupedItems.length) {
    listEl.innerHTML = `<div class="empty-state">Tidak ada kategori di bawah 4%.</div>`;
  } else {
    listEl.innerHTML = groupedItems.map(item => {
      const pctStr = total > 0 ? ((item.val / total) * 100).toFixed(1).replace(".", ",") : "0";
      return `<button type="button" class="set-row" onclick="inspectGroupedDonutCategory('${escapeHtml(item.key)}','${escapeHtml(item.label)}')">
        <div class="set-row-left">
          <div class="ico-chip sm">${ico(item.icon, 17, "tag", item.key)}</div>
          <div class="set-row-text">
            <h4>${escapeHtml(item.label)}</h4>
            <p>${pctStr}% dari total</p>
          </div>
        </div>
        <span class="tx-amt">${formatIdr(item.val)}</span>
      </button>`;
    }).join("");
  }
  window.SheetStack.open("donutOtherModal");
}

function inspectGroupedDonutCategory(catId, catName) {
  window.SheetStack.close("donutOtherModal");
  const searchEl = document.getElementById("txSearch");
  if (searchEl) searchEl.value = catName;
  switchTab("transactions");
  renderTransactions(resolveRangePair(currentPeriod, periodStepOffset).current);
  toast(`Menampilkan transaksi: ${catName}`);
}

function buildChartCtx() {
  return { getCat, formatIdr, formatCompact, formatWeekdayDate, signColor, escapeHtml, toast, openDonutOtherSheet };
}

function getEffectiveBudgetFor(tfKey) {
  const explicit = state.budgets.byTimeframe[tfKey] || { overall: 0, byCategory: {} };
  const monthlyTotal = Number(state.budgets.byTimeframe.monthly?.overall || 0);
  if (Number(explicit.overall || 0) > 0 || Object.keys(explicit.byCategory || {}).length > 0 || monthlyTotal <= 0) {
    return { overall: Number(explicit.overall || 0), byCategory: explicit.byCategory || {}, isSuggested: false };
  }
  const derived = deriveBudgetSuggestions(monthlyTotal);
  return { overall: derived[tfKey] || 0, byCategory: {}, isSuggested: tfKey !== "monthly" };
}

function animateCounter(el, targetVal) {
  const prev = Number(el.dataset.lastVal || 0);
  el.dataset.lastVal = String(targetVal);
  if (prev === targetVal || Math.abs(targetVal - prev) === 0) { el.textContent = formatIdr(targetVal); return; }
  const start = performance.now(), dur = 260;
  const step = (now) => {
    const t = Math.min(1, (now - start) / dur);
    const eased = 1 - Math.pow(1 - t, 3);
    el.textContent = formatIdr(Math.round(prev + (targetVal - prev) * eased));
    if (t < 1) requestAnimationFrame(step);
  };
  requestAnimationFrame(step);
}

function renderDashboard(range, prevRange) {
  const txs = getTransactionsInRange(range);
  const prevTxs = getTransactionsInRange(prevRange);

  const inc = txs.filter(t => t.type === "income").reduce((s, t) => s + Number(t.amount || 0), 0);
  const exp = txs.filter(t => t.type === "expense").reduce((s, t) => s + Number(t.amount || 0), 0);
  const prevInc = prevTxs.filter(t => t.type === "income").reduce((s, t) => s + Number(t.amount || 0), 0);
  const prevExp = prevTxs.filter(t => t.type === "expense").reduce((s, t) => s + Number(t.amount || 0), 0);
  const net = inc - exp;

  // [1] Balance hidden by default + [3] Global sign-colored surplus/deficit pill
  renderBalanceVisibilityUI(false);
  const netSign = signColor(net);
  const surEl = document.getElementById("heroSurplus");
  surEl.className = `pill ${netSign.heroPillCls}`;
  surEl.textContent = `${netSign.arrowSymbol} ${net >= 0 ? "Surplus" : "Defisit"} ${netSign.signPrefix}${formatIdr(Math.abs(net))}`;

  const expTr = spendingTrendMetric(exp, prevExp);
  const incTr = incomeTrendMetric(inc, prevInc);
  const heroTr = document.getElementById("heroTrend");
  heroTr.className = `pill ${expTr.pres.heroPillCls}`;
  heroTr.textContent = prevExp === 0
    ? (exp === 0 ? "• Belum ada belanja" : "• Periode aktif")
    : `${expTr.pres.arrowSymbol} ${expTr.delta > 0 ? "Belanja " : "Hemat "}${expTr.label}`;

  // [12] Summary Cards + [3] Sign-colored trend chips
  animateCounter(document.getElementById("statIncome"), inc);
  document.getElementById("statIncomePrev").textContent = `Lalu: ${formatIdr(prevInc)}`;
  const incPill = document.getElementById("incTrend");
  incPill.className = `pill ${incTr.pres.pillCls}`;
  incPill.textContent = `${incTr.pres.arrowSymbol} ${incTr.label}`;

  animateCounter(document.getElementById("statExpense"), exp);
  document.getElementById("statExpensePrev").textContent = `Lalu: ${formatIdr(prevExp)}`;
  const expPill = document.getElementById("expTrend");
  expPill.className = `pill ${expTr.pres.pillCls}`;
  expPill.textContent = `${expTr.pres.arrowSymbol} ${expTr.label}`;

  // T8: Budget UI, progress, alerts, and entry points visible ONLY when timeframe === "monthly"
  const showBudget = currentPeriod === "monthly";
  const budgetCard = document.getElementById("dashBudgetCard");
  if (budgetCard) budgetCard.style.display = showBudget ? "block" : "none";
  const effBudget = showBudget ? getEffectiveBudgetFor("monthly") : { overall: 0, byCategory: {}, isSuggested: false };
  const tfLabel = "Bulanan";
  if (showBudget) {
    document.getElementById("dashBudgetHeading").textContent = "Status Anggaran (Bulanan)";
  }

  const byCat = {};
  txs.filter(t => t.type === "expense").forEach(t => {
    const cid = t.categoryId || "c_other_e";
    byCat[cid] = (byCat[cid] || 0) + Number(t.amount || 0);
  });

  // Alerts (T8: budget alerts only in Monthly)
  const alertsEl = document.getElementById("alertsContainer");
  alertsEl.innerHTML = "";
  const overallLimit = showBudget ? effBudget.overall : 0;
  if (showBudget && overallLimit > 0) {
    const pct = Math.round((exp / overallLimit) * 100);
    if (exp > overallLimit) {
      alertsEl.innerHTML += `<div class="alert-banner">Anggaran Bulanan terlampaui (${pct}%)! Melebihi -${formatIdr(exp - overallLimit)}.</div>`;
    } else if (pct >= 80) {
      alertsEl.innerHTML += `<div class="alert-banner warn">Pemakaian anggaran Bulanan mencapai ${pct}% (Sisa +${formatIdr(overallLimit - exp)}).</div>`;
    }
  }

  // [11] Multi-type Tap-to-Cycle Insights (budget forecast passed as 0 outside Monthly per T8)
  activeInsights = buildInsightsForPeriod(range, txs, prevTxs, showBudget ? overallLimit : 0);
  if (activeInsightIndex >= activeInsights.length) activeInsightIndex = 0;
  renderActiveInsightCard();

  // Dashboard Chart
  renderChartInto(document.getElementById("dashChartBox"), dashChartType, txs, range);

  // Budget Ring + Bars colored by [3] (rendered only when Monthly)
  const ringEl = document.getElementById("dashBudgetRing");
  if (showBudget && overallLimit > 0) {
    const rem = overallLimit - exp;
    const remSign = signColor(rem);
    const pctRaw = Math.round((exp / overallLimit) * 100);
    const pctClip = Math.min(100, pctRaw);
    const barCol = exp > overallLimit ? "var(--sign-neg)" : pctRaw >= 80 ? "var(--warn)" : "var(--sign-pos)";
    const r = 30, C = 2 * Math.PI * r, dashLen = (pctClip / 100) * C;
    const remText = rem >= 0 ? `${remSign.arrowSymbol} Sisa +${formatIdr(rem)}` : `${remSign.arrowSymbol} Lebih -${formatIdr(Math.abs(rem))}`;
    ringEl.innerHTML = `
      <div class="budget-hero-row">
        <div class="budget-ring-wrap">
          <svg viewBox="0 0 74 74" width="74" height="74">
            <circle cx="37" cy="37" r="${r}" fill="none" stroke="var(--surface-3)" stroke-width="8" />
            <circle cx="37" cy="37" r="${r}" fill="none" stroke="${barCol}" stroke-width="8" stroke-linecap="round"
              stroke-dasharray="${dashLen} ${C}" transform="rotate(-90 37 37)" />
          </svg>
          <div class="budget-ring-label" style="color:${barCol}">${pctRaw}%</div>
        </div>
        <div class="budget-hero-info">
          <div class="budget-hero-title">Total Anggaran ${tfLabel}</div>
          <div class="budget-hero-amt">${formatIdr(exp)} / ${formatIdr(overallLimit)}</div>
          <div class="budget-hero-rem" style="color:${remSign.textVar}">${remText}</div>
        </div>
      </div>`;
  } else {
    ringEl.innerHTML = "";
  }

  const catLimits = Object.entries(effBudget.byCategory || {}).filter(([, lim]) => Number(lim) > 0);
  const bList = document.getElementById("dashBudgetList");
  if (catLimits.length) {
    bList.innerHTML = catLimits.map(([cid, lim]) => {
      const c = getCat(cid), used = byCat[cid] || 0, limit = Number(lim), rem = limit - used;
      const remSign = signColor(rem);
      const rawPct = Math.round((used / limit) * 100), clipPct = Math.min(100, rawPct);
      const col = used > limit ? "var(--sign-neg)" : rawPct >= 80 ? "var(--warn)" : "var(--sign-pos)";
      const remLbl = rem >= 0 ? `Sisa +${formatIdr(rem)}` : `Lebih -${formatIdr(Math.abs(rem))}`;
      return `<div class="budget-item">
        <div class="budget-row"><span style="display:inline-flex;align-items:center;gap:6px;">${ico(c.icon, 15, "tag", c.id)} ${escapeHtml(c.name)}</span><span style="color:${col}">${rawPct}%</span></div>
        <div class="progress-track"><div class="progress-fill" style="width:${clipPct}%;background:${col}"></div></div>
        <div class="budget-row-sub"><span>${formatIdr(used)} / ${formatIdr(limit)}</span><span style="color:${remSign.textVar}">${remLbl}</span></div>
      </div>`;
    }).join("");
  } else if (overallLimit <= 0) {
    bList.innerHTML = `<div class="empty-state" style="padding:14px 8px;">Anggaran <b>${tfLabel}</b> belum diatur.</div>`;
  } else {
    bList.innerHTML = "";
  }

  // R6 + R7: Top 5 Pengeluaran <-> Top 5 Pemasukan 2-Page Swipeable Card with Top-Right Period Total
  const byIncCat = {};
  txs.filter(t => t.type === "income").forEach(t => {
    const cid = t.categoryId || "c_other_i";
    byIncCat[cid] = (byIncCat[cid] || 0) + Number(t.amount || 0);
  });
  topCatPeriodTotals = { expense: exp, income: inc };

  const renderTopCatRows = (mapObj, totalVal, kind) => {
    const isInc = kind === "income";
    const rows = Object.entries(mapObj).filter(([, a]) => a > 0).sort((a, b) => b[1] - a[1]).slice(0, 5);
    if (!rows.length) {
      return `<div class="empty-state" style="padding:16px 8px;">${isInc ? "Belum ada pemasukan pada periode ini." : "Belum ada pengeluaran pada periode ini."}</div>`;
    }
    const signStr = isInc ? "+" : "-";
    const amtCol = isInc ? "var(--tx-income)" : "var(--tx-expense)";
    const palette = isInc
      ? ["var(--tx-income)", "var(--tx-transfer)", "var(--tx-investment)", "var(--tx-adjustment)", "var(--primary)"]
      : window.DompetKuCharts.CHART_PALETTE;
    return rows.map(([cid, amt], idx) => {
      const c = getCat(cid), pct = totalVal > 0 ? Math.round((amt / totalVal) * 100) : 0;
      const barCol = palette[idx % palette.length];
      return `<div class="top-cat-row" role="button" tabindex="0" onclick="inspectGroupedDonutCategory('${escapeHtml(cid)}','${escapeHtml(c.name)}')">
        <div class="top-cat-head">
          <span style="display:inline-flex;align-items:center;gap:6px;min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${ico(c.icon, 15, "tag", c.id)} ${escapeHtml(c.name)} <small style="color:var(--text-muted);font-weight:600;">(${pct}%)</small></span>
          <span style="color:${amtCol};white-space:nowrap;">${signStr}${formatIdr(amt)}</span>
        </div>
        <div class="progress-track"><div class="progress-fill" style="width:${pct}%;background:${barCol}"></div></div>
      </div>`;
    }).join("");
  };

  document.getElementById("top5ExpenseList").innerHTML = renderTopCatRows(byCat, exp, "expense");
  document.getElementById("top5IncomeList").innerHTML = renderTopCatRows(byIncCat, inc, "income");
  updateTopCatHeader(false);

  // Recent Grouped Transactions
  document.getElementById("recentTxList").innerHTML = renderGroupedTransactionsHtml(txs.slice(0, 8), range.label);
}

/* ==================== [10] GROUPED TRANSACTION LIST (HANGING-INDENT WEEKDAY HEADERS) ==================== */
function renderTxRow(t) {
  const p = getPocket(t.pocketId);
  let ico = "💸", bg = "var(--surface-2)", title = t.note || "Transaksi", sign = "", amtColor = "var(--text)";
  if (t.type === "expense") {
    const c = getCat(t.categoryId); ico = c.icon; bg = "var(--tx-expense-bg)"; title = t.note || c.name; sign = "-"; amtColor = "var(--tx-expense)";
  } else if (t.type === "income") {
    const c = getCat(t.categoryId); ico = c.icon; bg = "var(--tx-income-bg)"; title = t.note || c.name; sign = "+"; amtColor = "var(--tx-income)";
  } else if (t.type === "transfer") {
    const p2 = getPocket(t.toPocketId); ico = "🔄"; bg = "var(--tx-transfer-bg)"; title = t.note || `Transfer: ${p.name} → ${p2.name}`; amtColor = "var(--tx-transfer)";
  } else if (t.type === "investment") {
    ico = "📈"; bg = "var(--tx-investment-bg)"; title = t.note || "Investasi"; sign = t.invDir === "in" ? "+" : "-"; amtColor = "var(--tx-investment)";
  } else {
    // [6] Koreksi Saldo: GREY icon badge + [3] sign-colored delta
    const corrSign = signColor(t.amount);
    ico = "⚖️"; bg = "var(--tx-adjustment-bg)"; title = t.note || "Koreksi Saldo"; sign = corrSign.signPrefix; amtColor = corrSign.textVar;
  }
  const tagsHtml = (t.tags || []).map(tag => `<span class="tag-chip">${escapeHtml(tag)}</span>`).join("");
  const subParts = [t.time || "12:00", p.name, t.subcat].filter(Boolean);
  return `<div class="tx-item" onclick="openTxModal('${t.id}')">
    <div class="tx-ico" style="background:${bg};color:${amtColor};">${window.DompetKuIcons.render(ico, 19, "", "tag", t.categoryId)}</div>
    <div class="tx-info">
      <div class="tx-title">${escapeHtml(title)}${tagsHtml}</div>
      <div class="tx-sub">${escapeHtml(subParts.join(" • "))}</div>
    </div>
    <div class="tx-amt" style="color:${amtColor};">${sign}${formatIdr(Math.abs(t.amount))}</div>
  </div>`;
}

function renderGroupedTransactionsHtml(txList, emptyPeriodLabel) {
  if (!txList.length) {
    return `<div class="empty-state"><span class="empty-ico" style="display:inline-flex;color:var(--text-muted);">${ico("receipt", 28)}</span><br/>Tidak ada transaksi pada periode <b>${escapeHtml(emptyPeriodLabel)}</b>.</div>`;
  }
  const groups = {};
  const dates = [];
  txList.forEach(t => {
    const d = t.date || localDateIso();
    if (!groups[d]) { groups[d] = []; dates.push(d); }
    groups[d].push(t);
  });
  dates.sort((a, b) => b.localeCompare(a));

  return dates.map(dateIso => {
    const items = groups[dateIso];
    const inc = items.filter(t => t.type === "income").reduce((s, t) => s + Number(t.amount || 0), 0);
    const exp = items.filter(t => t.type === "expense").reduce((s, t) => s + Number(t.amount || 0), 0);
    const net = inc - exp;
    const ns = signColor(net);
    const netHtml = (inc > 0 || exp > 0)
      ? `<span style="color:${ns.textVar};">${ns.arrowSymbol} ${ns.signPrefix}${formatIdr(Math.abs(net))}</span>`
      : `<span style="color:var(--text-muted);">Non-belanja</span>`;
    return `<div class="tx-date-group">
      <div class="tx-date-header">
        <span>${escapeHtml(formatWeekdayDate(dateIso))}</span>
        ${netHtml}
      </div>
      <div class="tx-group-rows">${items.map(renderTxRow).join("")}</div>
    </div>`;
  }).join("");
}

function renderTransactions(range) {
  const q = (document.getElementById("txSearch").value || "").toLowerCase();
  const tf = document.getElementById("txTypeFilter").value;
  const list = getTransactionsInRange(range).filter(t => {
    if (tf !== "all" && t.type !== tf) return false;
    if (!q) return true;
    return `${t.note || ""} ${getCat(t.categoryId).name} ${t.subcat || ""} ${(t.tags || []).join(" ")}`.toLowerCase().includes(q);
  });
  document.getElementById("txCountLabel").textContent = `${list.length} item`;
  document.getElementById("allTxList").innerHTML = renderGroupedTransactionsHtml(list, range.label);

  document.getElementById("recurringList").innerHTML = state.recurring.length
    ? state.recurring.map(r => `<div class="tx-item" style="cursor:default;">
        <div class="tx-ico" style="background:var(--warn-bg);color:var(--warn);">${ico("rotate-ccw", 18)}</div>
        <div class="tx-info"><div class="tx-title">${escapeHtml(r.title)}</div><div class="tx-sub">Tiap tgl ${r.day} • ${escapeHtml(getPocket(r.pocketId).name)}</div></div>
        <div style="text-align:right;"><div class="tx-amt">${formatIdr(r.amount)}</div><button type="button" class="chip" style="padding:3px 9px;font-size:10px;margin-top:4px;" onclick="payRecurring('${r.id}')">Catat</button></div>
      </div>`).join("")
    : `<div class="empty-state" style="padding:14px;">Belum ada tagihan berulang.</div>`;

  document.getElementById("debtList").innerHTML = state.debts.length
    ? state.debts.map(d => `<div class="tx-item" style="cursor:default;">
        <div class="tx-ico" style="background:${d.type === "receivable" ? "var(--tx-income-bg)" : "var(--tx-expense-bg)"};color:${d.type === "receivable" ? "var(--tx-income)" : "var(--tx-expense)"};">${ico(d.type === "receivable" ? "handshake" : "receipt", 18)}</div>
        <div class="tx-info"><div class="tx-title">${d.type === "receivable" ? "Piutang" : "Utang"}: ${escapeHtml(d.person)} ${d.paid ? '<span class="tag-chip">LUNAS</span>' : ""}</div><div class="tx-sub">${escapeHtml(d.note || "-")}</div></div>
        <div style="text-align:right;"><div class="tx-amt" style="color:${d.type === "receivable" ? "var(--tx-income)" : "var(--tx-expense)"};">${formatIdr(d.amount)}</div>${!d.paid ? `<button type="button" class="chip" style="padding:3px 9px;font-size:10px;margin-top:4px;" onclick="settleDebt('${d.id}')">Lunasi</button>` : ""}</div>
      </div>`).join("")
    : `<div class="empty-state" style="padding:14px;">Tidak ada catatan utang/piutang.</div>`;
}

function renderChartInto(el, type, txs, range) {
  const ctx = buildChartCtx();
  const activePockets = state.pockets.filter(p => !p.archived);
  if (type === "donut") window.DompetKuCharts.drawDonut(el, txs, range, ctx);
  else if (type === "bar") window.DompetKuCharts.drawBar(el, txs, range, ctx);
  else if (type === "line") window.DompetKuCharts.drawLine(el, txs, range, ctx);
  else if (type === "candle") window.DompetKuCharts.drawCandle(el, state.transactions, activePockets, range, ctx);
  else if (type === "heatmap") window.DompetKuCharts.drawHeatmap(el, state.transactions, range, ctx);
}

function renderFullCharts(range) {
  const txs = getTransactionsInRange(range);
  renderChartInto(document.getElementById("chartDonutFull"), "donut", txs, range);
  renderChartInto(document.getElementById("chartBarFull"), "bar", txs, range);
  renderChartInto(document.getElementById("chartLineFull"), "line", txs, range);
  renderChartInto(document.getElementById("chartCandleFull"), "candle", txs, range);
  renderChartInto(document.getElementById("chartHeatmapFull"), "heatmap", txs, range);
}

/* ==================== [6] KANTONG TAB (POINT-IN-TIME + EDIT POCKET + EDIT BALANCE) ==================== */
function renderPockets() {
  const sorted = [...state.pockets].sort((a, b) => (a.sortOrder || 0) - (b.sortOrder || 0));
  const active = sorted.filter(p => !p.archived);
  const archived = sorted.filter(p => p.archived);

  const totEl = document.getElementById("pocketsTotalNow");
  const totBal = getTotalBalance();
  totEl.innerHTML = formatMaskedAmountHtml(totBal, balanceVisible, 6);
  totEl.classList.toggle("is-neg-val", balanceVisible && totBal < 0);
  const pocketsEyeSlot = document.getElementById("pocketsEyeIconSlot");
  if (pocketsEyeSlot) pocketsEyeSlot.innerHTML = ico(balanceVisible ? "eye" : "eye-off", 19);

  document.getElementById("pocketGrid").innerHTML = active.map(p => {
    const bal = getPocketBalance(p.id);
    return `<div class="pocket-card">
      ${p.shared ? '<span class="p-badge">Shared</span>' : ""}
      <div class="p-ico">${ico(p.icon, 19, "wallet")}</div>
      <div class="p-name">${escapeHtml(p.name)}</div>
      <div class="p-bal amt-maskable ${balanceVisible && bal < 0 ? "is-neg" : ""}" data-pocket-bal="${bal}">${formatMaskedAmountHtml(bal, balanceVisible, 5.5)}</div>
      <div class="pocket-actions">
        <button type="button" class="pocket-act-btn" onclick="openEditBalanceModal('${p.id}')">${ico("sliders-horizontal", 13)} Saldo</button>
        <button type="button" class="pocket-act-btn" onclick="openPocketModal('${p.id}')">${ico("edit-2", 13)} Edit</button>
      </div>
    </div>`;
  }).join("");

  document.getElementById("archivedPocketsCard").style.display = archived.length ? "block" : "none";
  document.getElementById("archivedPocketList").innerHTML = archived.map(p => {
    const bal = getPocketBalance(p.id);
    return `<div class="tx-item" onclick="openPocketModal('${p.id}')">
      <div class="tx-ico" style="background:var(--surface-2);color:var(--text-muted);">${ico(p.icon, 18, "wallet")}</div>
      <div class="tx-info"><div class="tx-title">${escapeHtml(p.name)}</div><div class="tx-sub">Diarsipkan • Ketuk untuk aktifkan</div></div>
      <div class="tx-amt amt-maskable" data-pocket-bal="${bal}">${formatMaskedAmountHtml(bal, balanceVisible, 5)}</div>
    </div>`;
  }).join("");
}

function openEditBalanceModal(pocketId) {
  editingBalancePocketId = pocketId;
  const p = getPocket(pocketId);
  const curBal = getPocketBalance(pocketId);
  document.getElementById("ebTitle").textContent = `Edit Saldo — ${p.name}`;
  const ebIn = document.getElementById("ebNewBalance");
  ebIn.value = formatNumberId(curBal);
  syncSignedFieldVisual(ebIn, "btnEbSignToggle");
  document.getElementById("ebNote").value = "";
  updateEditBalancePreview();
  window.SheetStack.open("editBalanceModal");
  setTimeout(() => ebIn.focus(), 160);
}

function updateEditBalancePreview() {
  if (!editingBalancePocketId) return;
  const ebIn = document.getElementById("ebNewBalance");
  syncSignedFieldVisual(ebIn, "btnEbSignToggle");
  const curBal = getPocketBalance(editingBalancePocketId);
  const newBal = parseRawAmount(ebIn.value, true);
  const delta = newBal - curBal;
  const ds = signColor(delta);
  const btn = document.getElementById("btnConfirmEditBalance");
  btn.disabled = (delta === 0);
  document.getElementById("ebPreviewBox").innerHTML =
    `Saldo saat ini: <b>${formatIdr(curBal)}</b><br/>` +
    `Saldo baru: <b>${formatIdr(newBal)}</b><br/>` +
    `Selisih (Koreksi Saldo): <b style="color:${ds.textVar};">${ds.arrowSymbol} ${ds.signPrefix}${formatIdr(Math.abs(delta))}</b>` +
    (delta === 0 ? `<br/><small style="color:var(--text-muted);">Tidak ada selisih (Rp 0) — tidak ada transaksi baru.</small>` : "");
}

function confirmEditPocketBalance() {
  if (!editingBalancePocketId) return;
  const p = getPocket(editingBalancePocketId);
  const curBal = getPocketBalance(editingBalancePocketId);
  const newBal = parseRawAmount(document.getElementById("ebNewBalance").value, true);
  const delta = newBal - curBal;
  if (delta === 0) { closeSingleModal("editBalanceModal"); return; }

  const userNote = document.getElementById("ebNote").value.trim();
  const autoNote = `Koreksi saldo: ${formatIdr(curBal)} → ${formatIdr(newBal)}` + (userNote ? ` (${userNote})` : "");
  const now = new Date();
  const corrTx = {
    id: `tx_adj_${now.getTime()}_${Math.random().toString(36).slice(2, 5)}`,
    type: "adjustment",
    amount: delta,
    invDir: null,
    pocketId: p.id,
    toPocketId: null,
    categoryId: null,
    date: localDateIso(now),
    time: localTimeHm(now),
    timestampEpochMs: now.getTime(),
    subcat: p.name,
    note: autoNote,
    tags: ["#koreksi-saldo"]
  };

  // Atomic commit: insert Koreksi Saldo without mutating initialBalance; verify invariant
  state.transactions.unshift(corrTx);
  saveState();
  closeSingleModal("editBalanceModal");
  window.DompetKuCharts.invalidateCache();
  renderAll();
  toast(`Koreksi saldo ${p.name} tersimpan ✓`);
}

function renderIconPickerGrid(gridId, keys, selectedKey, hiddenInputId) {
  const grid = document.getElementById(gridId);
  if (!grid) return;
  const resolved = window.DompetKuIcons.resolveKey(selectedKey, keys[0]);
  document.getElementById(hiddenInputId).value = resolved;
  grid.innerHTML = keys.map(k =>
    `<button type="button" class="icon-pick-btn ${k === resolved ? "active" : ""}" aria-label="${k}" onclick="pickModernIcon('${gridId}','${hiddenInputId}','${k}')">${ico(k, 20)}</button>`
  ).join("");
}

function pickModernIcon(gridId, hiddenInputId, key) {
  document.getElementById(hiddenInputId).value = key;
  document.querySelectorAll(`#${gridId} .icon-pick-btn`).forEach(b => b.classList.toggle("active", b.getAttribute("aria-label") === key));
}

function openPocketModal(id = null) {
  editingPocketId = id;
  if (id) {
    const p = getPocket(id);
    document.getElementById("pocketModalHeading").textContent = "Edit Kantong";
    document.getElementById("pName").value = p.name;
    document.getElementById("pColor").value = p.color || "#4B5563";
    renderIconPickerGrid("pocketIconPickerGrid", window.DompetKuIcons.POCKET_PICKER_KEYS, p.icon, "pIcon");
    document.getElementById("pInit").value = formatNumberId(p.initialBalance);
    document.getElementById("pShared").checked = !!p.shared;
    document.getElementById("pInitGroup").style.display = "none";
    document.getElementById("pOrderRow").style.display = "flex";
    const btn = document.getElementById("btnDeletePocket");
    btn.style.display = "block";
    btn.textContent = p.archived ? "Aktifkan" : "Arsip / Hapus";
  } else {
    document.getElementById("pocketModalHeading").textContent = "Kantong Baru";
    document.getElementById("pName").value = "";
    document.getElementById("pColor").value = "#4B5563";
    renderIconPickerGrid("pocketIconPickerGrid", window.DompetKuIcons.POCKET_PICKER_KEYS, "wallet", "pIcon");
    document.getElementById("pInit").value = "0";
    syncSignedFieldVisual(document.getElementById("pInit"), "btnPInitSignToggle");
    document.getElementById("pShared").checked = false;
    document.getElementById("pInitGroup").style.display = "block";
    document.getElementById("pOrderRow").style.display = "none";
    document.getElementById("btnDeletePocket").style.display = "none";
  }
  window.SheetStack.open("pocketModal");
}

function savePocket() {
  const name = document.getElementById("pName").value.trim();
  if (!name) return toast("Nama kantong wajib diisi");
  if (editingPocketId) {
    const p = state.pockets.find(x => x.id === editingPocketId);
    if (p) {
      p.name = name;
      p.icon = document.getElementById("pIcon").value.trim() || "wallet";
      p.color = document.getElementById("pColor").value || "#4B5563";
      p.shared = document.getElementById("pShared").checked;
    }
  } else {
    const maxOrd = state.pockets.reduce((m, p) => Math.max(m, p.sortOrder || 0), 0);
    state.pockets.push({
      id: `p_${Date.now()}`, name,
      icon: document.getElementById("pIcon").value.trim() || "wallet",
      color: document.getElementById("pColor").value || "#4B5563",
      initialBalance: parseRawAmount(document.getElementById("pInit").value, true),
      sortOrder: maxOrd + 1, shared: document.getElementById("pShared").checked, archived: false
    });
  }
  saveState(); closeSingleModal("pocketModal"); renderAll(); toast("Kantong disimpan ✓");
}

function moveEditingPocket(dir) {
  if (!editingPocketId) return;
  const list = [...state.pockets].sort((a, b) => (a.sortOrder || 0) - (b.sortOrder || 0));
  const i = list.findIndex(p => p.id === editingPocketId), j = i + dir;
  if (i < 0 || j < 0 || j >= list.length) return;
  const tmp = list[i].sortOrder; list[i].sortOrder = list[j].sortOrder; list[j].sortOrder = tmp;
  saveState(); renderPockets(); toast("Urutan kantong diperbarui");
}

function deleteOrArchiveEditingPocket() {
  if (!editingPocketId) return;
  const p = state.pockets.find(x => x.id === editingPocketId);
  if (!p) return;
  if (p.archived) {
    p.archived = false; saveState(); closeSingleModal("pocketModal"); renderAll(); toast("Kantong diaktifkan kembali"); return;
  }
  if (state.pockets.filter(x => !x.archived).length <= 1) return toast("Minimal harus ada 1 kantong aktif");
  const refCount = state.transactions.filter(t => t.pocketId === p.id || t.toPocketId === p.id).length;
  if (refCount > 0) {
    window.AppSheet.confirm({
      title: "Arsipkan Kantong",
      message: `Kantong "${p.name}" dipakai oleh ${refCount} transaksi. Arsipkan agar riwayat transaksi dan rekonsiliasi saldo tetap utuh?`,
      confirmLabel: "Arsipkan",
      danger: false,
      onConfirm: () => {
        p.archived = true; saveState(); closeSingleModal("pocketModal"); renderAll(); toast(`Kantong "${p.name}" diarsipkan`);
      }
    });
  } else {
    window.AppSheet.confirm({
      title: "Hapus Kantong",
      message: `Hapus kantong "${p.name}" secara permanen?`,
      confirmLabel: "Hapus",
      danger: true,
      onConfirm: () => {
        state.pockets = state.pockets.filter(x => x.id !== p.id); saveState(); closeSingleModal("pocketModal"); renderAll(); toast(`Kantong "${p.name}" dihapus`);
      }
    });
  }
}

/* ==================== [7] REMINDER SCHEDULER + LIVE COUNTDOWN ==================== */
function loadActiveReminders() {
  if (window.AndroidBridge && window.AndroidBridge.getActiveRemindersJson) {
    try { activeReminders = JSON.parse(window.AndroidBridge.getActiveRemindersJson()); } catch (_) { activeReminders = []; }
  }
  updateReminderBadges();
}

function updateReminderBadges() {
  const now = Date.now();
  const valid = (activeReminders || []).filter(r => r.enabled && (r.repeat !== "once" || r.triggerAtEpochMs > now));
  const badge = document.getElementById("reminderBadge");
  badge.textContent = String(valid.length);
  badge.classList.toggle("show", valid.length > 0);

  const sumEl = document.getElementById("settingsReminderSummary");
  if (sumEl) {
    if (!valid.length) sumEl.textContent = "Belum ada pengingat aktif";
    else {
      const next = valid[0];
      sumEl.textContent = `${valid.length} aktif • Berikutnya: ${formatEpochReadable(next.triggerAtEpochMs)}`;
    }
  }
}

function formatCountdownRemaining(triggerMs) {
  const diffSec = Math.max(0, Math.floor((triggerMs - Date.now()) / 1000));
  const h = Math.floor(diffSec / 3600), m = Math.floor((diffSec % 3600) / 60), s = diffSec % 60;
  if (h > 0) return `${h}j ${pad2(m)}m ${pad2(s)}d`;
  return `${m}m ${pad2(s)}d`;
}

function openReminderModal() {
  loadActiveReminders();
  document.getElementById("remDate").value = localDateIso();
  document.getElementById("remTime").value = "20:00";
  document.getElementById("remLabel").value = "";
  renderActiveRemindersInModal();
  window.SheetStack.open("reminderModal", {
    onClose: () => clearInterval(reminderCountdownTimer)
  });
  clearInterval(reminderCountdownTimer);
  reminderCountdownTimer = setInterval(() => {
    if (!window.SheetStack.isOpen("reminderModal")) {
      clearInterval(reminderCountdownTimer); return;
    }
    renderActiveRemindersInModal();
  }, 1000);
}

function renderActiveRemindersInModal() {
  const box = document.getElementById("activeRemindersContainer");
  const now = Date.now();
  const valid = (activeReminders || []).filter(r => r.enabled && (r.repeat !== "once" || r.triggerAtEpochMs > now));
  if (!valid.length) { box.innerHTML = ""; return; }
  const repMap = { once: "Sekali", daily: "Harian", weekly: "Mingguan" };
  box.innerHTML = `<div style="font-size:12px;font-weight:800;margin-bottom:6px;">Pengingat Aktif</div>` +
    valid.map(r => `<div class="reminder-active-card">
      <div style="min-width:0;flex:1;">
        <div style="font-size:12.5px;font-weight:800;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${escapeHtml(r.label)}</div>
        <div style="font-size:11px;color:var(--text-muted);">${formatEpochReadable(r.triggerAtEpochMs)} • ${repMap[r.repeat] || "Sekali"} • <b style="color:var(--primary);">${formatCountdownRemaining(r.triggerAtEpochMs)}</b></div>
      </div>
      <button type="button" class="btn btn-danger btn-sm" onclick="cancelReminderById(${r.id})">Batal</button>
    </div>`).join("");
}

function setReminderTab(mode) {
  reminderTabMode = mode;
  document.getElementById("remTabAt").classList.toggle("active", mode === "at_time");
  document.getElementById("remTabCd").classList.toggle("active", mode === "countdown");
  document.getElementById("remAtSection").style.display = mode === "at_time" ? "block" : "none";
  document.getElementById("remCountdownSection").style.display = mode === "countdown" ? "block" : "none";
}

function applyReminderPreset(preset) {
  const now = new Date();
  if (preset === "tonight") {
    document.getElementById("remDate").value = localDateIso(now);
    document.getElementById("remTime").value = "20:00";
  } else if (preset === "tomorrow_morning") {
    const t = new Date(now.getFullYear(), now.getMonth(), now.getDate() + 1);
    document.getElementById("remDate").value = localDateIso(t);
    document.getElementById("remTime").value = "08:00";
  } else if (preset === "tomorrow_night") {
    const t = new Date(now.getFullYear(), now.getMonth(), now.getDate() + 1);
    document.getElementById("remDate").value = localDateIso(t);
    document.getElementById("remTime").value = "20:00";
  }
}

function setCountdownMinutes(mins) { document.getElementById("remDelayMin").value = String(mins); }

function saveNewReminder() {
  const label = document.getElementById("remLabel").value.trim() || "Jangan lupa catat transaksi hari ini!";
  if (reminderTabMode === "at_time") {
    const dateIso = document.getElementById("remDate").value || localDateIso();
    const timeHm = document.getElementById("remTime").value || "20:00";
    const repeat = document.getElementById("remRepeat").value || "once";
    if (window.AndroidBridge && window.AndroidBridge.scheduleReminderAt) {
      activeReminders = JSON.parse(window.AndroidBridge.scheduleReminderAt(dateIso, timeHm, repeat, label));
    } else {
      activeReminders.push({ id: Date.now() % 100000, mode: "at_time", repeat, triggerAtEpochMs: toTimestampEpochMs(dateIso, timeHm), label, enabled: true });
    }
  } else {
    const mins = Math.max(1, Number(document.getElementById("remDelayMin").value) || 30);
    if (window.AndroidBridge && window.AndroidBridge.scheduleReminderCountdown) {
      activeReminders = JSON.parse(window.AndroidBridge.scheduleReminderCountdown(mins, label));
    } else {
      activeReminders.push({ id: Date.now() % 100000, mode: "countdown", repeat: "once", triggerAtEpochMs: Date.now() + mins * 60000, label, enabled: true });
    }
  }
  updateReminderBadges();
  renderActiveRemindersInModal();
  toast("Pengingat berhasil dijadwalkan ✓");
}

function cancelReminderById(id) {
  if (window.AndroidBridge && window.AndroidBridge.cancelReminder) {
    activeReminders = JSON.parse(window.AndroidBridge.cancelReminder(id));
  } else {
    activeReminders = activeReminders.filter(r => r.id !== id);
  }
  updateReminderBadges();
  renderActiveRemindersInModal();
  toast("Pengingat dibatalkan");
}

/* ==================== T2 + T8: CLEAN MONTHLY-ONLY BUDGET MODAL ==================== */
function getCurrentMonthlySpendByCategory() {
  const pair = resolveRangePair("monthly", periodStepOffset);
  const txs = getTransactionsInRange(pair.current).filter(t => t.type === "expense");
  const byCat = {};
  let totalSpent = 0;
  txs.forEach(t => {
    const amt = Number(t.amount || 0);
    totalSpent += amt;
    const cid = t.categoryId || "c_other_e";
    byCat[cid] = (byCat[cid] || 0) + amt;
  });
  return { byCat, totalSpent };
}

function openBudgetModal() {
  if (currentPeriod !== "monthly") return;
  budgetModalTf = "monthly";
  budgetEditorMode = "category";
  draftMonthlyLines = JSON.parse(JSON.stringify(
    (state.budgets.monthlyLines && state.budgets.monthlyLines.length)
      ? state.budgets.monthlyLines
      : DEFAULT_MONTHLY_BUDGET_LINES
  ));
  draftBudgetByCat = { ...(state.budgets.byTimeframe?.monthly?.byCategory || {}) };
  renderBudgetModalFields();
  window.SheetStack.open("budgetModal");
}

function setBudgetEditorMode(mode) {
  budgetEditorMode = mode;
  renderBudgetModalFields();
}

function updateBudgetSummaryHeader() {
  const { totalSpent } = getCurrentMonthlySpendByCategory();
  const totalBudget = budgetEditorMode === "lines"
    ? rollupMonthlyLines(draftMonthlyLines).total
    : Object.values(draftBudgetByCat).reduce((s, v) => s + Math.max(0, Number(v || 0)), 0);
  const remain = totalBudget - totalSpent;
  document.getElementById("bSumTotal").textContent = formatIdr(totalBudget);
  document.getElementById("bSumSpent").textContent = formatIdr(totalSpent);
  const remEl = document.getElementById("bSumRemain");
  remEl.textContent = formatIdr(remain);
  remEl.style.color = remain < 0 ? "var(--sign-neg)" : "var(--text)";
}

function renderMonthlyLinesEditor() {
  const { total } = rollupMonthlyLines(draftMonthlyLines);
  document.getElementById("monthlyLinesTotalLbl").textContent = formatIdr(total);
  updateBudgetSummaryHeader();
  const expCats = state.categories.filter(c => c.type === "expense" && !c.archived);
  const catOpts = (selId) => expCats.map(c => `<option value="${c.id}" ${c.id === selId ? "selected" : ""}>${escapeHtml(c.name)}</option>`).join("");

  document.getElementById("monthlyLinesEditor").innerHTML = draftMonthlyLines.map((l, idx) => `
    <div class="bline-row">
      <div class="bline-top">
        <input class="input" style="padding:7px 9px;font-size:12.5px;flex:1;" value="${escapeHtml(l.activity)}" onchange="updateMonthlyLine(${idx},'activity',this.value)" placeholder="Kegiatan" />
        <select class="input" style="padding:7px 6px;font-size:11.5px;width:128px;" onchange="updateMonthlyLine(${idx},'categoryId',this.value)">${catOpts(l.categoryId)}</select>
        <button type="button" class="btn btn-danger btn-sm" style="padding:6px 8px;" onclick="removeMonthlyLine(${idx})">✕</button>
      </div>
      <div class="bline-bottom">
        <input type="number" min="0" class="input" style="padding:6px 8px;font-size:12px;width:62px;" value="${l.qty}" oninput="updateMonthlyLine(${idx},'qty',this.value)" aria-label="Qty" />
        <span style="font-size:11px;color:var(--text-muted);">×</span>
        <input type="text" inputmode="numeric" class="input" style="padding:6px 8px;font-size:12px;flex:1;" value="${formatNumberId(l.unitPrice)}" oninput="updateMonthlyLinePrice(${idx},this)" aria-label="Harga satuan" />
        <span class="bline-amt">${formatIdr(l.amount)}</span>
      </div>
    </div>`).join("");
}

function updateMonthlyLine(idx, field, val) {
  if (!draftMonthlyLines[idx]) return;
  draftMonthlyLines[idx][field] = field === "qty" ? Math.max(0, Number(val) || 0) : val;
  renderMonthlyLinesEditor();
}

function updateMonthlyLinePrice(idx, inputEl) {
  const pos = inputEl.selectionStart != null ? inputEl.selectionStart : inputEl.value.length;
  const res = formatInputWithCursor(inputEl.value, pos, false);
  inputEl.value = res.display;
  try { inputEl.setSelectionRange(res.cursor, res.cursor); } catch (_) {}
  if (draftMonthlyLines[idx]) {
    draftMonthlyLines[idx].unitPrice = res.raw;
    const { total } = rollupMonthlyLines(draftMonthlyLines);
    document.getElementById("monthlyLinesTotalLbl").textContent = formatIdr(total);
    updateBudgetSummaryHeader();
    const amtSpan = inputEl.parentElement?.querySelector(".bline-amt");
    if (amtSpan) amtSpan.textContent = formatIdr(draftMonthlyLines[idx].amount);
  }
}

function addMonthlyBudgetLine() {
  draftMonthlyLines.push({ id: `bl_${Date.now()}`, activity: "Pos Baru", categoryId: "c_other_e", subcategoryName: "", qty: 1, unitPrice: 100000 });
  renderMonthlyLinesEditor();
}

function removeMonthlyLine(idx) {
  draftMonthlyLines.splice(idx, 1);
  renderMonthlyLinesEditor();
}

function resetMonthlyBudgetToDefault() {
  window.AppSheet.confirm({
    title: "Reset Anggaran Bulanan",
    message: "Kembalikan rincian anggaran bulanan ke default (13 pos, total Rp 5.875.000)?",
    confirmLabel: "Reset",
    danger: true,
    onConfirm: () => {
      draftMonthlyLines = JSON.parse(JSON.stringify(DEFAULT_MONTHLY_BUDGET_LINES));
      renderMonthlyLinesEditor();
      toast("Rincian bulanan direset ke default Rp 5.875.000");
    }
  });
}

function renderBudgetModalFields() {
  document.getElementById("btnBudgetModeCat").classList.toggle("active", budgetEditorMode === "category");
  document.getElementById("btnBudgetModeLines").classList.toggle("active", budgetEditorMode === "lines");
  document.getElementById("budgetCatCards").style.display = budgetEditorMode === "category" ? "block" : "none";
  document.getElementById("monthlyLinesSection").style.display = budgetEditorMode === "lines" ? "block" : "none";

  updateBudgetSummaryHeader();
  if (budgetEditorMode === "lines") {
    renderMonthlyLinesEditor();
    return;
  }

  const { byCat: spentMap } = getCurrentMonthlySpendByCategory();
  const expCats = state.categories.filter(c => c.type === "expense" && !c.archived).sort((a, b) => (a.sortOrder || 0) - (b.sortOrder || 0));
  const container = document.getElementById("budgetCatCards");
  container.innerHTML = expCats.map(c => {
    const lim = Math.max(0, Number(draftBudgetByCat[c.id] || 0));
    const spent = spentMap[c.id] || 0;
    const rem = lim - spent;
    const pct = lim > 0 ? Math.min(100, Math.round((spent / lim) * 100)) : 0;
    const rawPct = lim > 0 ? Math.round((spent / lim) * 100) : 0;
    const barCol = lim <= 0 ? "var(--surface-3)" : spent > lim ? "var(--tx-expense)" : rawPct >= 80 ? "var(--warn)" : "var(--primary)";
    const remText = lim <= 0 ? "Belum diatur" : (rem >= 0 ? `Sisa ${formatIdr(rem)}` : `Lebih ${formatIdr(Math.abs(rem))}`);
    return `<div class="budget-cat-card" data-bcard="${c.id}">
      <div class="budget-cat-top">
        <div class="ico-chip sm">${ico(c.icon, 17, "tag", c.id)}</div>
        <div class="cat-row-meta"><div class="cat-row-name">${escapeHtml(c.name)}</div></div>
        <div class="budget-cat-input-wrap">
          <span style="font-size:11.5px;font-weight:700;color:var(--text-muted);">Rp</span>
          <input type="text" inputmode="numeric" class="budget-cat-input" data-cid="${c.id}" value="${lim > 0 ? formatNumberId(lim) : ""}" placeholder="0" aria-label="Batas anggaran ${escapeHtml(c.name)}" />
        </div>
      </div>
      <div class="thin-track"><div class="thin-fill" style="width:${pct}%;background:${barCol}"></div></div>
      <div class="budget-cat-foot">
        <span>Terpakai ${formatIdr(spent)}</span>
        <span style="color:${lim > 0 && rem < 0 ? "var(--tx-expense)" : "var(--text-muted)"}">${remText}</span>
      </div>
    </div>`;
  }).join("");

  container.querySelectorAll(".budget-cat-input").forEach(inp => {
    attachLiveIdrInput(inp, false, (rawVal) => {
      const cid = inp.dataset.cid;
      if (rawVal > 0) draftBudgetByCat[cid] = rawVal; else delete draftBudgetByCat[cid];
      const spent = spentMap[cid] || 0;
      const rem = rawVal - spent;
      const pct = rawVal > 0 ? Math.min(100, Math.round((spent / rawVal) * 100)) : 0;
      const rawPct = rawVal > 0 ? Math.round((spent / rawVal) * 100) : 0;
      const barCol = rawVal <= 0 ? "var(--surface-3)" : spent > rawVal ? "var(--tx-expense)" : rawPct >= 80 ? "var(--warn)" : "var(--primary)";
      const card = inp.closest(".budget-cat-card");
      if (card) {
        const fill = card.querySelector(".thin-fill");
        if (fill) { fill.style.width = `${pct}%`; fill.style.background = barCol; }
        const footSpans = card.querySelectorAll(".budget-cat-foot span");
        if (footSpans[1]) {
          footSpans[1].textContent = rawVal <= 0 ? "Belum diatur" : (rem >= 0 ? `Sisa ${formatIdr(rem)}` : `Lebih ${formatIdr(Math.abs(rem))}`);
          footSpans[1].style.color = rawVal > 0 && rem < 0 ? "var(--tx-expense)" : "var(--text-muted)";
        }
      }
      updateBudgetSummaryHeader();
    });
  });
}

function saveBudgets() {
  if (budgetEditorMode === "lines") {
    const cleanLines = draftMonthlyLines.filter(l => (l.activity || "").trim().length > 0);
    const { total, byCat } = rollupMonthlyLines(cleanLines);
    state.budgets.monthlyLines = cleanLines;
    state.budgets.monthlyCustomized = true;
    state.budgets.byTimeframe.monthly = { overall: total, byCategory: byCat };
  } else {
    const byCat = {};
    let total = 0;
    Object.entries(draftBudgetByCat).forEach(([cid, v]) => {
      const n = Math.max(0, Number(v || 0));
      if (n > 0) { byCat[cid] = n; total += n; }
    });
    state.budgets.monthlyCustomized = true;
    state.budgets.byTimeframe.monthly = { overall: total, byCategory: byCat };
  }
  saveState(); closeSingleModal("budgetModal"); renderAll(); toast("Anggaran Bulanan disimpan ✓");
}

/* ==================== R10 + R11: EXPORT PERIOD PICKER (TODAY AUTO-FILL + EMPTY-SAFE) ==================== */
let exportMatchedPresetLabel = "";

function fillExportDatesForPreset(tf) {
  const startEl = document.getElementById("exportStartDate");
  const endEl = document.getElementById("exportEndDate");
  if (tf === "custom") {
    const activeCustom = getActiveCustomTimeframe();
    const today = nativeTodayIso || localDateIso();
    startEl.value = activeCustom ? activeCustom.startDate : localDateIso(new Date(parseLocalDate(today).getTime() - 30 * 86400000));
    endEl.value = activeCustom ? activeCustom.endDate : today;
    exportMatchedPresetLabel = activeCustom ? activeCustom.name : "";
    return;
  }
  // R11: Reuse the app's existing single period-resolution logic (offset = 0 -> period containing TODAY)
  const resolved = resolveRangePair(tf, 0).current;
  startEl.value = resolved.startDate;
  endEl.value = resolved.endDate;
  exportMatchedPresetLabel = resolved.label || "";
}

function applyExportSavedCustom(id) {
  const item = (state.customTimeframes || []).find(x => x.id === id);
  if (!item) return;
  exportTimeframe = "custom";
  document.getElementById("exportStartDate").value = item.startDate;
  document.getElementById("exportEndDate").value = item.endDate;
  exportMatchedPresetLabel = item.name;
  updateExportSheetUI();
}

function openExportSheet(fmt) {
  exportFormat = fmt;
  exportTimeframe = currentPeriod || "monthly";
  document.getElementById("exportModalTitle").textContent = fmt === "pdf" ? "Export Laporan PDF" : "Export Excel (.xlsx)";

  const exCat = document.getElementById("exportCatFilter");
  const sortedCats = [...state.categories].sort((a, b) => (a.sortOrder || 0) - (b.sortOrder || 0));
  exCat.innerHTML = `<option value="all">Semua Kategori</option>` +
    sortedCats.map(c => `<option value="${c.id}">${escapeHtml(c.name)}${c.archived ? " (Arsip)" : ""}</option>`).join("");

  fillExportDatesForPreset(exportTimeframe);
  updateExportSheetUI();
  window.SheetStack.open("exportModal");
}

function resolveExportRange() {
  const today = nativeTodayIso || localDateIso();
  const rawS = document.getElementById("exportStartDate").value || today;
  const rawE = document.getElementById("exportEndDate").value || today;
  const startDate = rawS <= rawE ? rawS : rawE;
  const endDate = rawS <= rawE ? rawE : rawS;
  const d1 = parseLocalDate(startDate), d2 = parseLocalDate(endDate);

  let label = startDate === endDate
    ? formatDayMonthYear(startDate)
    : `${formatDayMonthYear(startDate)} – ${formatDayMonthYear(endDate)}`;

  if (exportTimeframe !== "custom") {
    const presetCur = resolveRangePair(exportTimeframe, 0).current;
    if (presetCur.startDate === startDate && presetCur.endDate === endDate && presetCur.label) {
      label = presetCur.label;
    }
  } else if (exportMatchedPresetLabel) {
    const matched = (state.customTimeframes || []).find(x => x.startDate === startDate && x.endDate === endDate);
    if (matched) label = matched.name;
  }

  return {
    timeframe: exportTimeframe,
    startDate,
    endDate,
    startEpochMs: d1.getTime(),
    endEpochMsExclusive: new Date(d2.getFullYear(), d2.getMonth(), d2.getDate() + 1).getTime(),
    label
  };
}

function buildExportPayloadForRange(range) {
  const catFilter = document.getElementById("exportCatFilter").value;
  const txs = getTransactionsInRange(range).filter(t => catFilter === "all" || t.categoryId === catFilter);
  const typeLabelMap = { expense: "Pengeluaran", income: "Pemasukan", transfer: "Transfer", adjustment: "Koreksi Saldo", investment: "Investasi" };

  let totalIncome = 0, totalExpense = 0, totalTransfers = 0, totalInvIn = 0, totalInvOut = 0, totalCorrNet = 0, corrCount = 0;
  const byPeriod = {};

  const rows = txs.map(t => {
    const amt = Number(t.amount || 0);
    const pKey = exportTimeframe === "yearly" ? (t.date || "").slice(0, 7) : (t.date || "");
    if (!byPeriod[pKey]) byPeriod[pKey] = { periodLabel: pKey, income: 0, expense: 0, netBalance: 0 };

    if (t.type === "income") { totalIncome += amt; byPeriod[pKey].income += amt; }
    else if (t.type === "expense") { totalExpense += amt; byPeriod[pKey].expense += amt; }
    else if (t.type === "transfer") totalTransfers += amt;
    else if (t.type === "adjustment") { totalCorrNet += amt; corrCount++; }
    else if (t.type === "investment") { if (t.invDir === "in") totalInvIn += amt; else totalInvOut += amt; }

    return {
      dateIso: t.date || "", timeHm: t.time || "12:00",
      typeLabel: typeLabelMap[t.type] || t.type, rawType: t.type,
      categoryName: t.categoryId ? getCat(t.categoryId).name : (typeLabelMap[t.type] || t.type),
      subcategoryName: t.subcat || "",
      pocketName: getPocket(t.pocketId).name,
      toPocketName: t.toPocketId ? getPocket(t.toPocketId).name : "",
      amount: amt, note: t.note || "", tags: (t.tags || []).join(" ")
    };
  });

  const periodSummaries = Object.values(byPeriod)
    .sort((a, b) => a.periodLabel.localeCompare(b.periodLabel))
    .map(p => ({ ...p, netBalance: p.income - p.expense }));

  const now = new Date();
  return {
    reportTitle: "Laporan Keuangan DompetKu",
    periodLabel: range.label,
    exportedAtLabel: `${pad2(now.getDate())}/${pad2(now.getMonth() + 1)}/${now.getFullYear()} ${localTimeHm(now)}`,
    totalIncome, totalExpense, netCashFlow: totalIncome - totalExpense, totalBalance: getTotalBalance(),
    totalTransfers, totalInvestmentIn: totalInvIn, totalInvestmentOut: totalInvOut,
    totalCorrectionsNet: totalCorrNet, correctionCount: corrCount,
    periodSummaries, transactions: rows
  };
}

function updateExportSheetUI() {
  document.querySelectorAll("#exportTfTabs .chip").forEach(b => b.classList.toggle("active", b.dataset.etf === exportTimeframe));

  const savedWrap = document.getElementById("exportSavedCustomChips");
  if (savedWrap) {
    const saved = state.customTimeframes || [];
    if (exportTimeframe === "custom" && saved.length > 0) {
      const curS = document.getElementById("exportStartDate").value;
      const curE = document.getElementById("exportEndDate").value;
      savedWrap.style.display = "flex";
      savedWrap.innerHTML = saved.map(item => {
        const isSel = item.startDate === curS && item.endDate === curE;
        return `<button type="button" class="chip ${isSel ? "active" : ""}" onclick="applyExportSavedCustom('${item.id}')">${escapeHtml(item.name)}</button>`;
      }).join("");
    } else {
      savedWrap.style.display = "none";
      savedWrap.innerHTML = "";
    }
  }

  const range = resolveExportRange();
  const payload = buildExportPayloadForRange(range);
  const count = payload.transactions.length;
  // R10: Never block or disable export when 0 transactions
  const btn = document.getElementById("btnConfirmExport");
  btn.disabled = false;

  const preview = document.getElementById("exportPreviewBox");
  if (count === 0) {
    preview.innerHTML =
      `Periode: <b>${escapeHtml(range.label)}</b> (0 transaksi)<br/>` +
      `<span style="color:var(--text-muted);font-weight:700;">Tidak ada transaksi pada periode ini — laporan tetap dapat diekspor dengan total Rp 0.</span>`;
  } else {
    const ns = signColor(payload.netCashFlow);
    preview.innerHTML =
      `Periode: <b>${escapeHtml(range.label)}</b> (${count} transaksi)<br/>` +
      `Pemasukan: <b style="color:var(--sign-pos);">+${formatIdr(payload.totalIncome)}</b> • Pengeluaran: <b style="color:var(--sign-neg);">-${formatIdr(payload.totalExpense)}</b><br/>` +
      `Selisih Bersih: <b style="color:${ns.textVar};">${ns.arrowSymbol} ${ns.signPrefix}${formatIdr(Math.abs(payload.netCashFlow))}</b>` +
      (payload.correctionCount > 0 ? `<br/><small style="color:var(--text-muted);">Termasuk ${payload.correctionCount} Koreksi Saldo (ditampilkan terpisah di ringkasan).</small>` : "");
  }
}

function confirmExportReport() {
  const range = resolveExportRange();
  const payload = buildExportPayloadForRange(range);
  const slug = `${range.startDate}_sd_${range.endDate}`;
  closeSingleModal("exportModal");
  if (exportFormat === "pdf") {
    const fname = `DompetKu_Laporan_${slug}.pdf`;
    if (window.AndroidBridge && window.AndroidBridge.exportPdfReport) {
      toast("Menyiapkan laporan PDF...");
      window.AndroidBridge.exportPdfReport(JSON.stringify(payload), fname);
    } else window.print();
  } else {
    const fname = `DompetKu_Laporan_${slug}.xlsx`;
    if (window.AndroidBridge && window.AndroidBridge.exportXlsxReport) {
      toast("Menyiapkan file Excel (.xlsx)...");
      window.AndroidBridge.exportXlsxReport(JSON.stringify(payload), fname);
    } else toast("Export .xlsx tersedia di aplikasi Android DompetKu");
  }
}

/* ==================== R1 + R2: BACKUP, RESTORE & TOPMOST DRIVE DIAGNOSTICS ==================== */
function sanitizeDiagText(raw) {
  return String(raw || "")
    .replace(/Bearer\s+[A-Za-z0-9._\-+/=]+/gi, "[REDACTED]")
    .replace(/ya29\.[A-Za-z0-9._\-]+/g, "[REDACTED]")
    .replace(/(access_token|refresh_token|id_token|client_secret)\s*[:=]\s*"?[^\s",}]+"?/gi, "[REDACTED]");
}

function openDriveDiagModal(diagObj) {
  const badgesEl = document.getElementById("driveDiagBadges");
  const userMsgEl = document.getElementById("driveDiagUserMsg");
  const hintEl = document.getElementById("driveDiagHint");
  const preEl = document.getElementById("driveDiagPre");

  if (diagObj) {
    const step = diagObj.step || "sign-in";
    const code = diagObj.code || "ERROR";
    const http = (diagObj.httpStatus && diagObj.httpStatus > 0) ? `HTTP ${diagObj.httpStatus}` : "";
    const cls = diagObj.exceptionClass ? diagObj.exceptionClass : "";
    badgesEl.innerHTML =
      `<span class="diag-badge is-err">Tahap: ${escapeHtml(step)}</span>` +
      `<span class="diag-badge">${escapeHtml(code)}</span>` +
      (http ? `<span class="diag-badge">${escapeHtml(http)}</span>` : "") +
      (cls ? `<span class="diag-badge">${escapeHtml(cls)}</span>` : "");
    userMsgEl.textContent = diagObj.userMessage || "Terjadi kendala saat proses Backup/Restore.";
    hintEl.textContent = diagObj.troubleshootingHint || "";
    lastDriveDiagText = sanitizeDiagText(diagObj.copyableText || JSON.stringify(diagObj, null, 2));
  } else if (window.AndroidBridge && window.AndroidBridge.getDriveDiagnosticsSummaryJson) {
    const info = JSON.parse(window.AndroidBridge.getDriveDiagnosticsSummaryJson());
    badgesEl.innerHTML =
      `<span class="diag-badge">Status: ${info.online ? "Online" : "Offline"}</span>` +
      `<span class="diag-badge">Play Services: ${info.playServicesOk ? "OK" : "Error " + info.playServicesCode}</span>`;
    userMsgEl.textContent = "Informasi Konfigurasi OAuth Google Drive";
    hintEl.textContent = "Cocokkan Package Name & APK SHA-1 di bawah ini dengan OAuth Client ID (Android) di Google Cloud Console Anda.";
    lastDriveDiagText =
      `=== DompetKu APK OAuth Diagnostics ===\n` +
      `Package Name  : ${info.packageName}\n` +
      `APK SHA-1     : ${info.apkSha1}\n` +
      `OAuth Scope   : ${info.scope}\n` +
      `Online        : ${info.online}\n` +
      `Play Services : ${info.playServicesOk} (code=${info.playServicesCode})`;
  } else {
    badgesEl.innerHTML = `<span class="diag-badge">Mode Web</span>`;
    userMsgEl.textContent = "Diagnostik OAuth Android";
    hintEl.textContent = "Diagnostik SHA-1 native hanya tersedia saat dijalankan di Android APK.";
    lastDriveDiagText = "Running outside Android WebView.";
  }
  preEl.textContent = lastDriveDiagText;
  // R2: ALWAYS render diagnostics on TOP of Backup & Restore and every other sheet
  window.SheetStack.open("driveDiagModal", { priority: "top" });
}

function signOutDriveSession() {
  if (window.AndroidBridge && window.AndroidBridge.signOutDriveAccount) {
    window.AndroidBridge.signOutDriveAccount();
  } else {
    toast("Reset sesi Google Drive hanya tersedia di aplikasi Android.");
  }
}

function copyDriveDiagnostics() {
  if (window.AndroidBridge && window.AndroidBridge.copyToClipboard) {
    window.AndroidBridge.copyToClipboard(lastDriveDiagText);
  } else if (navigator.clipboard) {
    navigator.clipboard.writeText(lastDriveDiagText); toast("Info diagnostik disalin");
  }
}

function startLocalBackup() {
  const suggested = `DompetKu_Backup_${localDateIso()}.json`;
  if (window.AndroidBridge && window.AndroidBridge.startLocalBackupSaf) {
    window.AndroidBridge.startLocalBackupSaf(JSON.stringify(state), suggested);
  } else {
    const a = document.createElement("a");
    a.href = URL.createObjectURL(new Blob([JSON.stringify(state, null, 2)], { type: "application/json" }));
    a.download = suggested; a.click();
  }
}

function startLocalRestore() {
  if (window.AndroidBridge && window.AndroidBridge.startLocalRestoreSaf) window.AndroidBridge.startLocalRestoreSaf();
  else document.getElementById("importFileFallback").click();
}

function startDriveBackup() {
  if (window.AndroidBridge && window.AndroidBridge.startDriveBackup) {
    toast("Menghubungkan ke Google Drive...");
    window.AndroidBridge.startDriveBackup(JSON.stringify(state));
  } else toast("Backup Google Drive hanya tersedia di aplikasi Android.");
}

function startDriveRestore() {
  if (window.AndroidBridge && window.AndroidBridge.startDriveRestore) {
    toast("Mengambil backup terbaru dari Google Drive...");
    window.AndroidBridge.startDriveRestore();
  } else toast("Restore Google Drive hanya tersedia di aplikasi Android.");
}

function handleFallbackImportFile(ev) {
  const file = ev.target.files[0]; if (!file) return;
  const reader = new FileReader();
  reader.onload = () => {
    try {
      const parsed = JSON.parse(reader.result);
      const inner = parsed.payload || parsed;
      if (!Array.isArray(inner.pockets) || !Array.isArray(inner.transactions)) throw new Error("Format tidak valid");
      const migrated = migrateStateInJs(inner);
      window.onBackupRestoreCandidate({ ok: true, source: "local", fileName: file.name, transactionCount: migrated.transactions.length, sourceSchemaVersion: parsed.schemaVersion || 1, exportedAtEpochMs: parsed.exportedAtEpochMs || 0, migratedPayload: migrated });
    } catch (e) {
      openDriveDiagModal({
        step: "parse", code: "CORRUPT_JSON", exceptionClass: e.name || "Error",
        userMessage: "File backup rusak atau format tidak valid.",
        troubleshootingHint: "Pastikan file yang dipilih adalah file backup JSON DompetKu yang utuh.",
        copyableText: `Tahap Gagal: parse\nException: ${e.name || "Error"}\nDetail: ${e.message}`
      });
    }
  };
  reader.readAsText(file); ev.target.value = "";
}

function confirmRestoreBackup(mode) {
  if (!pendingRestoreCandidate) return;
  try {
    localStorage.setItem(PRE_V3_SNAPSHOT_KEY, JSON.stringify(state));
    const incoming = migrateStateInJs(pendingRestoreCandidate.migratedPayload);
    if (mode === "merge") {
      const exP = new Set(state.pockets.map(p => p.id));
      incoming.pockets.forEach(p => { if (!exP.has(p.id)) state.pockets.push(p); });
      const exC = new Set(state.categories.map(c => c.id));
      incoming.categories.forEach(c => { if (!exC.has(c.id)) state.categories.push(c); });
      const exT = new Set(state.transactions.map(t => t.id));
      let added = 0;
      incoming.transactions.forEach(t => { if (!exT.has(t.id)) { state.transactions.push(t); added++; } });
      state.transactions.sort((a, b) => (b.timestampEpochMs || 0) - (a.timestampEpochMs || 0));
      toast(`Digabungkan ${added} transaksi baru ✓`);
    } else {
      state = incoming;
      toast(`Data dipulihkan (${state.transactions.length} transaksi) ✓`);
    }
    pendingRestoreCandidate = null;
    saveState(); applyTheme(); closeSingleModal("restoreModal"); window.DompetKuCharts.invalidateCache(); renderAll();
  } catch (e) {
    openDriveDiagModal({
      step: "write DB", code: "WRITE_DB_ERROR", exceptionClass: e.name || "Error",
      userMessage: "Gagal menyimpan data hasil restore ke penyimpanan lokal.",
      troubleshootingHint: "Periksa sisa ruang penyimpanan perangkat lalu coba restore ulang.",
      copyableText: `Tahap Gagal: write DB\nException: ${e.name || "Error"}\nDetail: ${e.message}`
    });
  }
}

/* ==================== [2] 6-DIGIT PIN & KEYSTORE LOCK UI ==================== */
function getNativePinStatus() {
  if (window.AndroidBridge && window.AndroidBridge.getPinStatusJson) {
    try { return JSON.parse(window.AndroidBridge.getPinStatusJson()); } catch (_) {}
  }
  return { mode: "none", requiredLength: 6, failedAttempts: 0, lockoutRemainingSeconds: 0, flagSecureEnabled: false };
}

function renderPinDots(count, filled) {
  const el = document.getElementById("pinDots");
  el.innerHTML = Array.from({ length: count }, (_, i) => `<div class="pin-dot ${i < filled ? "filled" : ""}"></div>`).join("");
}

function shakePinDots() {
  const el = document.getElementById("pinDots");
  el.classList.remove("shake");
  void el.offsetWidth;
  el.classList.add("shake");
}

function buildPinPad() {
  const pad = document.getElementById("pinPad");
  if (pad.children.length) return;
  pad.innerHTML = ["1","2","3","4","5","6","7","8","9","","0","⌫"].map(k =>
    k ? `<button type="button" class="pin-key" aria-label="${k === "⌫" ? "Hapus digit" : "Tombol angka"}" onclick="pressPinKey('${k}')">${k}</button>` : `<div></div>`
  ).join("");
}

function startLockoutCountdown(seconds) {
  clearInterval(pinLockoutInterval);
  let rem = seconds;
  const msgEl = document.getElementById("pinMsg");
  const update = () => {
    if (rem <= 0) { clearInterval(pinLockoutInterval); msgEl.textContent = ""; return; }
    msgEl.textContent = `Terkunci sementara. Coba lagi dalam ${rem} detik.`;
    rem--;
  };
  update();
  pinLockoutInterval = setInterval(update, 1000);
}

function openPinOverlay(flow, title, subtitle, expectedLen, showForgot, showCancel) {
  pinFlow = flow;
  pinExpectedLen = expectedLen;
  pinBuffer = "";
  buildPinPad();
  document.getElementById("pinTitle").textContent = title;
  document.getElementById("pinSubtitle").textContent = subtitle;
  document.getElementById("pinMsg").textContent = "";
  document.getElementById("btnPinForgot").style.display = showForgot ? "inline-block" : "none";
  document.getElementById("btnPinCancelFlow").style.display = showCancel ? "inline-block" : "none";
  renderPinDots(expectedLen, 0);
  document.getElementById("pinOverlay").classList.add("show");
}

function closePinOverlay() {
  clearInterval(pinLockoutInterval);
  pinFlow = null; pinBuffer = ""; pinPendingNew = "";
  document.getElementById("pinOverlay").classList.remove("show");
}

function initPinLockOnLaunch() {
  const st = getNativePinStatus();
  if (st.mode === "active_6") {
    openPinOverlay("unlock", "DompetKu Terkunci", "Masukkan 6 digit PIN Anda", 6, true, false);
    if (st.lockoutRemainingSeconds > 0) startLockoutCountdown(st.lockoutRemainingSeconds);
  } else if (st.mode === "migrate_legacy") {
    const len = st.requiredLength || 4;
    openPinOverlay("migrate_verify", "Perbarui PIN ke 6 Digit", `Masukkan PIN lama (${len} digit) untuk verifikasi sekali`, len, true, false);
    if (st.lockoutRemainingSeconds > 0) startLockoutCountdown(st.lockoutRemainingSeconds);
  }
}

function openPinSettingsAction() {
  const st = getNativePinStatus();
  if (st.mode === "none") {
    openPinOverlay("create_first", "Buat PIN 6 Digit", "Masukkan 6 digit angka PIN baru", 6, false, true);
  } else {
    openPinOverlay("disable_verify", "Nonaktifkan PIN", "Masukkan 6 digit PIN saat ini", 6, true, true);
  }
}

function startChangePinFlow() {
  openPinOverlay("change_verify", "Ubah PIN 6 Digit", "Masukkan PIN 6 digit saat ini", 6, true, true);
}

function cancelPinFlow() {
  if (pinFlow === "unlock" || pinFlow === "migrate_verify") return;
  closePinOverlay();
}

function handleForgotPin() {
  if (window.AndroidBridge && window.AndroidBridge.startForgotPinDeviceRecovery) {
    const launched = window.AndroidBridge.startForgotPinDeviceRecovery();
    if (!launched) {
      toast("HP tidak memiliki kunci layar aktif. Aktifkan kunci layar HP atau reinstall setelah backup.");
    }
  } else {
    toast("Pemulihan kunci layar tersedia di perangkat Android.");
  }
}

function toggleFlagSecureSetting(checked) {
  if (window.AndroidBridge && window.AndroidBridge.setFlagSecure) {
    window.AndroidBridge.setFlagSecure(!!checked);
    toast(checked ? "Layar disembunyikan di Recents (FLAG_SECURE aktif)" : "FLAG_SECURE dinonaktifkan");
  }
}

function pressPinKey(k) {
  if (!pinFlow) return;
  if (k === "⌫") {
    pinBuffer = pinBuffer.slice(0, -1);
    renderPinDots(pinExpectedLen, pinBuffer.length);
    return;
  }
  if (pinBuffer.length >= pinExpectedLen) return;
  pinBuffer += k;
  renderPinDots(pinExpectedLen, pinBuffer.length);
  if (pinBuffer.length < pinExpectedLen) return;

  const entered = pinBuffer;
  pinBuffer = "";

  if (pinFlow === "create_first") {
    pinPendingNew = entered;
    openPinOverlay("create_confirm", "Konfirmasi PIN 6 Digit", "Masukkan ulang 6 digit PIN baru Anda", 6, false, true);
    return;
  }
  if (pinFlow === "create_confirm") {
    if (entered !== pinPendingNew) {
      shakePinDots();
      document.getElementById("pinMsg").textContent = "PIN konfirmasi tidak cocok. Coba lagi.";
      renderPinDots(6, 0);
      return;
    }
    if (window.AndroidBridge && window.AndroidBridge.setSixDigitPin) {
      window.AndroidBridge.setSixDigitPin(entered);
    }
    closePinOverlay();
    renderSettings();
    toast("PIN 6 digit aktif & dilindungi Android Keystore ✓");
    return;
  }

  // Verification flows (unlock, migrate_verify, change_verify, disable_verify)
  if (!window.AndroidBridge || !window.AndroidBridge.verifyPinJson) {
    closePinOverlay(); return;
  }
  const res = JSON.parse(window.AndroidBridge.verifyPinJson(entered));
  if (res.status === "verified") {
    if (pinFlow === "unlock") {
      closePinOverlay();
    } else if (pinFlow === "migrate_verify" || res.requiresUpgrade || pinFlow === "change_verify") {
      openPinOverlay("create_first", "Buat PIN 6 Digit Baru", "PIN lama terverifikasi. Buat 6 digit PIN baru sekarang.", 6, false, pinFlow === "change_verify");
    } else if (pinFlow === "disable_verify") {
      window.AndroidBridge.disablePinWithCurrent(entered);
      closePinOverlay();
      renderSettings();
      toast("Kunci PIN dinonaktifkan");
    }
  } else if (res.status === "locked" || res.status === "wrong") {
    shakePinDots();
    renderPinDots(pinExpectedLen, 0);
    if (res.lockoutSeconds > 0) startLockoutCountdown(res.lockoutSeconds);
    else document.getElementById("pinMsg").textContent = res.message || "PIN salah";
  }
}

/* ==================== T12: SETTINGS RENDER & PROGRESSIVE DISCLOSURE ==================== */
function openBackupSheet() {
  renderSettings();
  window.SheetStack.open("backupSheetModal");
}

function toggleSettingsExpand(id) {
  const el = document.getElementById(id);
  if (el) el.classList.toggle("open");
}

function renderSettings() {
  const pinSt = getNativePinStatus();
  const statusTxt = pinSt.mode === "active_6" ? "Aktif"
    : pinSt.mode === "migrate_legacy" ? "Perlu pembaruan" : "Tidak aktif";
  document.getElementById("pinStatusText").textContent = statusTxt;
  document.getElementById("btnPinSettings").textContent = pinSt.mode === "none" ? "Aktifkan" : "Nonaktifkan";
  document.getElementById("pinChangeRow").style.display = pinSt.mode === "active_6" ? "flex" : "none";
  document.getElementById("chkFlagSecure").checked = !!pinSt.flagSecureEnabled;

  const meta = state.backupMeta || {};
  const setBudgetRow = document.getElementById("setBudgetRow");
  if (setBudgetRow) setBudgetRow.style.display = currentPeriod === "monthly" ? "flex" : "none";
  const bSub = document.getElementById("setBudgetSubtitle");
  if (bSub) bSub.textContent = formatIdr(state.budgets?.byTimeframe?.monthly?.overall || 0);

  const lastAny = Math.max(Number(meta.lastDriveBackupAt || 0), Number(meta.lastLocalBackupAt || 0));
  const bSum = document.getElementById("settingsBackupSummary");
  if (bSum) bSum.textContent = lastAny > 0 ? `Terakhir: ${formatEpochReadable(lastAny)}` : "Belum pernah dicadangkan";

  document.getElementById("backupMetaBox").innerHTML =
    `Terakhir backup Google Drive: <b>${formatEpochReadable(meta.lastDriveBackupAt)}</b><br/>` +
    `Terakhir backup Lokal: <b>${formatEpochReadable(meta.lastLocalBackupAt)}</b>`;
  updateReminderBadges();
}

/* ==================== ADD/EDIT TX, CATEGORIES, RECURRING, DEBTS ==================== */
function clearTxErrors() {
  ["errTxAmount", "errTxCategory", "errTxPocket"].forEach(id => { const el = document.getElementById(id); el.textContent = ""; el.classList.remove("show"); });
}
function showTxError(id, msg) { const el = document.getElementById(id); el.textContent = msg; el.classList.add("show"); }
function saveFormDraft() {
  if (editingTxId) return;
  try {
    sessionStorage.setItem(DRAFT_KEY, JSON.stringify({
      type: selectedTxType, date: document.getElementById("txDate").value, time: document.getElementById("txTime").value,
      amountDisplay: document.getElementById("txAmount").value, categoryId: document.getElementById("txCategory").value,
      subcat: document.getElementById("txSubcategory").value, pocketId: document.getElementById("txPocket").value,
      toPocketId: document.getElementById("txToPocket").value, invDir: document.getElementById("txInvDir").value,
      note: document.getElementById("txNote").value, tags: document.getElementById("txTags").value
    }));
  } catch (_) {}
}
function clearFormDraft() { try { sessionStorage.removeItem(DRAFT_KEY); } catch (_) {} }

function openTxModal(txId = null, restoreDraft = false) {
  editingTxId = txId; clearTxErrors();
  const activePockets = [...state.pockets].filter(p => !p.archived).sort((a, b) => (a.sortOrder || 0) - (b.sortOrder || 0));
  const pOpts = activePockets.map(p => `<option value="${p.id}">${escapeHtml(p.name)}</option>`).join("");
  document.getElementById("txPocket").innerHTML = pOpts;
  document.getElementById("txToPocket").innerHTML = pOpts;

  if (txId) {
    const t = state.transactions.find(x => x.id === txId);
    if (!t) return;
    selectedTxType = t.type;
    document.getElementById("txModalHeading").textContent = "Edit Transaksi";
    document.getElementById("txDate").value = t.date || localDateIso();
    document.getElementById("txTime").value = t.time || "12:00";
    document.getElementById("txAmount").value = formatNumberId(t.amount);
    document.getElementById("txPocket").value = t.pocketId;
    if (t.toPocketId) document.getElementById("txToPocket").value = t.toPocketId;
    if (t.invDir) document.getElementById("txInvDir").value = t.invDir;
    document.getElementById("txNote").value = t.note || "";
    document.getElementById("txTags").value = (t.tags || []).join(" ");
    document.getElementById("btnDeleteTx").style.display = "block";
    applyTxTypeThemeAndFields(t.categoryId, t.subcat || "");
  } else {
    const now = new Date(); selectedTxType = "expense";
    document.getElementById("txModalHeading").textContent = "Catat Transaksi";
    document.getElementById("txDate").value = localDateIso(now);
    document.getElementById("txTime").value = localTimeHm(now);
    document.getElementById("txAmount").value = ""; document.getElementById("txNote").value = "";
    document.getElementById("txTags").value = ""; document.getElementById("txInvDir").value = "out";
    document.getElementById("btnDeleteTx").style.display = "none";
    if (activePockets.length > 1) document.getElementById("txToPocket").selectedIndex = 1;
    let draft = null;
    if (restoreDraft) { try { draft = JSON.parse(sessionStorage.getItem(DRAFT_KEY) || "null"); } catch (_) {} }
    if (draft) {
      selectedTxType = draft.type || "expense";
      document.getElementById("txDate").value = draft.date || localDateIso(now);
      document.getElementById("txTime").value = draft.time || localTimeHm(now);
      document.getElementById("txAmount").value = draft.amountDisplay || "";
      if (draft.pocketId) document.getElementById("txPocket").value = draft.pocketId;
      if (draft.toPocketId) document.getElementById("txToPocket").value = draft.toPocketId;
      if (draft.invDir) document.getElementById("txInvDir").value = draft.invDir;
      document.getElementById("txNote").value = draft.note || "";
      document.getElementById("txTags").value = draft.tags || "";
      applyTxTypeThemeAndFields(draft.categoryId || null, draft.subcat || null);
    } else applyTxTypeThemeAndFields(null, null);
  }
  window.SheetStack.open("txModal");
  if (!txId && !document.getElementById("txAmount").value) setTimeout(() => document.getElementById("txAmount").focus(), 180);
}

function closeTxModal(clearDraft = false) { if (clearDraft) clearFormDraft(); window.SheetStack.close("txModal"); }

function applyTxTypeThemeAndFields(preferredCatId = null, preferredSubcat = null) {
  document.getElementById("txSheet").setAttribute("data-tx-theme", selectedTxType);
  document.querySelectorAll("#txTypeTabs .type-tab").forEach(b => b.classList.toggle("active", b.dataset.type === selectedTxType));
  document.getElementById("btnTypeInvest").classList.toggle("active", selectedTxType === "investment");
  const showCats = selectedTxType === "expense" || selectedTxType === "income";
  document.getElementById("txCategoryGroup").style.display = showCats ? "block" : "none";
  document.getElementById("txSubcategoryGroup").style.display = showCats ? "block" : "none";
  document.getElementById("txToPocketGroup").style.display = selectedTxType === "transfer" ? "block" : "none";
  document.getElementById("txInvDirGroup").style.display = selectedTxType === "investment" ? "block" : "none";
  document.getElementById("txPocketLabel").textContent = selectedTxType === "transfer" ? "Dari Kantong" : "Kantong / Rekening";
  document.getElementById("txAmountLabel").textContent = selectedTxType === "adjustment" ? "Selisih Koreksi Saldo (boleh minus)" : "Nominal (Rp)";
  if (selectedTxType !== "adjustment") {
    const amtEl = document.getElementById("txAmount"), raw = parseRawAmount(amtEl.value, false);
    amtEl.value = raw > 0 ? formatNumberId(raw) : "";
  }
  if (showCats) populateCategoryDropdown(preferredCatId, preferredSubcat);
}

function populateCategoryDropdown(preferredCatId = null, preferredSubcat = null) {
  const catSel = document.getElementById("txCategory");
  const list = state.categories.filter(c => c.type === selectedTxType && (!c.archived || c.id === preferredCatId)).sort((a, b) => (a.sortOrder || 0) - (b.sortOrder || 0));
  catSel.innerHTML = list.map(c => `<option value="${c.id}">${escapeHtml(c.name)}${c.archived ? " (Arsip)" : ""}</option>`).join("");
  if (preferredCatId && list.some(c => c.id === preferredCatId)) catSel.value = preferredCatId;
  else if (list.length) catSel.value = list[0].id;
  populateSubcategoryDropdown(catSel.value, preferredSubcat);
}

function populateSubcategoryDropdown(categoryId, explicitSubcat = null) {
  const subSel = document.getElementById("txSubcategory"), hintEl = document.getElementById("smartDefaultHint");
  const cat = getCat(categoryId);
  const subs = (cat.subcategories || []).filter(sc => !sc.archived || sc.name === explicitSubcat);
  let html = `<option value="">Tanpa Sub-kategori</option>` + subs.map(sc => `<option value="${escapeHtml(sc.name)}">${escapeHtml(sc.name)}</option>`).join("");
  if (explicitSubcat && !subs.some(sc => sc.name === explicitSubcat)) html += `<option value="${escapeHtml(explicitSubcat)}">${escapeHtml(explicitSubcat)}</option>`;
  subSel.innerHTML = html; hintEl.textContent = "";
  if (explicitSubcat !== null) { subSel.value = explicitSubcat; return; }
  const remembered = state.smartDefaults?.lastSubcategoryByCategory?.[categoryId];
  if (remembered && subs.some(sc => !sc.archived && sc.name === remembered)) { subSel.value = remembered; hintEl.textContent = "(otomatis)"; }
  else subSel.value = "";
}

function saveTx() {
  clearTxErrors();
  const allowNeg = selectedTxType === "adjustment";
  const amount = parseRawAmount(document.getElementById("txAmount").value, allowNeg);
  let hasErr = false;
  if (selectedTxType === "adjustment") { if (amount === 0) { showTxError("errTxAmount", "Nominal koreksi saldo tidak boleh Rp 0"); hasErr = true; } }
  else { if (amount <= 0) { showTxError("errTxAmount", "Masukkan nominal lebih dari Rp 0"); hasErr = true; } }
  const showCats = selectedTxType === "expense" || selectedTxType === "income";
  const categoryId = showCats ? document.getElementById("txCategory").value : (selectedTxType === "investment" ? "c_inv_tx" : null);
  if (showCats && !categoryId) { showTxError("errTxCategory", "Pilih kategori terlebih dahulu"); hasErr = true; }
  const pocketId = document.getElementById("txPocket").value;
  const toPocketId = selectedTxType === "transfer" ? document.getElementById("txToPocket").value : null;
  if (selectedTxType === "transfer" && pocketId === toPocketId) { showTxError("errTxPocket", "Kantong asal dan tujuan harus berbeda"); hasErr = true; }
  if (hasErr) return;

  const dateIso = document.getElementById("txDate").value || localDateIso(), timeHm = document.getElementById("txTime").value || localTimeHm();
  const subcat = showCats ? document.getElementById("txSubcategory").value : "";
  const tagsRaw = document.getElementById("txTags").value.trim();
  const tags = tagsRaw ? tagsRaw.split(/\s+/).map(t => t.startsWith("#") ? t : "#" + t) : [];

  const txObj = {
    id: editingTxId || `tx_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
    type: selectedTxType, amount, invDir: selectedTxType === "investment" ? document.getElementById("txInvDir").value : null,
    pocketId, toPocketId, categoryId, date: dateIso, time: timeHm, timestampEpochMs: toTimestampEpochMs(dateIso, timeHm),
    subcat, note: document.getElementById("txNote").value.trim(), tags
  };
  if (editingTxId) { const idx = state.transactions.findIndex(x => x.id === editingTxId); if (idx >= 0) state.transactions[idx] = txObj; }
  else state.transactions.unshift(txObj);

  if (showCats && categoryId) {
    state.smartDefaults = state.smartDefaults || { lastSubcategoryByCategory: {} };
    if (subcat) state.smartDefaults.lastSubcategoryByCategory[categoryId] = subcat;
    else delete state.smartDefaults.lastSubcategoryByCategory[categoryId];
  }
  saveState(); clearFormDraft(); closeTxModal(true); window.DompetKuCharts.invalidateCache(); renderAll();
  toast("Transaksi berhasil disimpan ✓");
}

function deleteCurrentTx() {
  if (!editingTxId) return;
  window.AppSheet.confirm({
    title: "Hapus Transaksi",
    message: "Transaksi ini akan dihapus permanen dan saldo kantong dihitung ulang.",
    confirmLabel: "Hapus",
    danger: true,
    onConfirm: () => {
      state.transactions = state.transactions.filter(x => x.id !== editingTxId);
      saveState(); closeTxModal(true); window.DompetKuCharts.invalidateCache(); renderAll(); toast("Transaksi dihapus");
    }
  });
}

function openCategoryManager() { renderCategoryManager(); window.SheetStack.open("catManageModal"); }
function setCatMgmtTab(type) {
  catMgmtTab = type;
  document.getElementById("cmTabExp").classList.toggle("active", type === "expense");
  document.getElementById("cmTabInc").classList.toggle("active", type === "income");
  renderCategoryManager();
}
function toggleCatExpand(catId) {
  if (expandedCatIds.has(catId)) expandedCatIds.delete(catId); else expandedCatIds.add(catId);
  renderCategoryManager();
}

function renderCategoryManager() {
  const showArch = document.getElementById("cmShowArchived").checked;
  const list = state.categories.filter(c => c.type === catMgmtTab && (showArch || !c.archived)).sort((a, b) => (a.sortOrder || 0) - (b.sortOrder || 0));
  const el = document.getElementById("catManagerList");
  if (!list.length) { el.innerHTML = `<div class="empty-state">Belum ada kategori. Ketuk + Kategori untuk membuat.</div>`; return; }
  el.innerHTML = list.map((c, idx) => {
    const subs = (c.subcategories || []).filter(sc => showArch || !sc.archived);
    const isExp = expandedCatIds.has(c.id);
    const subRows = subs.length
      ? subs.map(sc => `<div class="subcat-row" style="${sc.archived ? "opacity:0.6;" : ""}">
          <span class="subcat-name">${escapeHtml(sc.name)}${sc.archived ? " (Arsip)" : ""}</span>
          <button type="button" class="touch-btn" aria-label="Edit sub-kategori" onclick="renameSubcategory('${c.id}','${sc.id}')">${ico("edit-2", 16)}</button>
          <button type="button" class="touch-btn" aria-label="Hapus sub-kategori" onclick="deleteOrArchiveSubcategory('${c.id}','${sc.id}')">${ico("trash-2", 16)}</button>
        </div>`).join("")
      : `<div style="padding:12px 0;font-size:12px;color:var(--text-muted);">Belum ada sub-kategori</div>`;

    return `<div class="cat-row-card ${isExp ? "expanded" : ""}" style="${c.archived ? "opacity:0.65;" : ""}">
      <div class="cat-row-head" onclick="toggleCatExpand('${c.id}')">
        <div class="ico-chip">${ico(c.icon, 19, "tag", c.id)}</div>
        <div class="cat-row-meta">
          <div class="cat-row-name">${escapeHtml(c.name)}${c.archived ? ' <span class="tag-chip">Arsip</span>' : ""}</div>
          <div class="cat-row-count">${subs.length} sub-kategori</div>
        </div>
        <div class="cat-row-actions" onclick="event.stopPropagation()">
          <button type="button" class="touch-btn" aria-label="Edit kategori" onclick="openCategoryFormModal('${c.id}')">${ico("edit-2", 17)}</button>
          ${c.archived
            ? `<button type="button" class="touch-btn" aria-label="Aktifkan kategori" onclick="restoreCategory('${c.id}')">${ico("rotate-ccw", 17)}</button>`
            : `<button type="button" class="touch-btn" aria-label="Hapus atau arsipkan kategori" onclick="deleteOrArchiveCategory('${c.id}')">${ico("trash-2", 17)}</button>`}
          <button type="button" class="touch-btn cat-chevron" aria-label="Buka sub-kategori" onclick="toggleCatExpand('${c.id}')">${ico("chevron-down", 18)}</button>
        </div>
      </div>
      <div class="subcat-panel">
        ${subRows}
        <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;padding-top:4px;">
          ${!c.archived ? `<button type="button" class="subcat-add-btn" onclick="addSubcategory('${c.id}')">${ico("plus", 16)} Tambah Sub-kategori</button>` : "<span></span>"}
          <div style="display:flex;gap:4px;">
            ${idx > 0 ? `<button type="button" class="touch-btn" aria-label="Geser naik" onclick="moveCategory('${c.id}',-1)">${ico("chevron-up", 16)}</button>` : ""}
            ${idx < list.length - 1 ? `<button type="button" class="touch-btn" aria-label="Geser turun" onclick="moveCategory('${c.id}',1)">${ico("chevron-down", 16)}</button>` : ""}
          </div>
        </div>
      </div>
    </div>`;
  }).join("");
}

function openCategoryFormModal(catId = null) {
  editingCatId = catId;
  if (catId) {
    const c = getCat(catId);
    document.getElementById("catFormTitle").textContent = "Edit Kategori";
    document.getElementById("cType").value = c.type;
    document.getElementById("cName").value = c.name;
    document.getElementById("cColor").value = c.color || "#4B5563";
    renderIconPickerGrid("catIconPickerGrid", window.DompetKuIcons.CATEGORY_PICKER_KEYS, window.DompetKuIcons.resolveKey(c.icon, "tag", c.id), "cIcon");
  } else {
    document.getElementById("catFormTitle").textContent = "Tambah Kategori";
    document.getElementById("cType").value = catMgmtTab;
    document.getElementById("cName").value = "";
    document.getElementById("cColor").value = "#4B5563";
    renderIconPickerGrid("catIconPickerGrid", window.DompetKuIcons.CATEGORY_PICKER_KEYS, "tag", "cIcon");
  }
  window.SheetStack.open("catFormModal");
}

function saveCategoryForm() {
  const name = document.getElementById("cName").value.trim(); if (!name) return toast("Nama kategori wajib diisi");
  const type = document.getElementById("cType").value, icon = document.getElementById("cIcon").value.trim() || "tag", color = document.getElementById("cColor").value || "#4B5563";
  if (editingCatId) { const c = state.categories.find(x => x.id === editingCatId); if (c) { c.name = name; c.type = type; c.icon = icon; c.color = color; } }
  else { const m = state.categories.reduce((a, c) => Math.max(a, c.sortOrder || 0), 0); state.categories.push({ id: `c_${Date.now()}`, name, type, icon, color, sortOrder: m + 1, archived: false, subcategories: [] }); }
  saveState(); closeSingleModal("catFormModal"); renderCategoryManager(); renderAll(); toast("Kategori disimpan ✓");
}
function moveCategory(catId, dir) {
  const list = state.categories.filter(c => c.type === catMgmtTab).sort((a, b) => (a.sortOrder || 0) - (b.sortOrder || 0));
  const i = list.findIndex(c => c.id === catId), j = i + dir; if (i < 0 || j < 0 || j >= list.length) return;
  const tmp = list[i].sortOrder; list[i].sortOrder = list[j].sortOrder; list[j].sortOrder = tmp;
  saveState(); renderCategoryManager();
}
function deleteOrArchiveCategory(catId) {
  const c = state.categories.find(x => x.id === catId); if (!c) return;
  if (state.categories.filter(x => x.type === c.type && !x.archived).length <= 1) return toast("Minimal 1 kategori aktif");
  const ref = state.transactions.filter(t => t.categoryId === catId).length;
  if (ref > 0) {
    window.AppSheet.confirm({
      title: "Arsipkan Kategori",
      message: `Kategori "${c.name}" dipakai ${ref} transaksi. Arsipkan agar riwayat transaksi tetap aman?`,
      confirmLabel: "Arsipkan",
      danger: false,
      onConfirm: () => { c.archived = true; saveState(); renderCategoryManager(); renderAll(); toast("Kategori diarsipkan"); }
    });
  } else {
    window.AppSheet.confirm({
      title: "Hapus Kategori",
      message: `Hapus kategori "${c.name}" secara permanen?`,
      confirmLabel: "Hapus",
      danger: true,
      onConfirm: () => { state.categories = state.categories.filter(x => x.id !== catId); saveState(); renderCategoryManager(); renderAll(); toast("Kategori dihapus"); }
    });
  }
}
function restoreCategory(catId) { const c = state.categories.find(x => x.id === catId); if (c) { c.archived = false; saveState(); renderCategoryManager(); renderAll(); } }
function addSubcategory(catId) {
  const c = state.categories.find(x => x.id === catId); if (!c) return;
  subcatDialogState = { mode: "add", catId, subId: null };
  document.getElementById("subcatFormTitle").textContent = `Sub-kategori — ${c.name}`;
  document.getElementById("scName").value = "";
  window.SheetStack.open("subcatFormModal");
  setTimeout(() => document.getElementById("scName").focus(), 140);
}
function renameSubcategory(catId, subId) {
  const c = state.categories.find(x => x.id === catId), sc = c?.subcategories?.find(x => x.id === subId); if (!sc) return;
  subcatDialogState = { mode: "rename", catId, subId };
  document.getElementById("subcatFormTitle").textContent = "Ubah Sub-kategori";
  document.getElementById("scName").value = sc.name;
  window.SheetStack.open("subcatFormModal");
  setTimeout(() => document.getElementById("scName").focus(), 140);
}
function saveSubcategoryDialog() {
  if (!subcatDialogState) return;
  const name = document.getElementById("scName").value.trim();
  if (!name) return toast("Nama sub-kategori wajib diisi");
  const c = state.categories.find(x => x.id === subcatDialogState.catId); if (!c) return;
  c.subcategories = c.subcategories || [];
  if (subcatDialogState.mode === "add") {
    if (c.subcategories.some(sc => sc.name.toLowerCase() === name.toLowerCase() && !sc.archived)) return toast("Sub-kategori sudah ada");
    c.subcategories.push({ id: `sub_${Date.now()}`, name, archived: false });
    expandedCatIds.add(c.id);
    toast("Sub-kategori ditambahkan ✓");
  } else {
    const sc = c.subcategories.find(x => x.id === subcatDialogState.subId);
    if (sc) {
      const old = sc.name; sc.name = name;
      state.transactions.forEach(t => { if (t.categoryId === c.id && t.subcat === old) t.subcat = name; });
      if (state.smartDefaults?.lastSubcategoryByCategory?.[c.id] === old) state.smartDefaults.lastSubcategoryByCategory[c.id] = name;
      toast("Sub-kategori diperbarui ✓");
    }
  }
  saveState(); closeSingleModal("subcatFormModal"); renderCategoryManager(); renderAll();
}
function deleteOrArchiveSubcategory(catId, subId) {
  const c = state.categories.find(x => x.id === catId), sc = c?.subcategories?.find(x => x.id === subId); if (!sc) return;
  const ref = state.transactions.filter(t => t.categoryId === catId && t.subcat === sc.name).length;
  const finish = () => {
    if (state.smartDefaults?.lastSubcategoryByCategory?.[catId] === sc.name) delete state.smartDefaults.lastSubcategoryByCategory[catId];
    saveState(); renderCategoryManager();
  };
  if (ref > 0) {
    window.AppSheet.confirm({
      title: "Arsipkan Sub-kategori",
      message: `Sub-kategori "${sc.name}" dipakai ${ref} transaksi. Arsipkan?`,
      confirmLabel: "Arsipkan",
      danger: false,
      onConfirm: () => { sc.archived = true; finish(); }
    });
  } else {
    window.AppSheet.confirm({
      title: "Hapus Sub-kategori",
      message: `Hapus sub-kategori "${sc.name}" permanen?`,
      confirmLabel: "Hapus",
      danger: true,
      onConfirm: () => { c.subcategories = c.subcategories.filter(x => x.id !== subId); finish(); }
    });
  }
}

function openRecurringModal() {
  document.getElementById("rPocket").innerHTML = state.pockets.filter(p => !p.archived).map(p => `<option value="${p.id}">${escapeHtml(p.name)}</option>`).join("");
  document.getElementById("rTitle").value = ""; document.getElementById("rAmount").value = "";
  window.SheetStack.open("recModal");
}
function saveRecurring() {
  const title = document.getElementById("rTitle").value.trim(), amount = parseRawAmount(document.getElementById("rAmount").value, false);
  if (!title || amount <= 0) return toast("Lengkapi nama & nominal");
  state.recurring.push({ id: `r_${Date.now()}`, title, amount, day: Math.max(1, Math.min(28, Number(document.getElementById("rDay").value) || 1)), pocketId: document.getElementById("rPocket").value });
  saveState(); closeSingleModal("recModal"); renderAll(); toast("Jadwal tagihan disimpan ✓");
}
function payRecurring(id) {
  const r = state.recurring.find(x => x.id === id); if (!r) return;
  const now = new Date();
  state.transactions.unshift({ id: `tx_${Date.now()}`, type: "expense", amount: r.amount, pocketId: r.pocketId, toPocketId: null, categoryId: "c_bill", date: localDateIso(now), time: localTimeHm(now), timestampEpochMs: now.getTime(), subcat: "Tagihan Rutin", note: r.title, tags: ["#rutin"] });
  saveState(); renderAll(); toast(`Tagihan "${r.title}" tercatat ✓`);
}
function openDebtModal() { document.getElementById("dPerson").value = ""; document.getElementById("dAmount").value = ""; document.getElementById("dNote").value = ""; window.SheetStack.open("debtModal"); }
function saveDebt() {
  const person = document.getElementById("dPerson").value.trim(), amount = parseRawAmount(document.getElementById("dAmount").value, false);
  if (!person || amount <= 0) return toast("Lengkapi nama & nominal");
  state.debts.unshift({ id: `d_${Date.now()}`, type: document.getElementById("dType").value, person, amount, note: document.getElementById("dNote").value.trim(), paid: false });
  saveState(); closeSingleModal("debtModal"); renderAll(); toast("Utang/piutang dicatat ✓");
}
function settleDebt(id) {
  const d = state.debts.find(x => x.id === id); if (!d || d.paid) return;
  d.paid = true;
  const now = new Date(), pId = state.pockets.find(p => !p.archived)?.id || "p_cash";
  state.transactions.unshift({ id: `tx_${Date.now()}`, type: d.type === "receivable" ? "income" : "expense", amount: d.amount, pocketId: pId, toPocketId: null, categoryId: d.type === "receivable" ? "c_other_i" : "c_other_e", date: localDateIso(now), time: localTimeHm(now), timestampEpochMs: now.getTime(), subcat: "", note: `Pelunasan ${d.type === "receivable" ? "piutang" : "utang"} (${d.person})`, tags: ["#pelunasan"] });
  saveState(); renderAll(); toast("Dilunasi & saldo diperbarui ✓");
}

function switchTab(tab) {
  currentTab = tab;
  document.querySelectorAll(".page").forEach(p => p.classList.remove("active"));
  document.getElementById("page-" + tab).classList.add("active");
  document.querySelectorAll(".nav-btn").forEach(b => b.classList.toggle("active", b.dataset.tab === tab));
  // [6] + T12: Hide timeframe bar on Kantong & Atur tabs; hide FAB on Atur tab so nothing overlaps
  document.getElementById("timeframeShell").classList.toggle("hidden", tab === "pockets" || tab === "settings");
  const fabEl = document.querySelector(".fab");
  if (fabEl) fabEl.style.display = tab === "settings" ? "none" : "flex";
  document.getElementById("headerPeriodLabel").textContent = formatFullIndonesianDate(nativeTodayIso || localDateIso());
  window.scrollTo({ top: 0, behavior: "smooth" });
}

function closeSingleModal(id) { window.SheetStack.close(id); }
function closeTopSheet() { window.SheetStack.pop("close_btn"); }
function closeModals() {
  clearInterval(reminderCountdownTimer);
  window.SheetStack.closeAll("close_all");
}

window.dompetkuHandleBack = function () {
  if (document.getElementById("pinOverlay").classList.contains("show")) {
    if (pinFlow && pinFlow !== "unlock" && pinFlow !== "migrate_verify") { closePinOverlay(); return true; }
    return true;
  }
  if (window.SheetStack.size() > 0) {
    window.SheetStack.pop("back");
    return true;
  }
  if (currentTab !== "dashboard") { switchTab("dashboard"); return true; }
  return false;
};

function hydrateFoundationIcons() {
  const logo = document.getElementById("brandLogoSlot");
  if (logo && window.DompetKuIcons) logo.innerHTML = window.DompetKuIcons.renderBrandMark(22);
  const bell = document.getElementById("btnReminderIco");
  if (bell) bell.innerHTML = ico("bell", 19);
  document.querySelectorAll("[data-navico]").forEach(el => { el.innerHTML = ico(el.getAttribute("data-navico"), 20); });
  document.querySelectorAll("[data-setico]").forEach(el => { el.innerHTML = ico(el.getAttribute("data-setico"), 18); });
}

function applyTheme() {
  document.body.classList.toggle("dark", !!state.settings.dark);
  document.getElementById("btnTheme").innerHTML = ico(state.settings.dark ? "sun" : "moon", 19);
  if (window.AndroidBridge && window.AndroidBridge.setStatusBarDark) window.AndroidBridge.setStatusBarDark(!!state.settings.dark);
}

function loadDemoData(ask = false) {
  const exec = () => {
    state = createDemoState(); saveState(); applyTheme(); window.DompetKuCharts.invalidateCache(); renderAll(); toast("Data demo dimuat");
  };
  if (!ask) { exec(); return; }
  window.AppSheet.confirm({
    title: "Muat Data Demo",
    message: "Data saat ini akan diganti dengan data demo contoh.",
    confirmLabel: "Muat Demo",
    danger: true,
    onConfirm: exec
  });
}
function clearAllData() {
  window.AppSheet.confirm({
    title: "Mulai dari Nol",
    message: "Hapus semua transaksi, tagihan berulang, utang/piutang, dan reset saldo awal semua kantong ke Rp 0?",
    confirmLabel: "Reset Semua",
    danger: true,
    onConfirm: () => {
      state.transactions = []; state.debts = []; state.recurring = [];
      state.pockets.forEach(p => { p.initialBalance = 0; });
      saveState(); window.DompetKuCharts.invalidateCache(); renderAll(); toast("Semua data direset ke nol");
    }
  });
}

/* ==================== NATIVE ANDROID EVENT CALLBACKS ==================== */
window.onNativeDateRollover = function (info) { if (info && info.todayIso) nativeTodayIso = info.todayIso; renderAll(); };
window.onBalanceVisibilityReset = function (info) {
  balanceVisible = !!(info && info.visible);
  renderBalanceVisibilityUI(false);
};
window.onDeepLinkOpenAddTx = function () { openTxModal(); };
window.onLocalBackupDone = function (res) {
  if (res && res.ok) { state.backupMeta = state.backupMeta || {}; state.backupMeta.lastLocalBackupAt = res.timestamp || Date.now(); saveState(); renderSettings(); }
};
window.onDriveOperationResult = function (res) {
  if (!res) return;
  if (res.ok && res.action === "backup") {
    state.backupMeta = state.backupMeta || {};
    state.backupMeta.lastDriveBackupAt = res.timestamp || Date.now();
    saveState(); renderSettings();
  } else if (!res.ok && res.diagnostic) {
    openDriveDiagModal(res.diagnostic);
  }
};
window.onDriveSignOutDone = function (res) {
  if (res && res.ok && window.SheetStack.isOpen("driveDiagModal")) {
    window.SheetStack.close("driveDiagModal");
  }
};
window.onBackupRestoreCandidate = function (res) {
  if (!res) return;
  if (!res.ok) {
    if (res.diagnostic) openDriveDiagModal(res.diagnostic);
    return;
  }
  pendingRestoreCandidate = res;
  const srcLabel = res.source === "drive" ? "Google Drive" : "Penyimpanan Lokal";
  const timeStr = res.exportedAtEpochMs ? formatEpochReadable(res.exportedAtEpochMs) : "Tidak tercatat (v1)";
  document.getElementById("restoreSummaryBox").innerHTML =
    `Sumber: <b>${srcLabel}</b>${res.fileName ? ` (${escapeHtml(res.fileName)})` : ""}<br/>` +
    `Jumlah Transaksi: <b>${res.transactionCount} transaksi</b><br/>` +
    `Skema Backup: <b>v${res.sourceSchemaVersion}</b> (ditingkatkan ke v4)<br/>` +
    `Waktu Backup: <b>${timeStr}</b>`;
  window.SheetStack.open("restoreModal");
};
window.onPinDeviceCredentialRecovery = function (res) {
  if (res && res.ok) { closePinOverlay(); renderSettings(); }
};
window.onExportDone = function () {};
window.onNotificationPermissionResult = function () {};

/* ==================== EVENT WIRING & BOOTSTRAP ==================== */
function initEvents() {
  document.getElementById("btnTheme").onclick = () => {
    state.settings.dark = !state.settings.dark; saveState(); applyTheme();
    window.DompetKuCharts.invalidateCache(); renderAll();
  };
  document.getElementById("btnOpenReminder").onclick = openReminderModal;
  document.getElementById("btnToggleBalance").onclick = (ev) => toggleBalanceVisibilityUI(ev);

  // R5: Tapping Total Saldo Aktif card navigates to Kantong tab (eye button stops propagation)
  const heroCard = document.getElementById("heroBalanceCard");
  if (heroCard) {
    heroCard.addEventListener("click", (ev) => {
      if (ev.target && ev.target.closest && ev.target.closest("#btnToggleBalance")) return;
      switchTab("pockets");
    });
    heroCard.addEventListener("keydown", (ev) => {
      if (ev.key === "Enter" || ev.key === " ") { ev.preventDefault(); switchTab("pockets"); }
    });
  }

  // R7: Swipe synchronization for Top Pengeluaran <-> Top Pemasukan 2-page pager
  const topTrack = document.getElementById("topCatPagerTrack");
  if (topTrack) {
    let topScrollTimer = null;
    topTrack.addEventListener("scroll", () => {
      clearTimeout(topScrollTimer);
      topScrollTimer = setTimeout(() => {
        if (topTrack.clientWidth > 0) {
          const idx = Math.round(topTrack.scrollLeft / topTrack.clientWidth);
          if ((idx === 0 || idx === 1) && idx !== topCatActivePage) {
            topCatActivePage = idx;
            updateTopCatHeader(true);
          }
        }
      }, 60);
    }, { passive: true });
  }

  document.querySelectorAll("#periodBar .chip").forEach(btn => {
    btn.onclick = () => {
      currentPeriod = btn.dataset.period; periodStepOffset = 0; activeInsightIndex = 0;
      state.settings.lastTimeframe = currentPeriod;
      if (currentPeriod === "custom" && (!state.customTimeframes || !state.customTimeframes.length)) {
        openCustomTfManagerModal(true);
      }
      saveState();
      renderAll();
    };
  });
  document.getElementById("btnPrevPeriod").onclick = () => { periodStepOffset--; activeInsightIndex = 0; renderAll(); };
  document.getElementById("btnNextPeriod").onclick = () => { periodStepOffset++; activeInsightIndex = 0; renderAll(); };
  document.getElementById("btnResetToday").onclick = () => { periodStepOffset = 0; activeInsightIndex = 0; renderAll(); };

  document.querySelectorAll("#dashChartTabs .chip").forEach(btn => {
    btn.onclick = () => {
      dashChartType = btn.dataset.chart;
      document.querySelectorAll("#dashChartTabs .chip").forEach(b => b.classList.toggle("active", b === btn));
      const pair = resolveRangePair(currentPeriod, periodStepOffset);
      renderChartInto(document.getElementById("dashChartBox"), dashChartType, getTransactionsInRange(pair.current), pair.current);
    };
  });

  document.querySelectorAll("#txTypeTabs .type-tab, #btnTypeInvest").forEach(btn => {
    btn.onclick = () => { selectedTxType = btn.dataset.type; applyTxTypeThemeAndFields(null, null); saveFormDraft(); };
  });

  attachLiveIdrInput(document.getElementById("txAmount"), () => selectedTxType === "adjustment", () => { clearTxErrors(); saveFormDraft(); });
  attachLiveIdrInput(document.getElementById("ebNewBalance"), true, updateEditBalancePreview);
  /* budget inputs attached dynamically per category card in renderBudgetModalFields */
  attachLiveIdrInput(document.getElementById("pInit"), true, () => syncSignedFieldVisual(document.getElementById("pInit"), "btnPInitSignToggle"));
  attachLiveIdrInput(document.getElementById("rAmount"), false);
  attachLiveIdrInput(document.getElementById("dAmount"), false);

  document.getElementById("txCategory").onchange = (e) => { populateSubcategoryDropdown(e.target.value, null); saveFormDraft(); };
  ["txDate", "txTime", "txSubcategory", "txPocket", "txToPocket", "txInvDir", "txNote", "txTags"].forEach(id => {
    document.getElementById(id).addEventListener("change", saveFormDraft);
  });

  /* T8: budget modal is Monthly-only; no multi-timeframe tabs */

  document.querySelectorAll("#exportTfTabs .chip").forEach(btn => {
    btn.onclick = () => {
      exportTimeframe = btn.dataset.etf;
      fillExportDatesForPreset(exportTimeframe);
      updateExportSheetUI();
    };
  });
  ["exportStartDate", "exportEndDate"].forEach(id => {
    document.getElementById(id).addEventListener("change", () => {
      exportMatchedPresetLabel = "";
      updateExportSheetUI();
    });
  });
  document.getElementById("exportCatFilter").addEventListener("change", updateExportSheetUI);

  document.getElementById("txSearch").oninput = () => renderTransactions(resolveRangePair().current);
  document.getElementById("txTypeFilter").onchange = () => renderTransactions(resolveRangePair().current);
  window.AppSheet.initAll();
}

if (window.AndroidBridge && window.AndroidBridge.getBootstrapConfigJson) {
  try {
    bootstrapCfg = JSON.parse(window.AndroidBridge.getBootstrapConfigJson());
    if (bootstrapCfg && bootstrapCfg.todayIso) nativeTodayIso = bootstrapCfg.todayIso;
  } catch (_) {}
}
hydrateFoundationIcons();
loadState();
balanceVisible = state.settings.hideBalance === false;
currentPeriod = state.settings.lastTimeframe || "daily";
activeCustomTfId = state.settings.lastCustomTimeframeId || (state.customTimeframes?.[0]?.id || "");
applyTheme();
loadActiveReminders();
initPinLockOnLaunch();
initEvents();
renderAll();
try { if (sessionStorage.getItem(DRAFT_KEY)) openTxModal(null, true); } catch (_) {}
