/**
 * প্রিন্ট ও PDF টেমপ্লেট জেনারেটর (A4 এবং 80mm POS থার্মাল)
 */

const BN_DIGITS = ['০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯'];

export function toBnDigits(input) {
  return String(input ?? '').replace(/\d/g, (d) => BN_DIGITS[Number(d)]);
}

export function formatTaka(amount) {
  const num = Number(amount) || 0;
  const formatted = Number.isInteger(num)
    ? num.toLocaleString('en-IN')
    : num.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  return `৳ ${toBnDigits(formatted)}`;
}

export function formatDateBn(millis) {
  const d = new Date(millis || Date.now());
  const day = String(d.getDate()).padStart(2, '0');
  const month = String(d.getMonth() + 1).padStart(2, '0');
  const year = d.getFullYear();
  return toBnDigits(`${day}/${month}/${year}`);
}

export function escapeHtml(str) {
  return String(str ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function buildShopHeaderHtml(shop, isPos) {
  return `
    <div class="header ${isPos ? 'pos-center' : ''}">
      <div class="shop-name">${escapeHtml(shop.shopName || 'বাকীর খাতা')}</div>
      ${shop.ownerName ? `<div class="sub">প্রোঃ ${escapeHtml(shop.ownerName)}</div>` : ''}
      ${shop.address ? `<div class="sub">${escapeHtml(shop.address)}</div>` : ''}
      ${shop.phone ? `<div class="sub">মোবাইল: ${escapeHtml(toBnDigits(shop.phone))}</div>` : ''}
    </div>
  `;
}

function wrapPrintDoc(title, bodyHtml, mode = 'a4') {
  const isPos = mode === 'pos';
  return `<!DOCTYPE html>
<html lang="bn">
<head>
<meta charset="UTF-8" />
<title>${escapeHtml(title)}</title>
<style>
  @page {
    size: ${isPos ? '80mm auto' : 'A4'};
    margin: ${isPos ? '4mm' : '14mm'};
  }
  body {
    font-family: "Nirmala UI", "Hind Siliguri", "Kalpurush", "Segoe UI", sans-serif;
    color: #111;
    margin: 0;
    padding: ${isPos ? '4px' : '0'};
    font-size: ${isPos ? '12px' : '14px'};
    line-height: 1.45;
  }
  .header {
    border-bottom: ${isPos ? '1px dashed #222' : '2px solid #006A4E'};
    padding-bottom: 10px;
    margin-bottom: 12px;
    text-align: center;
  }
  .shop-name {
    font-size: ${isPos ? '17px' : '24px'};
    font-weight: 800;
    color: ${isPos ? '#000' : '#006A4E'};
  }
  .sub { font-size: ${isPos ? '11px' : '13px'}; color: #333; }
  .doc-title {
    text-align: center;
    font-weight: 800;
    font-size: ${isPos ? '14px' : '17px'};
    margin: 8px 0 12px;
    padding: 4px 10px;
    background: ${isPos ? 'transparent' : '#E6F4EF'};
    color: ${isPos ? '#000' : '#004F3A'};
    border-radius: 6px;
  }
  .meta-row {
    display: flex;
    justify-content: space-between;
    margin-bottom: 6px;
    font-size: ${isPos ? '11px' : '13px'};
  }
  table {
    width: 100%;
    border-collapse: collapse;
    margin: 10px 0;
    font-size: ${isPos ? '11px' : '13px'};
  }
  th, td {
    border-bottom: 1px ${isPos ? 'dashed' : 'solid'} #ccc;
    padding: ${isPos ? '5px 2px' : '8px 6px'};
    text-align: left;
  }
  th { background: ${isPos ? 'transparent' : '#F3F7F5'}; font-weight: 700; }
  .num { text-align: right; }
  .total-box {
    border-top: 2px solid #111;
    padding-top: 8px;
    margin-top: 8px;
    font-size: ${isPos ? '14px' : '16px'};
    font-weight: 800;
    display: flex;
    justify-content: space-between;
  }
  .summary-grid {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 10px;
    margin-bottom: 14px;
  }
  .sum-card {
    border: 1px solid #CFE0D7;
    border-radius: 8px;
    padding: 10px;
  }
  .sum-label { font-size: 12px; color: #555; }
  .sum-val { font-size: 18px; font-weight: 800; color: #006A4E; margin-top: 3px; }
  .footer {
    margin-top: 20px;
    border-top: 1px dashed #888;
    padding-top: 8px;
    text-align: center;
    font-size: ${isPos ? '10px' : '12px'};
    color: #444;
  }
</style>
</head>
<body>
${bodyHtml}
<div class="footer">
  ধন্যবাদ, আবার আসবেন! — ${escapeHtml(title)} • প্রিন্ট তারিখ: ${formatDateBn(Date.now())}
</div>
</body>
</html>`;
}

export function buildCashMemoHtml(sale, shop, mode = 'a4') {
  const isPos = mode === 'pos';
  const body = `
    ${buildShopHeaderHtml(shop, isPos)}
    <div class="doc-title">নগদ ক্যাশ মেমো</div>
    <div class="meta-row">
      <span>মেমো নং: #${toBnDigits(sale.id)}</span>
      <span>তারিখ: ${formatDateBn(sale.dateMillis)}</span>
    </div>
    ${sale.customerName ? `<div class="meta-row"><span>ক্রেতা: ${escapeHtml(sale.customerName)}</span><span>${escapeHtml(toBnDigits(sale.customerPhone || ''))}</span></div>` : ''}
    <table>
      <thead>
        <tr>
          <th>বিবরণ</th>
          <th class="num">পরিমাণ</th>
          <th class="num">দর</th>
          <th class="num">মোট</th>
        </tr>
      </thead>
      <tbody>
        <tr>
          <td>${escapeHtml(sale.productName)}</td>
          <td class="num">${toBnDigits(sale.quantity)} ${escapeHtml(sale.unit || 'পিস')}</td>
          <td class="num">${formatTaka(sale.unitSellingPrice)}</td>
          <td class="num">${formatTaka(sale.totalAmount)}</td>
        </tr>
      </tbody>
    </table>
    <div class="total-box">
      <span>সর্বমোট পরিশোধিত (নগদ):</span>
      <span>${formatTaka(sale.totalAmount)}</span>
    </div>
    ${sale.note ? `<div style="margin-top:8px;font-size:12px;">নোট: ${escapeHtml(sale.note)}</div>` : ''}
  `;
  return wrapPrintDoc(shop.shopName || 'বাকীর খাতা', body, mode);
}

export function buildCustomerStatementHtml(customer, transactions, dueAmount, shop, mode = 'a4') {
  const isPos = mode === 'pos';
  const rows = transactions
    .map(
      (t) => `
      <tr>
        <td>${formatDateBn(t.dateMillis)}</td>
        <td>${t.type === 'CREDIT' ? 'বাকি দিলাম' : 'টাকা পেলাম'}</td>
        <td>${escapeHtml([t.productName ? `${t.productName} (${toBnDigits(t.quantity || '')} ${t.unit || ''})` : '', t.note].filter(Boolean).join(' - ') || '—')}</td>
        <td class="num">${t.type === 'CREDIT' ? formatTaka(t.amount) : '—'}</td>
        <td class="num">${t.type === 'PAYMENT' ? formatTaka(t.amount) : '—'}</td>
      </tr>`
    )
    .join('');

  const body = `
    ${buildShopHeaderHtml(shop, isPos)}
    <div class="doc-title">কাস্টমার হিসাব বিবরণী</div>
    <div class="meta-row">
      <span><strong>কাস্টমার:</strong> ${escapeHtml(customer.name)}</span>
      <span><strong>মোবাইল:</strong> ${escapeHtml(toBnDigits(customer.phone || '—'))}</span>
    </div>
    ${customer.address ? `<div class="meta-row"><span><strong>ঠিকানা:</strong> ${escapeHtml(customer.address)}</span><span></span></div>` : ''}
    <table>
      <thead>
        <tr>
          <th>তারিখ</th>
          <th>ধরন</th>
          <th>বিবরণ</th>
          <th class="num">বাকি</th>
          <th class="num">জমা</th>
        </tr>
      </thead>
      <tbody>${rows || '<tr><td colspan="5" style="text-align:center;">কোনো লেনদেন নেই</td></tr>'}</tbody>
    </table>
    <div class="total-box">
      <span>বর্তমান মোট বাকি (পাওনা):</span>
      <span>${formatTaka(Math.max(0, dueAmount))}</span>
    </div>
  `;
  return wrapPrintDoc(shop.shopName || 'বাকীর খাতা', body, mode);
}

export function buildSummaryReportHtml(reportTitle, stats, dueRows, shop) {
  const rowsHtml = dueRows
    .map(
      (r) => `
      <tr>
        <td>${escapeHtml(r.name)}</td>
        <td>${escapeHtml(toBnDigits(r.phone || '—'))}</td>
        <td>${escapeHtml(r.address || '—')}</td>
        <td class="num">${formatTaka(r.totalCredit)}</td>
        <td class="num">${formatTaka(r.totalPayment)}</td>
        <td class="num"><strong>${formatTaka(r.due)}</strong></td>
      </tr>`
    )
    .join('');

  const body = `
    ${buildShopHeaderHtml(shop, false)}
    <div class="doc-title">${escapeHtml(reportTitle)}</div>
    <div class="summary-grid">
      <div class="sum-card"><div class="sum-label">বাকি বিক্রি</div><div class="sum-val">${formatTaka(stats.credit)}</div></div>
      <div class="sum-card"><div class="sum-label">বাকি আদায়</div><div class="sum-val">${formatTaka(stats.payment)}</div></div>
      <div class="sum-card"><div class="sum-label">নগদ বিক্রি</div><div class="sum-val">${formatTaka(stats.cashSale)}</div></div>
      <div class="sum-card"><div class="sum-label">মোট লাভ</div><div class="sum-val">${formatTaka(stats.profit)}</div></div>
      <div class="sum-card"><div class="sum-label">সর্বমোট বকেয়া</div><div class="sum-val">${formatTaka(stats.totalDue)}</div></div>
      <div class="sum-card"><div class="sum-label">মোট স্টক মূল্য</div><div class="sum-val">${formatTaka(stats.stockValue)}</div></div>
    </div>
    <table>
      <thead>
        <tr>
          <th>কাস্টমার</th>
          <th>মোবাইল</th>
          <th>ঠিকানা</th>
          <th class="num">মোট বাকি</th>
          <th class="num">মোট জমা</th>
          <th class="num">বর্তমান বাকি</th>
        </tr>
      </thead>
      <tbody>${rowsHtml || '<tr><td colspan="6" style="text-align:center;">কোনো বাকি কাস্টমার নেই</td></tr>'}</tbody>
    </table>
  `;
  return wrapPrintDoc(shop.shopName || 'বাকীর খাতা', body, 'a4');
}
