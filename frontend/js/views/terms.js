// FR-09: зміна термінів проживання за договором (завідуюча свого гуртожитку або адміністратор).
import { api } from '../api.js';
import { esc, withMessage, BTN, INPUT, CARD } from '../ui.js';

/**
 * Показує в box форму зміни термінів.
 * @param {{settlementId:number, fullName:string, contractNumber:string, startDate:string, endDate:string}} s
 */
export function openTermsEditor(container, box, s, onSaved) {
  box.innerHTML = `
    <form class="${CARD} border-l-4 border-l-indigo-600 space-y-4 mb-4 fade-in">
      <div class="flex justify-between items-start gap-3">
        <div>
          <h4 class="text-base font-bold text-slate-800">Терміни проживання</h4>
          <p class="text-sm text-slate-600 mt-0.5">${esc(s.fullName)} · договір № ${esc(s.contractNumber)}</p>
        </div>
        <button type="button" data-close class="text-slate-400 hover:text-slate-600"><i class="fa-solid fa-xmark"></i></button>
      </div>
      <div class="grid grid-cols-2 gap-3">
        <div>
          <label class="block text-xs font-semibold text-slate-600 uppercase mb-1">Початок проживання</label>
          <input name="startDate" type="date" value="${esc(s.startDate)}" min="2000-01-01" max="2100-12-31" required class="${INPUT}">
        </div>
        <div>
          <label class="block text-xs font-semibold text-slate-600 uppercase mb-1">Кінець проживання</label>
          <input name="endDate" type="date" value="${esc(s.endDate)}" min="2000-01-01" max="2100-12-31" required class="${INPUT}">
        </div>
      </div>
      <button class="${BTN}"><i class="fa-solid fa-calendar-check"></i> Зберегти терміни</button>
    </form>`;

  const form = box.querySelector('form');
  form.querySelector('[data-close]').addEventListener('click', () => { box.innerHTML = ''; });
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    const d = Object.fromEntries(new FormData(form));
    if (d.startDate > d.endDate) {
      withMessage(container, () => Promise.reject(new Error('Дата початку не може бути пізнішою за дату завершення')));
      return;
    }
    const saved = await withMessage(container,
      () => api(`/settlements/${s.settlementId}`, { method: 'PATCH', body: { startDate: d.startDate, endDate: d.endDate } }),
      `Терміни договору № ${s.contractNumber} оновлено`);
    if (saved) {
      box.innerHTML = '';
      await onSaved?.(saved);
    }
  });
  box.scrollIntoView({ behavior: 'smooth', block: 'center' });
}
