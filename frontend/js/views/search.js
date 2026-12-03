// FR-17: глобальний пошук; FR-09: редагування контактних даних знайденого мешканця.
import { api } from '../api.js';
import { esc, withMessage, BTN, INPUT, CARD } from '../ui.js';
import { openTermsEditor } from './terms.js';

const SETTLEMENT_STATUS = { ACTIVE: 'проживає', MOVED_OUT: 'виселено' };

/** Рядок під ПІБ: договір і кімната або, для студента без договору, стан заяви (D-10). */
function residentDetails(h) {
  if (h.contractNumber) {
    return `Договір: <b>${esc(h.contractNumber)}</b> • Кімната: <b>${esc(h.roomNumber)}</b> • ${esc(h.dormitoryName)} (${SETTLEMENT_STATUS[h.status] ?? esc(h.status)})`;
  }
  return h.dormitoryName
    ? `<span class="text-amber-700">Без договору · заява на поселення до «${esc(h.dormitoryName)}» очікує розгляду</span>`
    : '<span class="text-slate-500">Без договору і без заяви на поселення</span>';
}

export async function renderSearch(container) {
  container.innerHTML = `
    <div class="max-w-4xl mx-auto space-y-6">
      <form id="q" class="${CARD} flex flex-col sm:flex-row gap-3">
        <div class="relative flex-1">
          <i class="fa-solid fa-magnifying-glass absolute left-3.5 top-3 text-slate-400"></i>
          <input id="searchInput" name="q" minlength="2" placeholder="Почніть вводити ПІБ мешканця, номер кімнати, договору або гуртожитку..." required class="${INPUT} pl-10">
        </div>
        <button class="${BTN} px-6"><i class="fa-solid fa-search"></i> Знайти</button>
      </form>

      <p data-msg></p>
      <div id="out" class="space-y-6"></div>
    </div>`;

  const out = container.querySelector('#out');
  const searchInput = container.querySelector('#searchInput');
  let lastQuery = '';
  let debounceTimer = null;

  const runSearch = async (q) => {
    const trimmed = q.trim();
    if (trimmed.length < 2) {
      out.innerHTML = '';
      return;
    }
    lastQuery = trimmed;
    const r = await withMessage(container, () => api(`/search?q=${encodeURIComponent(trimmed)}`));
    if (!r) return;

    out.innerHTML = `
      <div id="editor"></div>

      <section class="space-y-2.5">
        <h3 class="text-base font-bold text-slate-800 flex items-center gap-2">
          <i class="fa-solid fa-user-graduate text-blue-600"></i> Мешканці (${r.residents.length})
        </h3>
        ${r.residents.length ? r.residents.map((h) => `
          <div class="${CARD} flex flex-wrap justify-between items-center gap-3">
            <div>
              <div class="font-bold text-slate-800">${esc(h.fullName)}</div>
              <div class="text-xs text-slate-500 mt-0.5">${residentDetails(h)}</div>
            </div>
            <div class="flex gap-2">
              ${h.status === 'ACTIVE' ? `
              <button data-terms="${h.settlementId}" class="text-sm font-medium text-indigo-600 bg-indigo-50 hover:bg-indigo-100 px-3 py-1.5 rounded-lg transition-colors">
                <i class="fa-solid fa-calendar-days mr-1"></i> Терміни проживання
              </button>` : ''}
              <button data-edit="${h.accountId}" class="text-sm font-medium text-blue-600 bg-blue-50 hover:bg-blue-100 px-3 py-1.5 rounded-lg transition-colors">
                <i class="fa-solid fa-pen-to-square mr-1"></i> Редагувати дані
              </button>
            </div>
          </div>`).join('') : '<p class="text-sm text-slate-500 bg-white p-4 rounded-xl border border-slate-200">Мешканців не знайдено</p>'}
      </section>

      <div class="grid md:grid-cols-2 gap-6">
        <section class="space-y-2.5">
          <h3 class="text-base font-bold text-slate-800 flex items-center gap-2">
            <i class="fa-solid fa-door-closed text-emerald-600"></i> Кімнати (${r.rooms.length})
          </h3>
          ${r.rooms.length ? r.rooms.map((h) => `
            <div class="${CARD} text-sm flex justify-between items-center">
              <span class="font-bold text-slate-800">Кімната ${esc(h.roomNumber)}</span>
              <span class="text-slate-500">${esc(h.dormitoryName)}</span>
            </div>`).join('') : '<p class="text-sm text-slate-500 bg-white p-4 rounded-xl border border-slate-200">Кімнат не знайдено</p>'}
        </section>

        <section class="space-y-2.5">
          <h3 class="text-base font-bold text-slate-800 flex items-center gap-2">
            <i class="fa-solid fa-building text-purple-600"></i> Гуртожитки (${r.dormitories.length})
          </h3>
          ${r.dormitories.length ? r.dormitories.map((h) => `
            <div class="${CARD} text-sm">
              <div class="font-bold text-slate-800">${esc(h.nameOrNumber)}</div>
              <div class="text-xs text-slate-500">${esc(h.address ?? 'Адресу не вказано')}</div>
            </div>`).join('') : '<p class="text-sm text-slate-500 bg-white p-4 rounded-xl border border-slate-200">Гуртожитків не знайдено</p>'}
        </section>
      </div>`;

    out.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => edit(Number(b.dataset.edit))));
    out.querySelectorAll('[data-terms]').forEach((b) => b.addEventListener('click', () => {
      const hit = r.residents.find((h) => h.settlementId === Number(b.dataset.terms));
      if (hit) openTermsEditor(container, out.querySelector('#editor'), hit, () => runSearch(lastQuery));
    }));
  };

  searchInput.addEventListener('input', (e) => {
    clearTimeout(debounceTimer);
    debounceTimer = setTimeout(() => runSearch(e.target.value), 300);
  });

  container.querySelector('#q').addEventListener('submit', (e) => {
    e.preventDefault();
    clearTimeout(debounceTimer);
    runSearch(searchInput.value);
  });

  const attr = (v) => esc(v == null ? '' : String(v)).replace(/"/g, '&quot;');

  async function edit(accountId) {
    const editor = out.querySelector('#editor');
    const p = await withMessage(container, () => api(`/residents/${accountId}/profile`));
    if (!p) return;
    editor.innerHTML = `
      <form class="${CARD} border-l-4 border-l-blue-600 space-y-4 fade-in">
        <div class="flex justify-between items-center">
          <h3 class="text-base font-bold text-slate-800">Редагування профілю (акаунт ID: ${accountId})</h3>
          <button type="button" onclick="this.closest('form').remove()" class="text-slate-400 hover:text-slate-600"><i class="fa-solid fa-xmark"></i></button>
        </div>
        <div class="grid sm:grid-cols-2 gap-3">
          <div>
            <label class="block text-xs font-semibold text-slate-600 uppercase mb-1">ПІБ мешканця</label>
            <input name="fullName" value="${attr(p.fullName)}" placeholder="Прізвище Ім'я По батькові" required class="${INPUT}">
          </div>
          <div>
            <label class="block text-xs font-semibold text-slate-600 uppercase mb-1">Телефон</label>
            <input name="phone" value="${attr(p.phone)}" placeholder="+380..." class="${INPUT}">
          </div>
          <div>
            <label class="block text-xs font-semibold text-slate-600 uppercase mb-1">Курс</label>
            <input name="course" type="number" min="1" max="6" value="${attr(p.course)}" placeholder="1-6" class="${INPUT}">
          </div>
          <div>
            <label class="block text-xs font-semibold text-slate-600 uppercase mb-1">Навчальна група</label>
            <input name="groupName" value="${attr(p.groupName)}" placeholder="ІО-44" class="${INPUT}">
          </div>
          <div class="sm:col-span-2">
            <label class="block text-xs font-semibold text-slate-600 uppercase mb-1">Інформація про пільги</label>
            <textarea name="benefitsInfo" placeholder="Необов'язково" class="${INPUT} h-20 resize-none">${esc(p.benefitsInfo ?? '')}</textarea>
          </div>
        </div>
        <button class="${BTN}"><i class="fa-solid fa-floppy-disk"></i> Зберегти зміни</button>
      </form>`;

    editor.querySelector('form').addEventListener('submit', async (e) => {
      e.preventDefault();
      const d = Object.fromEntries(new FormData(e.target));
      const body = {
        fullName: d.fullName,
        course: d.course ? Number(d.course) : null,
        groupName: d.groupName || null,
        phone: d.phone || null,
        // порожній рядок (а не null) — щоб сервер очистив пільги, якщо їх стерли у формі
        benefitsInfo: (d.benefitsInfo ?? '').trim(),
      };
      const saved = await withMessage(container, () => api(`/residents/${accountId}/profile`, { method: 'PUT', body }), 'Профіль мешканця збережено');
      if (saved !== null) {
        await runSearch(lastQuery);
      }
    });
  }
}