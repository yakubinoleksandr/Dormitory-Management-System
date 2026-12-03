// Завідуюча: розгляд заяв на поселення (FR-07), виселення та переселення (FR-08) без введення внутрішніх id.
import { api } from '../api.js';
import { esc, dormitorySelect, withMessage, BTN, INPUT, CARD } from '../ui.js';
import { openTermsEditor } from './terms.js';

export async function renderApplications(container) {
  container.innerHTML = `
    <div class="max-w-5xl mx-auto space-y-8">
      <div class="bg-white p-4 rounded-xl shadow-sm border border-slate-200 w-80" data-dorm></div>
      <p data-msg></p>

      <section class="space-y-3">
        <h3 class="text-lg font-bold text-slate-800 flex items-center gap-2">
          <i class="fa-solid fa-file-signature text-blue-600"></i> Заяви на поселення (очікують розгляду)
        </h3>
        <div id="settleBox"></div>
        <div id="apps" class="space-y-3"></div>
      </section>

      <section class="space-y-3">
        <div class="flex flex-wrap items-center justify-between gap-3">
          <h3 class="text-lg font-bold text-slate-800 flex items-center gap-2">
            <i class="fa-solid fa-people-roof text-blue-600"></i> Проживаючі
            <span id="count" class="text-xs bg-slate-100 text-slate-600 px-2.5 py-0.5 rounded-full font-semibold"></span>
          </h3>
          <div class="relative w-full sm:w-80">
            <i class="fa-solid fa-magnifying-glass absolute left-3.5 top-3 text-slate-400"></i>
            <input id="filter" placeholder="Пошук за ПІБ або номером договору" class="${INPUT} pl-10">
          </div>
        </div>

        <div id="relocate"></div>

        <div class="bg-white rounded-xl shadow-sm border border-slate-200 overflow-hidden">
          <div class="overflow-x-auto">
            <table class="w-full text-left border-collapse">
              <thead>
                <tr class="bg-slate-50 border-b border-slate-200">
                  <th class="p-4 font-semibold text-slate-600 text-xs uppercase">Мешканець</th>
                  <th class="p-4 font-semibold text-slate-600 text-xs uppercase">Договір</th>
                  <th class="p-4 font-semibold text-slate-600 text-xs uppercase">Місце</th>
                  <th class="p-4 font-semibold text-slate-600 text-xs uppercase">Термін</th>
                  <th class="p-4 font-semibold text-slate-600 text-xs uppercase text-right">Дії</th>
                </tr>
              </thead>
              <tbody id="residents"></tbody>
            </table>
          </div>
        </div>
      </section>
    </div>`;

  let dormitoryId = null;
  let residents = [];
  const appsBox = container.querySelector('#apps');
  const tbody = container.querySelector('#residents');
  const relocateBox = container.querySelector('#relocate');
  const filter = container.querySelector('#filter');
  const count = container.querySelector('#count');

  // ---------- заяви ----------
  const loadApplications = async () => {
    const apps = await withMessage(container, () => api(`/settlement-applications?dormitoryId=${dormitoryId}&status=PENDING`));
    appsBox.innerHTML = (apps ?? []).map((a) => `
      <div class="${CARD} flex flex-wrap items-center justify-between gap-3 text-sm">
        <div>
          <span class="font-bold text-slate-800">${esc(a.fullName)}</span>
          <span class="text-slate-500 ml-2">заява №${a.id}, ${new Date(a.createdAt).toLocaleDateString('uk-UA')}</span>
          <div class="text-xs text-slate-500 mt-1">
            Курс: <b>${a.course ?? '—'}</b> · група: <b>${esc(a.groupName ?? '—')}</b>
            ${a.benefitsInfo ? ` · <span class="text-amber-700 bg-amber-50 px-1.5 py-0.5 rounded">пільги: ${esc(a.benefitsInfo)}</span>` : ''}
          </div>
        </div>
        <div class="flex gap-2">
          <button data-settle="${a.id}" class="${BTN}">
            <i class="fa-solid fa-user-check"></i> Поселити
          </button>
          <button data-reject="${a.id}" class="text-rose-600 hover:text-rose-800 font-medium px-3 py-2 rounded-lg hover:bg-rose-50">
            <i class="fa-solid fa-xmark mr-1"></i> Відхилити
          </button>
        </div>
      </div>`).join('') || '<p class="text-sm text-slate-500 bg-white p-4 rounded-xl border border-slate-200">Заяв, що очікують розгляду, немає</p>';

    appsBox.querySelectorAll('[data-settle]').forEach((b) => b.addEventListener('click', () =>
      openSettle((apps ?? []).find((a) => a.id === Number(b.dataset.settle)))));

    appsBox.querySelectorAll('[data-reject]').forEach((b) => b.addEventListener('click', async () => {
      if (!confirm('Відхилити цю заяву?')) return;
      await withMessage(container, () => api(`/settlement-applications/${b.dataset.reject}/reject`, { method: 'PATCH' }), 'Заяву відхилено');
      await loadApplications();
    }));
  };

  // ---------- поселення за заявою (D-18): без переходу в «Номерний фонд» ----------
  const settleBox = container.querySelector('#settleBox');

  async function openSettle(app) {
    if (!app) return;
    const free = await withMessage(container, () => api(`/dormitories/${dormitoryId}/free-beds`));
    if (!free) return;
    const today = new Date().toISOString().slice(0, 10);

    settleBox.innerHTML = `
      <form class="${CARD} border-l-4 border-l-emerald-600 space-y-4 mb-3 fade-in">
        <div class="flex justify-between items-start gap-3">
          <div>
            <h4 class="text-base font-bold text-slate-800">Поселення за заявою №${app.id}</h4>
            <p class="text-sm text-slate-600 mt-0.5">${esc(app.fullName)}</p>
          </div>
          <button type="button" data-close class="text-slate-400 hover:text-slate-600"><i class="fa-solid fa-xmark"></i></button>
        </div>
        ${free.length ? `
        <div>
          <label class="block text-xs font-semibold text-slate-600 uppercase mb-1">Вільне ліжко-місце</label>
          <select name="bedId" class="${INPUT}" required>
            ${free.map((b) => `<option value="${b.bedId}">Поверх ${b.floor} · кім. ${esc(b.roomNumber)} · ліжко ${b.bedNumber}</option>`).join('')}
          </select>
          <p class="text-xs text-slate-500 mt-1">Кімнату можна також обрати на карті в розділі «Номерний фонд».</p>
        </div>
        <div>
          <label class="block text-xs font-semibold text-slate-600 uppercase mb-1">Номер договору</label>
          <input name="contractNumber" maxlength="50" placeholder="Наприклад: 44-2026/ІО" required class="${INPUT}">
        </div>
        <div class="grid grid-cols-2 gap-3">
          <div>
            <label class="block text-xs font-semibold text-slate-600 uppercase mb-1">Початок проживання</label>
            <input name="startDate" type="date" value="${today}" min="2000-01-01" max="2100-12-31" required class="${INPUT}">
          </div>
          <div>
            <label class="block text-xs font-semibold text-slate-600 uppercase mb-1">Кінець проживання</label>
            <input name="endDate" type="date" min="2000-01-01" max="2100-12-31" required class="${INPUT}">
          </div>
        </div>
        <button class="${BTN}"><i class="fa-solid fa-user-check"></i> Поселити мешканця</button>`
        : '<p class="text-sm text-amber-700 bg-amber-50 border border-amber-200 p-3 rounded-lg">У гуртожитку немає вільних місць.</p>'}
      </form>`;

    const form = settleBox.querySelector('form');
    form.querySelector('[data-close]').addEventListener('click', () => { settleBox.innerHTML = ''; });
    form.addEventListener('submit', async (e) => {
      e.preventDefault();
      const d = Object.fromEntries(new FormData(form));
      const body = {
        applicationId: app.id,
        bedId: Number(d.bedId),
        contractNumber: d.contractNumber.trim(),
        startDate: d.startDate,
        endDate: d.endDate,
      };
      const ok = await withMessage(container, () => api('/settlements', { method: 'POST', body }),
        `${app.fullName} поселено за договором № ${body.contractNumber}`);
      if (ok) {
        settleBox.innerHTML = '';
        await Promise.all([loadApplications(), loadResidents()]);
      }
    });
    settleBox.scrollIntoView({ behavior: 'smooth', block: 'center' });
  }

  // ---------- проживаючі ----------
  const drawResidents = () => {
    const q = filter.value.trim().toLowerCase();
    const rows = residents.filter((r) =>
      !q || r.fullName.toLowerCase().includes(q) || r.contractNumber.toLowerCase().includes(q));
    count.textContent = rows.length === residents.length ? residents.length : `${rows.length} з ${residents.length}`;

    tbody.innerHTML = rows.map((r) => `
      <tr class="hover:bg-slate-50 transition-colors border-b border-slate-100">
        <td class="p-4 text-sm font-semibold text-slate-800">${esc(r.fullName)}</td>
        <td class="p-4 text-sm text-slate-700">№ ${esc(r.contractNumber)}</td>
        <td class="p-4 text-sm text-slate-700">Кім. ${esc(r.roomNumber)}, ліжко ${r.bedNumber}</td>
        <td class="p-4 text-xs text-slate-500">${r.startDate} — ${r.endDate}</td>
        <td class="p-4 text-right whitespace-nowrap">
          <button data-terms="${r.id}" class="text-sm font-medium text-indigo-600 bg-indigo-50 hover:bg-indigo-100 px-3 py-1.5 rounded-lg transition-colors mr-1">
            <i class="fa-solid fa-calendar-days mr-1"></i> Термін
          </button>
          <button data-move="${r.id}" class="text-sm font-medium text-blue-600 bg-blue-50 hover:bg-blue-100 px-3 py-1.5 rounded-lg transition-colors">
            <i class="fa-solid fa-right-left mr-1"></i> Переселити
          </button>
          <button data-out="${r.id}" class="text-sm font-medium text-rose-600 bg-rose-50 hover:bg-rose-100 px-3 py-1.5 rounded-lg transition-colors ml-1">
            <i class="fa-solid fa-person-walking-luggage mr-1"></i> Виселити
          </button>
        </td>
      </tr>`).join('') || `<tr><td colspan="5" class="p-8 text-center text-slate-500 text-sm">${
        residents.length ? 'За вашим запитом нікого не знайдено' : 'У гуртожитку немає активних договорів'}</td></tr>`;

    tbody.querySelectorAll('[data-out]').forEach((b) => b.addEventListener('click', () => evict(Number(b.dataset.out))));
    tbody.querySelectorAll('[data-terms]').forEach((b) => b.addEventListener('click', () => {
      const r = find(Number(b.dataset.terms));
      if (r) openTermsEditor(container, relocateBox, { settlementId: r.id, ...r }, loadResidents);
    }));
    tbody.querySelectorAll('[data-move]').forEach((b) => b.addEventListener('click', () => openRelocate(Number(b.dataset.move))));
  };

  const loadResidents = async () => {
    const rows = await withMessage(container, () => api(`/settlements?dormitoryId=${dormitoryId}`));
    residents = rows ?? [];
    drawResidents();
  };

  const find = (id) => residents.find((r) => r.id === id);
  const describe = (r) => `${r.fullName}, договір № ${r.contractNumber}, кімната ${r.roomNumber}, ліжко ${r.bedNumber}`;

  // ---------- виселення ----------
  async function evict(id) {
    const r = find(id);
    if (!r || !confirm(`Виселити мешканця?\n\n${describe(r)}\n\nДоговір буде закрито, ліжко звільниться.`)) return;
    await withMessage(container, () => api(`/settlements/${id}/move-out`, { method: 'PATCH' }), `Мешканця ${r.fullName} виселено`);
    relocateBox.innerHTML = '';
    await loadResidents();
  }

  // ---------- переселення ----------
  async function openRelocate(id) {
    const r = find(id);
    if (!r) return;
    const free = await withMessage(container, () => api(`/dormitories/${dormitoryId}/free-beds`));
    if (!free) return;

    relocateBox.innerHTML = `
      <form class="${CARD} border-l-4 border-l-blue-600 space-y-4 mb-4 fade-in">
        <div class="flex justify-between items-start gap-3">
          <div>
            <h4 class="text-base font-bold text-slate-800">Переселення мешканця</h4>
            <p class="text-sm text-slate-600 mt-0.5">${esc(r.fullName)} · договір № ${esc(r.contractNumber)} · зараз: кім. ${esc(r.roomNumber)}, ліжко ${r.bedNumber}</p>
          </div>
          <button type="button" data-close class="text-slate-400 hover:text-slate-600"><i class="fa-solid fa-xmark"></i></button>
        </div>
        ${free.length ? `
        <div>
          <label class="block text-xs font-semibold text-slate-600 uppercase mb-1">Нове ліжко-місце</label>
          <select name="bedId" class="${INPUT}" required>
            ${free.map((b) => `<option value="${b.bedId}">Поверх ${b.floor} · кім. ${esc(b.roomNumber)} · ліжко ${b.bedNumber}</option>`).join('')}
          </select>
        </div>
        <button class="${BTN}"><i class="fa-solid fa-right-left"></i> Переселити</button>`
        : '<p class="text-sm text-amber-700 bg-amber-50 border border-amber-200 p-3 rounded-lg">У гуртожитку немає вільних місць для переселення.</p>'}
      </form>`;

    const form = relocateBox.querySelector('form');
    form.querySelector('[data-close]').addEventListener('click', () => { relocateBox.innerHTML = ''; });
    form.addEventListener('submit', async (e) => {
      e.preventDefault();
      const bedId = Number(new FormData(form).get('bedId'));
      const target = free.find((b) => b.bedId === bedId);
      const ok = await withMessage(container,
        () => api(`/settlements/${id}/bed`, { method: 'PATCH', body: { bedId } }),
        `${r.fullName} переселено в кімнату ${target ? target.roomNumber : ''}, ліжко ${target ? target.bedNumber : ''}`);
      if (ok) {
        relocateBox.innerHTML = '';
        await loadResidents();
      }
    });
    relocateBox.scrollIntoView({ behavior: 'smooth', block: 'center' });
  }

  filter.addEventListener('input', drawResidents);
  await dormitorySelect(container, async (id) => {
    dormitoryId = id;
    relocateBox.innerHTML = '';
    settleBox.innerHTML = '';
    filter.value = '';
    await Promise.all([loadApplications(), loadResidents()]);
  });
}