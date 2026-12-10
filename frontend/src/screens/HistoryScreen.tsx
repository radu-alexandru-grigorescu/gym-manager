import { useState, type FormEvent } from 'react';
import { Pencil, Trash2 } from 'lucide-react';
import { history as historyApi, members as membersApi, subscriptions as subsApi } from '../api/endpoints';
import type { History, Member, Subscription } from '../api/types';
import { useI18n } from '../i18n';
import { useAsync } from '../useAsync';
import { ErrorBanner, Field, Modal, Pagination, errorMessage } from '../components/ui';
import { emptyToNull, fullName, toNumberOrNull } from '../utils';

const PAGE_SIZE = 10;

export function HistoryScreen() {
  const { t, formatDate, formatMoney } = useI18n();
  const [page, setPage] = useState(1);
  const lookups = useAsync(() => Promise.all([membersApi.all(), subsApi.all()]));
  const list = useAsync(() => historyApi.page(page, PAGE_SIZE), [page]);
  const [editing, setEditing] = useState<History | null>(null);
  const [members, subs] = lookups.data ?? [[] as Member[], [] as Subscription[]];

  const memberName = (id: number) => {
    const m = members.find((x) => x.id === id);
    return m ? fullName(m) : t('history.unknown', { id });
  };
  const subName = (id: number) => subs.find((s) => s.id === id)?.subscriptionName ?? t('history.unknown', { id });

  async function remove(h: History) {
    if (!confirm(t('common.confirmDelete', { name: `${memberName(h.idMember)} — ${subName(h.idPackage)}` }))) return;
    try {
      await historyApi.remove(h.id!);
      await list.reload();
    } catch (e) {
      list.setError(errorMessage(e));
    }
  }

  const rows = list.data?.items ?? [];
  const pages = list.data ? Math.max(1, Math.ceil(list.data.total / PAGE_SIZE)) : 1;

  return (
    <section>
      <h1>{t('history.title')}</h1>
      <ErrorBanner error={list.error ?? lookups.error} />
      <div className="card table-card">
        <table>
          <thead>
            <tr>
              <th>{t('history.member')}</th>
              <th>{t('history.subscription')}</th>
              <th>{t('common.startDate')}</th>
              <th>{t('common.endDate')}</th>
              <th className="num">{t('common.value')}</th>
              <th>{t('common.observations')}</th>
              <th className="actions">{t('common.actions')}</th>
            </tr>
          </thead>
          <tbody>
            {list.loading && rows.length === 0 ? (
              <tr><td colSpan={7} className="muted center">{t('common.loading')}</td></tr>
            ) : rows.length === 0 ? (
              <tr><td colSpan={7} className="muted center">{t('common.empty')}</td></tr>
            ) : rows.map((h) => (
              <tr key={h.id}>
                <td><strong>{memberName(h.idMember)}</strong></td>
                <td>{subName(h.idPackage)}</td>
                <td>{formatDate(h.dateStart)}</td>
                <td>{formatDate(h.dateEnd)}</td>
                <td className="num">{formatMoney(h.value)}</td>
                <td className="muted">{h.observations ?? ''}</td>
                <td className="actions">
                  <button className="icon-btn" title={t('common.edit')} aria-label={t('common.edit')}
                    onClick={() => setEditing(h)}><Pencil size={16} /></button>
                  <button className="icon-btn danger" title={t('common.delete')} aria-label={t('common.delete')}
                    onClick={() => remove(h)}><Trash2 size={16} /></button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <Pagination page={page} pages={pages} onPage={setPage} />

      {editing && (
        <HistoryForm entry={editing} subs={subs} memberName={memberName(editing.idMember)}
          onClose={() => setEditing(null)} onSaved={() => { setEditing(null); void list.reload(); }} />
      )}
    </section>
  );
}

function HistoryForm({ entry, subs, memberName, onClose, onSaved }: {
  entry: History; subs: Subscription[]; memberName: string; onClose: () => void; onSaved: () => void;
}) {
  const { t } = useI18n();
  const [form, setForm] = useState({
    idPackage: String(entry.idPackage),
    dateStart: entry.dateStart?.slice(0, 10) ?? '',
    dateEnd: entry.dateEnd?.slice(0, 10) ?? '',
    value: entry.value != null ? String(entry.value) : '',
    observations: entry.observations ?? '',
  });
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const set = (k: keyof typeof form) => (e: { target: { value: string } }) => setForm({ ...form, [k]: e.target.value });

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    try {
      await historyApi.update(entry.id!, {
        id: entry.id,
        idMember: entry.idMember,
        idPackage: Number(form.idPackage),
        dateStart: emptyToNull(form.dateStart),
        dateEnd: emptyToNull(form.dateEnd),
        value: toNumberOrNull(form.value),
        observations: emptyToNull(form.observations),
      });
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  }

  return (
    <Modal title={t('history.edit')} onClose={onClose}
      footer={<>
        <button type="button" className="btn" onClick={onClose}>{t('common.cancel')}</button>
        <button type="submit" form="history-form" className="btn btn-primary" disabled={busy}>{t('common.save')}</button>
      </>}>
      <form id="history-form" className="form-grid" onSubmit={submit}>
        <Field label={t('history.member')} wide><input value={memberName} readOnly /></Field>
        <Field label={t('history.subscription')} wide>
          <select value={form.idPackage} onChange={set('idPackage')} required>
            {subs.map((s) => <option key={s.id} value={s.id}>{s.subscriptionName}</option>)}
          </select>
        </Field>
        <Field label={t('common.startDate')}><input type="date" value={form.dateStart} onChange={set('dateStart')} required /></Field>
        <Field label={t('common.endDate')}><input type="date" value={form.dateEnd} min={form.dateStart} onChange={set('dateEnd')} required /></Field>
        <Field label={t('common.value')}><input type="number" min={0} value={form.value} onChange={set('value')} /></Field>
        <Field label={t('common.observations')} wide><textarea rows={2} value={form.observations} onChange={set('observations')} /></Field>
        {error && <div className="error-banner wide" role="alert">{t('common.error', { message: error })}</div>}
      </form>
    </Modal>
  );
}
