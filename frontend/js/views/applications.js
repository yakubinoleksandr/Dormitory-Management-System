// Завідуюча: розгляд заяв на поселення (відхилення/поселення), виселення, переселення (FR-07–FR-09).
import { api } from '../api.js';
import { navigate } from '../router.js';
import { esc, dormitorySelect, withMessage, BTN, INPUT, CARD } from '../ui.js';

export async function renderApplications(container) {
  container.innerHTML = `
    <div class="max-w-4xl mx-auto space-y-6">
      <div class="bg-white p-4 rounded-xl shadow-sm border border-slate-200 w-80" data-dorm></div>
      <p data-msg></p>

      <div>
        <h3 class="text-lg font-bold text-slate-800 mb-3 flex items-center gap-2">
          <i class="fa-solid fa-clock text-amber-500"></i> Заяви на поселення (очікують розгляду)
        </h3>
        <div id="apps" class="space-y-2.5"></div>
      </div>

      <!-- Допоміжний пошук ID договору за ПІБ або номером договору (D-04) -->
      <div class="${CARD} bg-slate-50/70 space-y-3">
        <h3 class="text-sm font-bold text-slate-700 flex items-center gap-2">
          <i class="fa-solid fa-magnifying-glass text-blue-600"></i> Швидкий пошук договору мешканця (за ПІБ або номером договору)
        </h3>
        <div class="flex gap-2">
          <input id="quickSearchInput" placeholder="Введіть ПІБ або номер договору (наприклад: 44-2026)..." class="${INPUT}">
          <button type="button" id="quickSearchBtn" class="${BTN}">Знайти договір</button>
        </div>
        <div id="quickSearchResults" class="space-y-2"></div>
      </div>

      <div class="grid md:grid-cols-2 gap-6 pt-2">
        <form id="moveout" class="${CARD} space-y-4 border-l-4 border-l-rose-500">
          <h3 class="text-base font-bold text-slate-800 flex items-center gap-2">
            <i class="fa-solid fa-door-open text-rose-500"></i> Виселення за договором
          </h3>
          <div>
            <label class="block text-xs font-semibold text-slate-600 uppercase mb-1">Внутрішній ID договору поселення</label>
            <input id="moveoutIdInput" name="id" type="number" min="1" placeholder="Оберіть через пошук вище або введіть ID" required class="${INPUT}">
          </div>
          <button class="bg-rose-600 hover:bg-rose-700 text-white rounded-lg px-4 py-2 text-sm font-medium transition-colors shadow-sm w-full">
            Оформити виселення
          </button>
        </form>

        <form id="move" class="${CARD} space-y-4 border-l-4 border-l-blue-600">
          <h3 class="text-base font-bold text-slate-800 flex items-center gap-2">
            <i class="fa-solid fa-arrows-rotate text-blue-600"></i> Переселення в межах гуртожитку
          </h3>
          <div class="grid grid-cols-2 gap-3">
            <div>
              <label class="block text-xs font-semibold text-slate-600 uppercase mb-1">ID договору</label>
              <input id="moveIdInput" name="id" type="number" min="1" placeholder="ID договору" required class="${INPUT}">
            </div>
            <div>
              <label class="block text-xs font-semibold text-slate-600 uppercase mb-1">ID нового ліжка</label>
              <input name="bedId" type="number" min="1" placeholder="ID ліжка" required class="${INPUT}">
            </div>
          </div>
          <button class="${BTN} w-full">Переселити мешканця</button>
        </form>
      </div>
    </div>`;

  let dormitoryId = null;
  const list = container.querySelector('#apps');

  const load = async () => {
    const apps = await withMessage(container, () => api(`/settlement-applications?dormitoryId=${dormitoryId}&status=PENDING`));
    list.innerHTML = (apps ?? []).map((a) => `
      <div class="${CARD} flex flex-wrap justify-between items-center gap-4 hover:shadow-md transition-shadow">
        <div class="flex items-center gap-3">
          <div class="w-10 h-10 rounded-full bg-blue-50 text-blue-600 flex items-center justify-center font-bold">
            #${a.id}
          </div>
          <div>
            <div class="font-bold text-slate-800">${esc(a.fullName)}</div>
            <div class="text-xs text-slate-500">Подано: ${new Date(a.createdAt).toLocaleDateString('uk-UA')}</div>
          </div>
        </div>
        <div class="flex items-center gap-2">
          <button data-settle="${a.id}" class="${BTN}">
            <i class="fa-solid fa-bed"></i> Поселити
          </button>
          <button data-reject="${a.id}" class="text-sm font-medium text-rose-600 bg-rose-50 hover:bg-rose-100 border border-rose-200 px-3 py-2 rounded-lg transition-colors">
            <i class="fa-solid fa-xmark mr-1"></i> Відхилити
          </button>
        </div>
      </div>`).join('') || '<p class="text-sm text-slate-500 text-center py-6 bg-white rounded-xl border border-slate-200">Нових заяв на поселення немає</p>';

    list.querySelectorAll('[data-settle]').forEach((b) => b.addEventListener('click', () => {
      sessionStorage.setItem('dms.settleAppId', b.dataset.settle);
      sessionStorage.setItem('dms.settleDormId', String(dormitoryId));
      navigate('/rooms');
    }));

    list.querySelectorAll('[data-reject]').forEach((b) => b.addEventListener('click', async () => {
      await withMessage(container, () => api(`/settlement-applications/${b.dataset.reject}/reject`, { method: 'PATCH' }), 'Заяву відхилено');
      await load();
    }));
  };

  // Швидкий пошук договору для D-04
  container.querySelector('#quickSearchBtn').addEventListener('click', async () => {
    const q = container.querySelector('#quickSearchInput').value.trim();
    if (q.length < 2) return;
    const resBox = container.querySelector('#quickSearchResults');
    const data = await withMessage(container, () => api(`/search?q=${encodeURIComponent(q)}`));
    if (!data) return;
    resBox.innerHTML = data.residents.length ? data.residents.map((r) => `
      <div class="bg-white p-3 rounded-lg border border-slate-200 flex flex-wrap justify-between items-center gap-2 text-xs">
        <div>
          <span class="font-bold text-slate-800">${esc(r.fullName)}</span> •
          Договір № <b>${esc(r.contractNumber)}</b> (ID запису: <b>${r.settlementId ?? r.id ?? '—'}</b>) •
          Кімната ${esc(r.roomNumber)}
        </div>
        ${(r.settlementId || r.id) ? `
        <button type="button" data-pick-id="${r.settlementId ?? r.id}" class="text-blue-600 font-semibold hover:underline">
          Підставити ID у форми
        </button>` : ''}
      </div>`).join('') : '<p class="text-xs text-slate-500">Активних договорів за запитом не знайдено</p>';

    resBox.querySelectorAll('[data-pick-id]').forEach((btn) => btn.addEventListener('click', () => {
      container.querySelector('#moveoutIdInput').value = btn.dataset.pickId;
      container.querySelector('#moveIdInput').value = btn.dataset.pickId;
    }));
  });

  container.querySelector('#moveout').addEventListener('submit', async (e) => {
    e.preventDefault();
    const id = new FormData(e.target).get('id');
    const r = await withMessage(container, () => api(`/settlements/${id}/move-out`, { method: 'PATCH' }), 'Мешканця успішно виселено');
    if (r !== null) e.target.reset();
  });

  container.querySelector('#move').addEventListener('submit', async (e) => {
    e.preventDefault();
    const d = Object.fromEntries(new FormData(e.target));
    const r = await withMessage(container, () => api(`/settlements/${d.id}/bed`, { method: 'PATCH', body: { bedId: Number(d.bedId) } }), 'Мешканця переселено');
    if (r !== null) e.target.reset();
  });

  await dormitorySelect(container, async (id) => { dormitoryId = id; await load(); });
}