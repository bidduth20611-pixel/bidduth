import { createInitialSeedData } from './seed-data.js';
import {
  toBnDigits,
  formatTaka,
  formatDateBn,
  escapeHtml,
  buildCashMemoHtml,
  buildCustomerStatementHtml,
  buildSummaryReportHtml
} from './print-templates.js';
import {
  isConfigReady,
  initFirebaseCloud,
  signInWithGoogleCloud,
  signOutGoogleCloud,
  uploadAllToCloud,
  downloadAllFromCloud
} from './cloud-sync.js';

const STORAGE_FALLBACK_KEY = 'bakir_khata_desktop_db_v4';

let state = createInitialSeedData();
let selectedCustomerId = null;
let activeTab = 'dashboard';
let cloudUser = null;
let firebaseCfg = null;

// ========================
// Helpers & Persistence
// ========================
function nextId(list) {
  return list.reduce((max, item) => Math.max(max, Number(item.id) || 0), 0) + 1;
}

function todayDateInputValue() {
  const d = new Date();
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

function dateInputToMillis(str) {
  if (!str) return Date.now();
  const [y, m, d] = str.split('-').map(Number);
  return new Date(y, (m || 1) - 1, d || 1, 12, 0, 0).getTime();
}

function isSameDay(ms, refDate = new Date()) {
  const d = new Date(ms);
  return (
    d.getFullYear() === refDate.getFullYear() &&
    d.getMonth() === refDate.getMonth() &&
    d.getDate() === refDate.getDate()
  );
}

function isSameMonth(ms, refDate = new Date()) {
  const d = new Date(ms);
  return d.getFullYear() === refDate.getFullYear() && d.getMonth() === refDate.getMonth();
}

function showToast(msg) {
  const el = document.getElementById('toast');
  el.textContent = msg;
  el.classList.add('show');
  clearTimeout(showToast._t);
  showToast._t = setTimeout(() => el.classList.remove('show'), 2800);
}

async function persistState() {
  try {
    localStorage.setItem(STORAGE_FALLBACK_KEY, JSON.stringify(state));
  } catch (_) {}
  if (window.desktopAPI) {
    await window.desktopAPI.saveDb(state);
  }
}

async function loadState() {
  let loaded = null;
  if (window.desktopAPI) {
    loaded = await window.desktopAPI.loadDb();
    const dbPath = await window.desktopAPI.getDbPath();
    document.getElementById('localDbPathBox').textContent = `লোকাল ডাটাবেস ফাইল: ${dbPath}`;
  } else {
    document.getElementById('localDbPathBox').textContent = 'ব্রাউজার লোকাল স্টোরেজ মোড চালু আছে।';
  }
  if (!loaded) {
    try {
      const raw = localStorage.getItem(STORAGE_FALLBACK_KEY);
      if (raw) loaded = JSON.parse(raw);
    } catch (_) {}
  }
  if (loaded && Array.isArray(loaded.customers)) {
    state = {
      schemaVersion: 4,
      shopProfile: {
        shopName: 'স্বপ্ন কম্পিউটার এন্ড ফটোকপি',
        ownerName: '',
        phone: '',
        address: '',
        printMode: 'a4',
        ...(loaded.shopProfile || {})
      },
      customers: loaded.customers || [],
      products: loaded.products || [],
      transactions: loaded.transactions || [],
      cashSales: loaded.cashSales || []
    };
  } else {
    state = createInitialSeedData();
    await persistState();
  }
}

function getCustomerTotals(customerId) {
  let credit = 0;
  let payment = 0;
  for (const t of state.transactions) {
    if (Number(t.customerId) !== Number(customerId)) continue;
    if (t.type === 'CREDIT') credit += Number(t.amount) || 0;
    else if (t.type === 'PAYMENT') payment += Number(t.amount) || 0;
  }
  return { totalCredit: credit, totalPayment: payment, due: credit - payment };
}

function getCustomersSortedByDue(query = '') {
  const q = query.trim().toLowerCase();
  return state.customers
    .map((c) => ({ ...c, ...getCustomerTotals(c.id) }))
    .filter((c) => !q || c.name.toLowerCase().includes(q) || String(c.phone || '').toLowerCase().includes(q))
    .sort((a, b) => b.due - a.due || a.name.localeCompare(b.name));
}

function computeStats(range = 'today') {
  const match = (ms) => (range === 'today' ? isSameDay(ms) : range === 'month' ? isSameMonth(ms) : true);
  let credit = 0;
  let payment = 0;
  let cashSale = 0;
  let profit = 0;

  for (const t of state.transactions) {
    if (!match(t.dateMillis)) continue;
    if (t.type === 'CREDIT') {
      credit += Number(t.amount) || 0;
      profit += Number(t.profit) || 0;
    } else {
      payment += Number(t.amount) || 0;
    }
  }
  for (const s of state.cashSales) {
    if (!match(s.dateMillis)) continue;
    cashSale += Number(s.totalAmount) || 0;
    profit += Number(s.profit) || 0;
  }

  let totalDue = 0;
  for (const c of state.customers) {
    const { due } = getCustomerTotals(c.id);
    if (due > 0) totalDue += due;
  }
  const stockValue = state.products.reduce(
    (sum, p) => sum + (Number(p.purchasePrice) || 0) * (Number(p.stockQuantity) || 0),
    0
  );

  return { credit, payment, cashSale, profit, totalDue, stockValue };
}

// ========================
// Rendering Functions
// ========================
function renderHeader() {
  const sp = state.shopProfile;
  document.getElementById('headerShopName').textContent = sp.shopName || 'বাকীর খাতা';
  const parts = [formatDateBn(Date.now())];
  if (sp.ownerName) parts.push(`প্রোঃ ${sp.ownerName}`);
  if (sp.phone) parts.push(`মোবাইল: ${toBnDigits(sp.phone)}`);
  if (sp.address) parts.push(sp.address);
  document.getElementById('headerShopMeta').textContent = parts.join(' • ');
}

function renderDashboard() {
  const st = computeStats('today');
  const kpiHtml = `
    <div class="kpi-card red">
      <div class="kpi-label">সর্বমোট বাকি (পাওনা)</div>
      <div class="kpi-value">${formatTaka(st.totalDue)}</div>
      <div class="kpi-sub">মোট কাস্টমার: ${toBnDigits(state.customers.length)} জন</div>
    </div>
    <div class="kpi-card">
      <div class="kpi-label">আজকের নগদ বিক্রি</div>
      <div class="kpi-value">${formatTaka(st.cashSale)}</div>
      <div class="kpi-sub">নগদ ক্যাশ ইন</div>
    </div>
    <div class="kpi-card amber">
      <div class="kpi-label">আজকের বাকি দিলাম</div>
      <div class="kpi-value">${formatTaka(st.credit)}</div>
      <div class="kpi-sub">আজকের বাকি আদায়: ${formatTaka(st.payment)}</div>
    </div>
    <div class="kpi-card green">
      <div class="kpi-label">আজকের মোট লাভ</div>
      <div class="kpi-value">${formatTaka(st.profit)}</div>
      <div class="kpi-sub">নগদ ও বাকি বিক্রি মিলিয়ে</div>
    </div>
    <div class="kpi-card teal">
      <div class="kpi-label">মোট স্টকের মূল্য</div>
      <div class="kpi-value">${formatTaka(st.stockValue)}</div>
      <div class="kpi-sub">মোট পণ্য: ${toBnDigits(state.products.length)} টি</div>
    </div>
  `;
  document.getElementById('dashboardKpiGrid').innerHTML = kpiHtml;

  const topDue = getCustomersSortedByDue().filter((c) => c.due > 0).slice(0, 6);
  document.getElementById('dashboardTopDueList').innerHTML =
    topDue.length === 0
      ? '<p class="muted">বর্তমানে কারও কাছে কোনো বাকি নেই 🎉</p>'
      : topDue
          .map(
            (c) => `
          <div class="mini-item" data-open-customer="${c.id}">
            <div>
              <strong>${escapeHtml(c.name)}</strong>
              <div class="muted">${escapeHtml(toBnDigits(c.phone || 'ফোন নেই'))}</div>
            </div>
            <strong style="color:var(--danger);font-size:17px;">${formatTaka(c.due)}</strong>
          </div>`
          )
          .join('');

  const lowStock = state.products.filter((p) => Number(p.stockQuantity) <= Number(p.lowStockThreshold || 5));
  document.getElementById('dashboardLowStockList').innerHTML =
    lowStock.length === 0
      ? '<p class="muted">সব পণ্যের পর্যাপ্ত স্টক রয়েছে ✅</p>'
      : lowStock
          .map(
            (p) => `
          <div class="mini-item" data-jump="stock">
            <div>
              <strong>${escapeHtml(p.name)}</strong>
              <div class="muted">বিক্রয় দর: ${formatTaka(p.sellingPrice)}</div>
            </div>
            <span class="badge badge-red">বাকি আছে: ${toBnDigits(p.stockQuantity)} ${escapeHtml(p.unit)}</span>
          </div>`
          )
          .join('');
}

function renderCustomers() {
  const q = document.getElementById('customerSearchInput').value || '';
  const list = getCustomersSortedByDue(q);
  const container = document.getElementById('customerListContainer');

  if (list.length === 0) {
    container.innerHTML = '<div class="empty-state"><p>কোনো কাস্টমার পাওয়া যায়নি।</p></div>';
  } else {
    container.innerHTML = list
      .map(
        (c) => `
        <div class="customer-row ${c.id === selectedCustomerId ? 'selected' : ''}" data-select-customer="${c.id}">
          <div>
            <div class="customer-row-name">${escapeHtml(c.name)}</div>
            <div class="customer-row-phone">${escapeHtml(toBnDigits(c.phone || 'নম্বর নেই'))}${c.address ? ' • ' + escapeHtml(c.address) : ''}</div>
          </div>
          <div class="customer-row-due ${c.due <= 0 ? 'clear' : ''}">
            ${c.due > 0 ? formatTaka(c.due) : 'পরিশোধ'}
          </div>
        </div>`
      )
      .join('');
  }
  renderCustomerDetail();
}

function renderCustomerDetail() {
  const pane = document.getElementById('customerDetailPane');
  const customer = state.customers.find((c) => c.id === selectedCustomerId);
  if (!customer) {
    pane.innerHTML = `
      <div class="empty-state">
        <div class="empty-emoji">📒</div>
        <h3>একজন কাস্টমার নির্বাচন করুন</h3>
        <p>বাম পাশের তালিকা থেকে কাস্টমারের ওপর ক্লিক করলে তার বাকি/জমা ও সম্পূর্ণ লেনদেন ইতিহাস দেখা যাবে।</p>
      </div>`;
    return;
  }

  const { totalCredit, totalPayment, due } = getCustomerTotals(customer.id);
  const txns = state.transactions
    .filter((t) => Number(t.customerId) === Number(customer.id))
    .sort((a, b) => b.dateMillis - a.dateMillis || b.id - a.id);

  pane.innerHTML = `
    <div class="detail-banner">
      <div>
        <h2 style="font-size:23px;">${escapeHtml(customer.name)}</h2>
        <div style="opacity:0.9;font-size:14px;">
          📞 ${escapeHtml(toBnDigits(customer.phone || 'নম্বর নেই'))}
          ${customer.address ? ` • 📍 ${escapeHtml(customer.address)}` : ''}
        </div>
        <div style="margin-top:6px;font-size:13px;opacity:0.9;">
          মোট বাকি: ${formatTaka(totalCredit)} • মোট জমা: ${formatTaka(totalPayment)}
        </div>
      </div>
      <div style="text-align:right;">
        <div style="font-size:13px;opacity:0.9;">বর্তমান পাওনা</div>
        <div class="detail-due-amount">${formatTaka(Math.max(0, due))}</div>
      </div>
    </div>

    <div class="detail-action-bar">
      <button class="btn btn-danger btn-lg" id="btnAddCredit">➕ বাকি দিলাম</button>
      <button class="btn btn-primary btn-lg" id="btnAddPayment">✅ টাকা পেলাম</button>
      <button class="btn btn-whatsapp" id="btnWhatsappRemind">💬 হোয়াটসঅ্যাপে তাগাদা</button>
      <button class="btn btn-outline" id="btnPrintCustA4">🖨️ বিবরণী প্রিন্ট</button>
      <button class="btn btn-outline" id="btnSaveCustPdf">📄 PDF</button>
      <button class="btn btn-ghost" id="btnEditCust">✏️ এডিট</button>
      <button class="btn btn-danger-outline btn-sm" id="btnDeleteCust">🗑️ মুছুন</button>
    </div>

    <div class="table-wrap">
      <table class="data-table">
        <thead>
          <tr>
            <th>তারিখ</th>
            <th>ধরন</th>
            <th>পণ্য ও নোট</th>
            <th class="num">টাকা</th>
            <th>মুছুন</th>
          </tr>
        </thead>
        <tbody>
          ${
            txns.length === 0
              ? '<tr><td colspan="5" style="text-align:center;color:var(--muted);">এখনো কোনো লেনদেন যুক্ত হয়নি।</td></tr>'
              : txns
                  .map(
                    (t) => `
                  <tr>
                    <td>${formatDateBn(t.dateMillis)}</td>
                    <td><span class="badge ${t.type === 'CREDIT' ? 'badge-red' : 'badge-green'}">${t.type === 'CREDIT' ? 'বাকি দিলাম' : 'টাকা পেলাম'}</span></td>
                    <td>${escapeHtml([t.productName ? `${t.productName} (${toBnDigits(t.quantity || '')} ${t.unit || ''})` : '', t.note].filter(Boolean).join(' • ') || '—')}</td>
                    <td class="num" style="font-weight:800;color:${t.type === 'CREDIT' ? 'var(--danger)' : 'var(--primary)'};">${formatTaka(t.amount)}</td>
                    <td><button class="btn btn-sm btn-danger-outline" data-delete-txn="${t.id}">✕</button></td>
                  </tr>`
                  )
                  .join('')
          }
        </tbody>
      </table>
    </div>
  `;

  document.getElementById('btnAddCredit').onclick = () => openTxnModal(customer, 'CREDIT');
  document.getElementById('btnAddPayment').onclick = () => openTxnModal(customer, 'PAYMENT');
  document.getElementById('btnWhatsappRemind').onclick = () => openWhatsAppReminder(customer, due);
  document.getElementById('btnPrintCustA4').onclick = () => printCustomerStatement(customer, txns, due, false);
  document.getElementById('btnSaveCustPdf').onclick = () => printCustomerStatement(customer, txns, due, true);
  document.getElementById('btnEditCust').onclick = () => openCustomerModal(customer);
  document.getElementById('btnDeleteCust').onclick = async () => {
    if (!confirm(`"${customer.name}" এবং তার সব লেনদেন মুছে ফেলবেন?`)) return;
    state.customers = state.customers.filter((c) => c.id !== customer.id);
    state.transactions = state.transactions.filter((t) => Number(t.customerId) !== Number(customer.id));
    selectedCustomerId = null;
    await persistState();
    renderAll();
    showToast('কাস্টমার মুছে ফেলা হয়েছে।');
  };
}

function renderCashSaleTab() {
  const select = document.getElementById('csProductSelect');
  const prev = select.value;
  select.innerHTML =
    '<option value="">-- কাস্টম / স্টক ছাড়া পণ্য --</option>' +
    state.products
      .map(
        (p) =>
          `<option value="${p.id}">${escapeHtml(p.name)} — ${formatTaka(p.sellingPrice)} (স্টক: ${toBnDigits(p.stockQuantity)} ${escapeHtml(p.unit)})</option>`
      )
      .join('');
  select.value = prev;

  const todayTotal = state.cashSales
    .filter((s) => isSameDay(s.dateMillis))
    .reduce((sum, s) => sum + (Number(s.totalAmount) || 0), 0);
  document.getElementById('cashSaleTodaySummary').textContent = `আজকে নগদ: ${formatTaka(todayTotal)}`;

  const tbody = document.getElementById('cashSaleTableBody');
  const sorted = [...state.cashSales].sort((a, b) => b.dateMillis - a.dateMillis || b.id - a.id);
  tbody.innerHTML =
    sorted.length === 0
      ? '<tr><td colspan="6" style="text-align:center;color:var(--muted);">কোনো নগদ বিক্রি নেই।</td></tr>'
      : sorted
          .map(
            (s) => `
          <tr>
            <td>${formatDateBn(s.dateMillis)}</td>
            <td>
              <strong>${escapeHtml(s.productName)}</strong>
              ${s.customerName ? `<div class="muted">${escapeHtml(s.customerName)}</div>` : ''}
            </td>
            <td>${toBnDigits(s.quantity)} ${escapeHtml(s.unit)}</td>
            <td class="num"><strong>${formatTaka(s.totalAmount)}</strong></td>
            <td class="num" style="color:var(--primary);">${formatTaka(s.profit)}</td>
            <td>
              <button class="btn btn-sm btn-outline" data-print-sale="${s.id}" title="প্রিন্ট">🖨️</button>
              <button class="btn btn-sm btn-ghost" data-pdf-sale="${s.id}" title="PDF সেভ">📄</button>
            </td>
          </tr>`
          )
          .join('');
}

function renderStockTab() {
  const q = (document.getElementById('stockSearchInput').value || '').trim().toLowerCase();
  const filtered = state.products.filter((p) => !q || p.name.toLowerCase().includes(q));
  const totalVal = state.products.reduce(
    (s, p) => s + (Number(p.purchasePrice) || 0) * (Number(p.stockQuantity) || 0),
    0
  );
  document.getElementById('stockSummaryText').textContent = `মোট পণ্য: ${toBnDigits(state.products.length)} টি • মোট স্টক মূল্য: ${formatTaka(totalVal)}`;

  const tbody = document.getElementById('stockTableBody');
  tbody.innerHTML =
    filtered.length === 0
      ? '<tr><td colspan="7" style="text-align:center;color:var(--muted);">কোনো পণ্য পাওয়া যায়নি।</td></tr>'
      : filtered
          .map((p) => {
            const val = (Number(p.purchasePrice) || 0) * (Number(p.stockQuantity) || 0);
            const isLow = Number(p.stockQuantity) <= Number(p.lowStockThreshold || 5);
            return `
            <tr>
              <td><strong>${escapeHtml(p.name)}</strong></td>
              <td class="num">${formatTaka(p.purchasePrice)}</td>
              <td class="num">${formatTaka(p.sellingPrice)}</td>
              <td class="num"><strong>${toBnDigits(p.stockQuantity)} ${escapeHtml(p.unit)}</strong></td>
              <td class="num">${formatTaka(val)}</td>
              <td><span class="badge ${isLow ? 'badge-red' : 'badge-green'}">${isLow ? 'স্টক কম' : 'পর্যাপ্ত'}</span></td>
              <td>
                <button class="btn btn-sm btn-emerald" data-restock-prod="${p.id}">+স্টক</button>
                <button class="btn btn-sm btn-outline" data-edit-prod="${p.id}">এডিট</button>
                <button class="btn btn-sm btn-danger-outline" data-del-prod="${p.id}">✕</button>
              </td>
            </tr>`;
          })
          .join('');
}

function renderReportsTab() {
  const range = document.getElementById('reportRangeSelect').value || 'today';
  const st = computeStats(range);
  document.getElementById('reportKpiGrid').innerHTML = `
    <div class="kpi-card red"><div class="kpi-label">বাকি দিলাম</div><div class="kpi-value">${formatTaka(st.credit)}</div></div>
    <div class="kpi-card green"><div class="kpi-label">বাকি আদায়</div><div class="kpi-value">${formatTaka(st.payment)}</div></div>
    <div class="kpi-card"><div class="kpi-label">নগদ বিক্রি</div><div class="kpi-value">${formatTaka(st.cashSale)}</div></div>
    <div class="kpi-card teal"><div class="kpi-label">মোট লাভ</div><div class="kpi-value">${formatTaka(st.profit)}</div></div>
  `;

  const dueRows = getCustomersSortedByDue().filter((c) => c.due > 0);
  document.getElementById('reportDueTableBody').innerHTML =
    dueRows.length === 0
      ? '<tr><td colspan="6" style="text-align:center;color:var(--muted);">কোনো বাকি কাস্টমার নেই।</td></tr>'
      : dueRows
          .map(
            (r) => `
          <tr>
            <td><strong>${escapeHtml(r.name)}</strong></td>
            <td>${escapeHtml(toBnDigits(r.phone || '—'))}</td>
            <td>${escapeHtml(r.address || '—')}</td>
            <td class="num">${formatTaka(r.totalCredit)}</td>
            <td class="num">${formatTaka(r.totalPayment)}</td>
            <td class="num" style="color:var(--danger);font-weight:800;">${formatTaka(r.due)}</td>
          </tr>`
          )
          .join('');
}

function renderSettingsForm() {
  const sp = state.shopProfile;
  document.getElementById('setShopName').value = sp.shopName || '';
  document.getElementById('setOwnerName').value = sp.ownerName || '';
  document.getElementById('setShopPhone').value = sp.phone || '';
  document.getElementById('setShopAddress').value = sp.address || '';
  document.getElementById('setPrintMode').value = sp.printMode || 'a4';

  if (firebaseCfg) {
    document.getElementById('fbApiKey').value = firebaseCfg.apiKey || '';
    document.getElementById('fbAuthDomain').value = firebaseCfg.authDomain || '';
    document.getElementById('fbProjectId').value = firebaseCfg.projectId || '';
    document.getElementById('fbAppId').value = firebaseCfg.appId || '';
    document.getElementById('fbDbId').value = firebaseCfg.firestoreDatabaseId || '';
  }
}

function renderCloudAuthUI() {
  const pill = document.getElementById('headerAuthBtn');
  const pillLabel = document.getElementById('headerAuthLabel');
  const badge = document.getElementById('cloudStatusBadge');
  const box = document.getElementById('cloudProfileBox');
  const signInBtn = document.getElementById('googleSignInBtn');
  const syncActions = document.getElementById('cloudSyncActions');
  const signOutBtn = document.getElementById('googleSignOutBtn');

  if (cloudUser) {
    pill.classList.remove('offline');
    pill.classList.add('online');
    pillLabel.textContent = cloudUser.displayName || cloudUser.email;
    badge.className = 'badge badge-green';
    badge.textContent = 'ক্লাউড যুক্ত আছে';
    box.innerHTML = `
      ${cloudUser.photoURL ? `<img class="avatar-img" src="${escapeHtml(cloudUser.photoURL)}" alt="প্রোফাইল" />` : ''}
      <div>
        <strong>${escapeHtml(cloudUser.displayName || 'ব্যবহারকারী')}</strong>
        <div class="muted">${escapeHtml(cloudUser.email)}</div>
      </div>`;
    signInBtn.style.display = 'none';
    syncActions.style.display = 'grid';
    signOutBtn.style.display = 'inline-flex';
  } else {
    pill.classList.remove('online');
    pill.classList.add('offline');
    pillLabel.textContent = 'অফলাইন মোড';
    badge.className = 'badge badge-gray';
    badge.textContent = 'লগইন করা নেই';
    box.innerHTML =
      '<p class="muted">আপনার Google / Gmail অ্যাকাউন্ট দিয়ে লগইন করলে অ্যান্ড্রয়েড অ্যাপ ও এই Windows সফটওয়্যারের সব হিসাব একই ক্লাউডে নিরাপদ থাকবে।</p>';
    signInBtn.style.display = 'inline-flex';
    syncActions.style.display = 'none';
    signOutBtn.style.display = 'none';
  }
}

function renderAll() {
  renderHeader();
  renderDashboard();
  renderCustomers();
  renderCashSaleTab();
  renderStockTab();
  renderReportsTab();
  renderCloudAuthUI();
}

// ========================
// Tab Navigation
// ========================
function switchTab(tabName) {
  activeTab = tabName;
  document.querySelectorAll('.nav-item').forEach((btn) => {
    btn.classList.toggle('active', btn.dataset.tab === tabName);
  });
  document.querySelectorAll('.tab-panel').forEach((panel) => {
    panel.classList.toggle('active', panel.id === `tab-${tabName}`);
  });
  renderAll();
}

// ========================
// Modals (Customer, Txn, Product)
// ========================
function openModal(title, innerHtml) {
  document.getElementById('modalTitle').textContent = title;
  document.getElementById('modalBody').innerHTML = innerHtml;
  document.getElementById('modalBackdrop').style.display = 'flex';
  const firstInput = document.querySelector('#modalBody input, #modalBody select');
  if (firstInput) setTimeout(() => firstInput.focus(), 40);
}

function closeModal() {
  document.getElementById('modalBackdrop').style.display = 'none';
}

function openCustomerModal(existing = null) {
  openModal(
    existing ? 'কাস্টমার তথ্য আপডেট' : 'নতুন কাস্টমার যোগ করুন',
    `
    <form id="modalCustomerForm" class="form-stack">
      <div class="form-group">
        <label>কাস্টমারের নাম *</label>
        <input type="text" id="mcName" class="input-control" value="${escapeHtml(existing?.name || '')}" required />
      </div>
      <div class="form-group">
        <label>মোবাইল নম্বর</label>
        <input type="text" id="mcPhone" class="input-control" value="${escapeHtml(existing?.phone || '')}" placeholder="01XXXXXXXXX" />
      </div>
      <div class="form-group">
        <label>ঠিকানা</label>
        <input type="text" id="mcAddress" class="input-control" value="${escapeHtml(existing?.address || '')}" placeholder="গ্রাম / বাজার" />
      </div>
      <button type="submit" class="btn btn-primary btn-lg">💾 সেভ করুন (Enter)</button>
    </form>`
  );

  document.getElementById('modalCustomerForm').onsubmit = async (e) => {
    e.preventDefault();
    const name = document.getElementById('mcName').value.trim();
    const phone = document.getElementById('mcPhone').value.trim();
    const address = document.getElementById('mcAddress').value.trim();
    if (!name) return;

    if (existing) {
      existing.name = name;
      existing.phone = phone;
      existing.address = address;
    } else {
      const id = nextId(state.customers);
      state.customers.push({ id, name, phone, address, createdAt: Date.now() });
      selectedCustomerId = id;
    }
    await persistState();
    closeModal();
    switchTab('customers');
    showToast(existing ? 'কাস্টমার আপডেট হয়েছে।' : 'নতুন কাস্টমার যুক্ত হয়েছে।');
  };
}

function openTxnModal(customer, type) {
  const isCredit = type === 'CREDIT';
  const productOpts =
    '<option value="">-- পণ্য ছাড়া সরাসরি টাকা --</option>' +
    state.products
      .map(
        (p) =>
          `<option value="${p.id}">${escapeHtml(p.name)} — ${formatTaka(p.sellingPrice)} (স্টক: ${toBnDigits(p.stockQuantity)} ${escapeHtml(p.unit)})</option>`
      )
      .join('');

  openModal(
    `${customer.name} — ${isCredit ? 'বাকি দিলাম' : 'টাকা পেলাম'}`,
    `
    <form id="modalTxnForm" class="form-stack">
      ${
        isCredit
          ? `
        <div class="form-group">
          <label>স্টক থেকে পণ্য বাছুন (ঐচ্ছিক — অটো স্টক কমবে)</label>
          <select id="mtProduct" class="input-control">${productOpts}</select>
        </div>
        <div class="form-group" id="mtQtyWrap" style="display:none;">
          <label>পরিমাণ</label>
          <input type="number" step="any" min="0.01" id="mtQty" class="input-control" value="1" />
        </div>`
          : ''
      }
      <div class="form-row-2">
        <div class="form-group">
          <label>টাকার পরিমাণ (৳) *</label>
          <input type="number" step="any" min="0.01" id="mtAmount" class="input-control" required />
        </div>
        <div class="form-group">
          <label>তারিখ</label>
          <input type="date" id="mtDate" class="input-control" value="${todayDateInputValue()}" required />
        </div>
      </div>
      <div class="form-group">
        <label>নোট / বিবরণ</label>
        <input type="text" id="mtNote" class="input-control" placeholder="${isCredit ? 'যেমন: পণ্য বাকি' : 'যেমন: নগদ জমা / বিকাশ'}" />
      </div>
      <button type="submit" class="btn ${isCredit ? 'btn-danger' : 'btn-primary'} btn-lg">
        💾 ${isCredit ? 'বাকি সেভ করুন' : 'জমা সেভ করুন'} (Enter)
      </button>
    </form>`
  );

  if (isCredit) {
    const prodSel = document.getElementById('mtProduct');
    const qtyWrap = document.getElementById('mtQtyWrap');
    const qtyIn = document.getElementById('mtQty');
    const amtIn = document.getElementById('mtAmount');
    const recalc = () => {
      const p = state.products.find((x) => String(x.id) === prodSel.value);
      if (p) {
        qtyWrap.style.display = 'flex';
        const q = Number(qtyIn.value) || 1;
        amtIn.value = Number((q * p.sellingPrice).toFixed(2));
      } else {
        qtyWrap.style.display = 'none';
      }
    };
    prodSel.onchange = recalc;
    qtyIn.oninput = recalc;
  }

  document.getElementById('modalTxnForm').onsubmit = async (e) => {
    e.preventDefault();
    const amount = Number(document.getElementById('mtAmount').value);
    if (!(amount > 0)) return;
    const dateMillis = dateInputToMillis(document.getElementById('mtDate').value);
    const note = document.getElementById('mtNote').value.trim();

    let productId = null;
    let productName = null;
    let quantity = null;
    let unit = null;
    let profit = 0;

    if (isCredit) {
      const pid = document.getElementById('mtProduct').value;
      const p = state.products.find((x) => String(x.id) === pid);
      if (p) {
        const q = Number(document.getElementById('mtQty').value) || 1;
        productId = p.id;
        productName = p.name;
        quantity = q;
        unit = p.unit;
        profit = Math.max(0, amount - q * (Number(p.purchasePrice) || 0));
        p.stockQuantity = Math.max(0, Number((p.stockQuantity - q).toFixed(2)));
      }
    }

    state.transactions.push({
      id: nextId(state.transactions),
      customerId: customer.id,
      type,
      amount,
      dateMillis,
      note,
      productId,
      productName,
      quantity,
      unit,
      profit,
      createdAt: Date.now()
    });
    await persistState();
    closeModal();
    renderAll();
    showToast(isCredit ? 'বাকি যুক্ত হয়েছে।' : 'জমা যুক্ত হয়েছে।');
  };
}

function openProductModal(existing = null) {
  openModal(
    existing ? 'পণ্য এডিট করুন' : 'নতুন পণ্য যোগ করুন',
    `
    <form id="modalProdForm" class="form-stack">
      <div class="form-group">
        <label>পণ্যের নাম *</label>
        <input type="text" id="mpName" class="input-control" value="${escapeHtml(existing?.name || '')}" required />
      </div>
      <div class="form-row-2">
        <div class="form-group">
          <label>ক্রয় মূল্য (৳) *</label>
          <input type="number" step="any" min="0" id="mpBuy" class="input-control" value="${existing?.purchasePrice ?? 0}" required />
        </div>
        <div class="form-group">
          <label>বিক্রয় মূল্য (৳) *</label>
          <input type="number" step="any" min="0" id="mpSell" class="input-control" value="${existing?.sellingPrice ?? 0}" required />
        </div>
      </div>
      <div class="form-row-3">
        <div class="form-group">
          <label>স্টক পরিমাণ *</label>
          <input type="number" step="any" min="0" id="mpStock" class="input-control" value="${existing?.stockQuantity ?? 0}" required />
        </div>
        <div class="form-group">
          <label>একক</label>
          <input type="text" id="mpUnit" class="input-control" value="${escapeHtml(existing?.unit || 'পিস')}" />
        </div>
        <div class="form-group">
          <label>কম স্টক সীমা</label>
          <input type="number" step="any" min="0" id="mpLow" class="input-control" value="${existing?.lowStockThreshold ?? 5}" />
        </div>
      </div>
      <button type="submit" class="btn btn-primary btn-lg">💾 পণ্য সেভ করুন (Enter)</button>
    </form>`
  );

  document.getElementById('modalProdForm').onsubmit = async (e) => {
    e.preventDefault();
    const name = document.getElementById('mpName').value.trim();
    if (!name) return;
    const data = {
      name,
      purchasePrice: Number(document.getElementById('mpBuy').value) || 0,
      sellingPrice: Number(document.getElementById('mpSell').value) || 0,
      stockQuantity: Number(document.getElementById('mpStock').value) || 0,
      unit: document.getElementById('mpUnit').value.trim() || 'পিস',
      lowStockThreshold: Number(document.getElementById('mpLow').value) || 5
    };
    if (existing) {
      Object.assign(existing, data);
    } else {
      state.products.push({ id: nextId(state.products), ...data, createdAt: Date.now() });
    }
    await persistState();
    closeModal();
    renderAll();
    showToast(existing ? 'পণ্য আপডেট হয়েছে।' : 'নতুন পণ্য যোগ হয়েছে।');
  };
}

// ========================
// WhatsApp & Print Actions
// ========================
async function openWhatsAppReminder(customer, due) {
  const sp = state.shopProfile;
  const cleanPhone = String(customer.phone || '').replace(/[^\d]/g, '');
  const bdPhone = cleanPhone.startsWith('01') ? `88${cleanPhone}` : cleanPhone;
  const shopFooter = [sp.shopName, sp.address, sp.phone ? `মোবাইল: ${sp.phone}` : ''].filter(Boolean).join('\n');
  const msg = `আসসালামু আলাইকুম ${customer.name} ভাই/আপা,\n\nআপনার বর্তমান বকেয়া হিসাব: ${formatTaka(Math.max(0, due))}।\nঅনুগ্রহ করে সুবিধামতো সময়ে পরিশোধ করলে কৃতজ্ঞ থাকবো।\n\nধন্যবাদান্তে,\n${shopFooter}`;
  const url = bdPhone
    ? `https://wa.me/${bdPhone}?text=${encodeURIComponent(msg)}`
    : `https://wa.me/?text=${encodeURIComponent(msg)}`;

  if (window.desktopAPI) {
    await window.desktopAPI.openExternal(url);
  } else {
    window.open(url, '_blank');
  }
}

async function runPrint(html, mode, savePdf, defaultPdfName) {
  if (window.desktopAPI) {
    const res = await window.desktopAPI.printHtml({ html, mode, savePdf, defaultPdfName });
    if (res?.ok && savePdf) showToast('PDF সফলভাবে সেভ হয়েছে!');
    else if (res?.error) showToast(`প্রিন্ট ত্রুটি: ${res.error}`);
  } else {
    const w = window.open('', '_blank');
    w.document.write(html);
    w.document.close();
    w.print();
  }
}

function printCashMemo(sale, savePdf = false) {
  const mode = state.shopProfile.printMode || 'a4';
  const html = buildCashMemoHtml(sale, state.shopProfile, mode);
  runPrint(html, mode, savePdf, `cash-memo-${sale.id}.pdf`);
}

function printCustomerStatement(customer, txns, due, savePdf = false) {
  const mode = state.shopProfile.printMode || 'a4';
  const html = buildCustomerStatementHtml(customer, txns, due, state.shopProfile, mode);
  runPrint(html, mode, savePdf, `statement-${customer.id}.pdf`);
}

function printCurrentReport(savePdf = false) {
  const range = document.getElementById('reportRangeSelect').value || 'today';
  const titleMap = { today: 'আজকের হিসাব রিপোর্ট', month: 'চলতি মাসের হিসাব রিপোর্ট', all: 'সর্বমোট হিসাব রিপোর্ট' };
  const st = computeStats(range);
  const dueRows = getCustomersSortedByDue().filter((c) => c.due > 0);
  const html = buildSummaryReportHtml(titleMap[range], st, dueRows, state.shopProfile);
  runPrint(html, 'a4', savePdf, `bakir-khata-report-${range}.pdf`);
}

// ========================
// JSON Backup & CSV Export
// ========================
function buildAndroidCompatibleBackupJson() {
  return JSON.stringify(
    {
      appName: 'বাকির খাতা',
      shopName: state.shopProfile.shopName,
      shopProfile: {
        shopName: state.shopProfile.shopName,
        ownerName: state.shopProfile.ownerName,
        phone: state.shopProfile.phone,
        address: state.shopProfile.address
      },
      schemaVersion: 4,
      exportedAt: Date.now(),
      customers: state.customers,
      products: state.products,
      transactions: state.transactions,
      cashSales: state.cashSales
    },
    null,
    2
  );
}

async function exportBackupJson() {
  const content = buildAndroidCompatibleBackupJson();
  const fileName = `bakir-khata-backup-${todayDateInputValue()}.json`;
  if (window.desktopAPI) {
    const res = await window.desktopAPI.saveFileDialog({
      defaultName: fileName,
      content,
      filters: [{ name: 'Bakir Khata Backup (JSON)', extensions: ['json'] }]
    });
    if (res?.ok) showToast('JSON ব্যাকআপ ফাইল সেভ হয়েছে!');
  } else {
    const blob = new Blob([content], { type: 'application/json' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = fileName;
    a.click();
  }
}

async function importBackupJson() {
  if (!window.desktopAPI) {
    showToast('ডেস্কটপ অ্যাপে JSON ফাইল রিস্টোর করুন।');
    return;
  }
  const res = await window.desktopAPI.openJsonDialog();
  if (!res?.ok || !res.content) return;
  try {
    const parsed = JSON.parse(res.content);
    if (!Array.isArray(parsed.customers) || !Array.isArray(parsed.transactions)) {
      throw new Error('ফাইল ফরম্যাট সঠিক নয়');
    }
    state.customers = parsed.customers;
    state.transactions = parsed.transactions;
    state.products = Array.isArray(parsed.products) ? parsed.products : [];
    state.cashSales = Array.isArray(parsed.cashSales) ? parsed.cashSales : [];
    if (parsed.shopProfile) {
      state.shopProfile = { ...state.shopProfile, ...parsed.shopProfile };
    }
    selectedCustomerId = null;
    await persistState();
    renderSettingsForm();
    renderAll();
    showToast('ব্যাকআপ সফলভাবে রিস্টোর হয়েছে!');
  } catch (err) {
    showToast(`রিস্টোর ব্যর্থ: ${err.message}`);
  }
}

async function exportDueCsv() {
  const rows = getCustomersSortedByDue();
  const header = ['নাম', 'মোবাইল', 'ঠিকানা', 'মোট বাকি', 'মোট জমা', 'বর্তমান পাওনা'];
  const csvLines = [
    header.join(','),
    ...rows.map((r) =>
      [r.name, r.phone || '', r.address || '', r.totalCredit, r.totalPayment, r.due]
        .map((v) => `"${String(v).replace(/"/g, '""')}"`)
        .join(',')
    )
  ];
  // UTF-8 BOM যাতে Windows Excel-এ বাংলা সঠিকভাবে দেখায়
  const content = '\uFEFF' + csvLines.join('\n');
  const fileName = `bakir-khata-customers-${todayDateInputValue()}.csv`;
  if (window.desktopAPI) {
    const res = await window.desktopAPI.saveFileDialog({
      defaultName: fileName,
      content,
      filters: [{ name: 'Excel CSV', extensions: ['csv'] }]
    });
    if (res?.ok) showToast('Excel (CSV) ফাইল সেভ হয়েছে!');
  }
}

// ========================
// Cash Sale Logic
// ========================
function updateCashSalePreview() {
  const qty = Number(document.getElementById('csQuantity').value) || 0;
  const sell = Number(document.getElementById('csSellPrice').value) || 0;
  const buy = Number(document.getElementById('csBuyPrice').value) || 0;
  document.getElementById('csComputedTotal').textContent = formatTaka(qty * sell);
  document.getElementById('csComputedProfit').textContent = formatTaka(Math.max(0, qty * (sell - buy)));
}

async function submitCashSale(alsoPrint = false) {
  const productName = document.getElementById('csProductName').value.trim();
  const unit = document.getElementById('csUnit').value.trim() || 'পিস';
  const quantity = Number(document.getElementById('csQuantity').value);
  const unitSellingPrice = Number(document.getElementById('csSellPrice').value);
  const unitPurchasePrice = Number(document.getElementById('csBuyPrice').value) || 0;
  if (!productName || !(quantity > 0) || !(unitSellingPrice > 0)) {
    showToast('পণ্যের নাম, পরিমাণ এবং বিক্রয় মূল্য দিন।');
    return;
  }

  const pid = document.getElementById('csProductSelect').value;
  const prod = state.products.find((p) => String(p.id) === pid);
  if (prod) {
    prod.stockQuantity = Math.max(0, Number((prod.stockQuantity - quantity).toFixed(2)));
  }

  const totalAmount = Number((quantity * unitSellingPrice).toFixed(2));
  const profit = Number((quantity * (unitSellingPrice - unitPurchasePrice)).toFixed(2));
  const sale = {
    id: nextId(state.cashSales),
    productId: prod ? prod.id : null,
    productName,
    quantity,
    unit,
    unitPurchasePrice,
    unitSellingPrice,
    totalAmount,
    profit,
    customerName: document.getElementById('csCustomerName').value.trim(),
    customerPhone: document.getElementById('csCustomerPhone').value.trim(),
    dateMillis: dateInputToMillis(document.getElementById('csDate').value),
    note: document.getElementById('csNote').value.trim(),
    createdAt: Date.now()
  };

  state.cashSales.push(sale);
  await persistState();
  document.getElementById('cashSaleForm').reset();
  document.getElementById('csDate').value = todayDateInputValue();
  document.getElementById('csUnit').value = 'পিস';
  document.getElementById('csQuantity').value = '1';
  document.getElementById('csBuyPrice').value = '0';
  updateCashSalePreview();
  renderAll();
  showToast('নগদ বিক্রি সেভ হয়েছে ও স্টক সমন্বয় হয়েছে!');
  if (alsoPrint) printCashMemo(sale, false);
}

// ========================
// Event Wiring & Shortcuts
// ========================
function bindEvents() {
  document.getElementById('sidebarNav').addEventListener('click', (e) => {
    const btn = e.target.closest('.nav-item');
    if (btn) switchTab(btn.dataset.tab);
  });

  document.body.addEventListener('click', async (e) => {
    const jump = e.target.closest('[data-jump]');
    if (jump) {
      switchTab(jump.dataset.jump);
      return;
    }
    const openCust = e.target.closest('[data-open-customer]');
    if (openCust) {
      selectedCustomerId = Number(openCust.dataset.openCustomer);
      switchTab('customers');
      return;
    }
    const selCust = e.target.closest('[data-select-customer]');
    if (selCust) {
      selectedCustomerId = Number(selCust.dataset.selectCustomer);
      renderCustomers();
      return;
    }
    const delTxn = e.target.closest('[data-delete-txn]');
    if (delTxn) {
      if (!confirm('এই লেনদেনটি মুছে ফেলবেন?')) return;
      const tid = Number(delTxn.dataset.deleteTxn);
      state.transactions = state.transactions.filter((t) => t.id !== tid);
      await persistState();
      renderAll();
      showToast('লেনদেন মুছে ফেলা হয়েছে।');
      return;
    }
    const printSale = e.target.closest('[data-print-sale]');
    if (printSale) {
      const s = state.cashSales.find((x) => x.id === Number(printSale.dataset.printSale));
      if (s) printCashMemo(s, false);
      return;
    }
    const pdfSale = e.target.closest('[data-pdf-sale]');
    if (pdfSale) {
      const s = state.cashSales.find((x) => x.id === Number(pdfSale.dataset.pdfSale));
      if (s) printCashMemo(s, true);
      return;
    }
    const restockBtn = e.target.closest('[data-restock-prod]');
    if (restockBtn) {
      const p = state.products.find((x) => x.id === Number(restockBtn.dataset.restockProd));
      if (p) {
        const add = Number(prompt(`"${p.name}" এর কত ${p.unit} নতুন স্টক যোগ করবেন?`, '10'));
        if (add > 0) {
          p.stockQuantity = Number((p.stockQuantity + add).toFixed(2));
          await persistState();
          renderAll();
          showToast('স্টক যোগ হয়েছে!');
        }
      }
      return;
    }
    const editProd = e.target.closest('[data-edit-prod]');
    if (editProd) {
      const p = state.products.find((x) => x.id === Number(editProd.dataset.editProd));
      if (p) openProductModal(p);
      return;
    }
    const delProd = e.target.closest('[data-del-prod]');
    if (delProd) {
      const p = state.products.find((x) => x.id === Number(delProd.dataset.delProd));
      if (p && confirm(`"${p.name}" পণ্যটি মুছে ফেলবেন?`)) {
        state.products = state.products.filter((x) => x.id !== p.id);
        await persistState();
        renderAll();
        showToast('পণ্য মুছে ফেলা হয়েছে।');
      }
    }
  });

  // Top & Dashboard Quick Buttons
  document.getElementById('dashAddCustomerBtn').onclick = () => openCustomerModal();
  document.getElementById('addCustomerBtn').onclick = () => openCustomerModal();
  document.getElementById('dashGoCashSaleBtn').onclick = () => switchTab('cashsale');
  document.getElementById('dashAddProductBtn').onclick = () => openProductModal();
  document.getElementById('addProductBtn').onclick = () => openProductModal();
  document.getElementById('headerAuthBtn').onclick = () => switchTab('backup');

  // Search Inputs
  document.getElementById('globalSearchInput').addEventListener('input', (e) => {
    document.getElementById('customerSearchInput').value = e.target.value;
    if (activeTab !== 'customers' && e.target.value.trim()) switchTab('customers');
    else renderCustomers();
  });
  document.getElementById('customerSearchInput').addEventListener('input', renderCustomers);
  document.getElementById('stockSearchInput').addEventListener('input', renderStockTab);
  document.getElementById('reportRangeSelect').addEventListener('change', renderReportsTab);

  // Cash Sale Form
  document.getElementById('csProductSelect').addEventListener('change', (e) => {
    const p = state.products.find((x) => String(x.id) === e.target.value);
    if (p) {
      document.getElementById('csProductName').value = p.name;
      document.getElementById('csUnit').value = p.unit;
      document.getElementById('csSellPrice').value = p.sellingPrice;
      document.getElementById('csBuyPrice').value = p.purchasePrice;
      updateCashSalePreview();
    }
  });
  ['csQuantity', 'csSellPrice', 'csBuyPrice'].forEach((id) => {
    document.getElementById(id).addEventListener('input', updateCashSalePreview);
  });
  document.getElementById('cashSaleForm').addEventListener('submit', (e) => {
    e.preventDefault();
    submitCashSale(false);
  });
  document.getElementById('csSaveAndPrintBtn').onclick = () => submitCashSale(true);

  // Reports & Backup Buttons
  document.getElementById('printReportA4Btn').onclick = () => printCurrentReport(false);
  document.getElementById('saveReportPdfBtn').onclick = () => printCurrentReport(true);
  document.getElementById('exportReportCsvBtn').onclick = exportDueCsv;
  document.getElementById('exportAllCsvBtn').onclick = exportDueCsv;
  document.getElementById('exportJsonBtn').onclick = exportBackupJson;
  document.getElementById('importJsonBtn').onclick = importBackupJson;

  // Settings Forms
  document.getElementById('shopSettingsForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    state.shopProfile = {
      shopName: document.getElementById('setShopName').value.trim() || 'বাকীর খাতা',
      ownerName: document.getElementById('setOwnerName').value.trim(),
      phone: document.getElementById('setShopPhone').value.trim(),
      address: document.getElementById('setShopAddress').value.trim(),
      printMode: document.getElementById('setPrintMode').value || 'a4'
    };
    await persistState();
    renderAll();
    showToast('দোকানের প্রোফাইল সেভ হয়েছে!');
  });

  document.getElementById('firebaseSettingsForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    firebaseCfg = {
      apiKey: document.getElementById('fbApiKey').value.trim(),
      authDomain: document.getElementById('fbAuthDomain').value.trim(),
      projectId: document.getElementById('fbProjectId').value.trim(),
      appId: document.getElementById('fbAppId').value.trim(),
      firestoreDatabaseId: document.getElementById('fbDbId').value.trim()
    };
    if (window.desktopAPI) {
      await window.desktopAPI.saveFirebaseConfig(firebaseCfg);
    }
    await setupCloud();
    showToast('Firebase ক্লাউড কনফিগ সেভ হয়েছে!');
  });

  // Cloud Auth Buttons
  document.getElementById('googleSignInBtn').onclick = async () => {
    const log = document.getElementById('cloudSyncLog');
    try {
      if (!isConfigReady(firebaseCfg)) {
        showToast('আগে সেটিংস থেকে Firebase Web API Key বসান।');
        switchTab('settings');
        return;
      }
      log.textContent = 'Google লগইন চালু হচ্ছে...';
      cloudUser = await signInWithGoogleCloud();
      renderCloudAuthUI();
      log.textContent = `সফলভাবে লগইন হয়েছে: ${cloudUser.email}`;
      showToast('Google লগইন সফল হয়েছে!');
    } catch (err) {
      log.textContent = `লগইন ত্রুটি: ${err.message}`;
      showToast('Google লগইন করা যায়নি।');
    }
  };

  document.getElementById('cloudUploadBtn').onclick = async () => {
    const log = document.getElementById('cloudSyncLog');
    try {
      log.textContent = 'ক্লাউডে ব্যাকআপ পাঠানো হচ্ছে...';
      await uploadAllToCloud(state);
      log.textContent = `সর্বশেষ ক্লাউড ব্যাকআপ সম্পন্ন: ${formatDateBn(Date.now())}`;
      showToast('ক্লাউড ব্যাকআপ সম্পন্ন হয়েছে!');
    } catch (err) {
      log.textContent = `ব্যাকআপ ত্রুটি: ${err.message}`;
      showToast('ক্লাউড ব্যাকআপ ব্যর্থ হয়েছে।');
    }
  };

  document.getElementById('cloudDownloadBtn').onclick = async () => {
    const log = document.getElementById('cloudSyncLog');
    try {
      log.textContent = 'ক্লাউড থেকে ডাটা আনা হচ্ছে...';
      const cloudData = await downloadAllFromCloud();
      if (!cloudData) {
        log.textContent = 'এই জিমেইলে এখনো কোনো ক্লাউড ব্যাকআপ পাওয়া যায়নি।';
        showToast('কোনো ক্লাউড ব্যাকআপ নেই।');
        return;
      }
      state.shopProfile = { ...state.shopProfile, ...cloudData.shopProfile };
      state.customers = cloudData.customers;
      state.products = cloudData.products;
      state.transactions = cloudData.transactions;
      state.cashSales = cloudData.cashSales;
      selectedCustomerId = null;
      await persistState();
      renderSettingsForm();
      renderAll();
      log.textContent = 'ক্লাউড থেকে সব হিসাব রিস্টোর সম্পন্ন হয়েছে!';
      showToast('ক্লাউড ডাটা রিস্টোর হয়েছে!');
    } catch (err) {
      log.textContent = `রিস্টোর ত্রুটি: ${err.message}`;
      showToast('ক্লাউড রিস্টোর ব্যর্থ হয়েছে।');
    }
  };

  document.getElementById('googleSignOutBtn').onclick = async () => {
    await signOutGoogleCloud();
    cloudUser = null;
    renderCloudAuthUI();
    showToast('লগ-আউট সম্পন্ন হয়েছে।');
  };

  // Modal Close
  document.getElementById('modalCloseBtn').onclick = closeModal;
  document.getElementById('modalBackdrop').addEventListener('click', (e) => {
    if (e.target.id === 'modalBackdrop') closeModal();
  });

  // Global Keyboard Shortcuts
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
      closeModal();
      return;
    }
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'f') {
      e.preventDefault();
      const input = document.getElementById('globalSearchInput');
      input.focus();
      input.select();
      return;
    }
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'p') {
      e.preventDefault();
      printCurrentReport(false);
      return;
    }
    if (e.altKey && ['1', '2', '3', '4', '5', '6', '7'].includes(e.key)) {
      e.preventDefault();
      const tabs = ['dashboard', 'customers', 'cashsale', 'stock', 'reports', 'backup', 'settings'];
      switchTab(tabs[Number(e.key) - 1]);
    }
  });
}

async function setupCloud() {
  if (!firebaseCfg && window.desktopAPI) {
    firebaseCfg = await window.desktopAPI.loadFirebaseConfig();
  }
  renderSettingsForm();
  try {
    const res = await initFirebaseCloud(firebaseCfg, (user) => {
      cloudUser = user;
      renderCloudAuthUI();
    });
    document.getElementById('cloudSyncLog').textContent = res.ready
      ? 'Firebase ক্লাউড প্রস্তুত — লগইন করে মোবাইল অ্যাপের সাথে ডাটা সিঙ্ক করুন।'
      : 'অফলাইন মোড চালু আছে। লাইভ জিমেইল সিঙ্কের জন্য "সেটিংস" ট্যাবে Firebase Web API Key দিন।';
  } catch (err) {
    document.getElementById('cloudSyncLog').textContent = `অফলাইন মোড চালু আছে (${err.message})`;
  }
}

// ========================
// Bootstrap
// ========================
(async function init() {
  document.getElementById('csDate').value = todayDateInputValue();
  await loadState();
  bindEvents();
  renderAll();
  await setupCloud();
})();
