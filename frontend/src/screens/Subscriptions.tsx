import { useState, type FormEvent } from 'react';
import { Pencil, Plus, Trash2 } from 'lucide-react';
import { subscriptions as subsApi } from '../api/endpoints';
import type { Subscription } from '../api/types';
import { useI18n } from '../i18n';
import { useAsync } from '../useAsync';
import { ErrorBanner, Field, Modal, errorMessage } from '../components/ui';
import { emptyToNull, toNumberOrNull } from '../utils';

export function Subscriptions() {
  const { t, formatMoney } = useI18n();
  const { data, loading, error, reload, setError } = useAsync(() => subsApi.all());
  const subs = data ?? [];
  const [editing, setEditing] = useState<Subscription | null | undefined>(undefined);

  async function remove(s: Subscription) {
    if (!confirm(t('common.confirmDelete', { name: s.subscriptionName }))) return;
    try {
      await subsApi.remove(s.id!);
      await reload();
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  return (
    <section>
      <div className="page-header">
        <h1>{t('subs.title')}</h1>
        <button className="btn btn-primary" onClick={() => setEditing(null)}><Plus size={16} /> {t('subs.add')}</button>
      </div>
      <ErrorBanner error={error} />

      <div className="card table-card">
        <table>
          <thead>
            <tr>
              <th>{t('subs.name')}</th>
              <th className="num">{t('subs.length')}</th>
              <th className="num">{t('subs.sessions')}</th>
              <th className="num">{t('common.value')}</th>
              <th>{t('common.observations')}</th>
              <th className="actions">{t('common.actions')}</th>
            </tr>
          </thead>
          <tbody>
            {loading && subs.length === 0 ? (
              <tr><td colSpan={6} className="muted center">{t('common.loading')}</td></tr>
            ) : subs.length === 0 ? (
              <tr><td colSpan={6} className="muted center">{t('common.empty')}</td></tr>
            ) : subs.map((s) => (
              <tr key={s.id}>
                <td><strong>{s.subscriptionName}</strong></td>
                <td className="num">{s.length ?? '—'}</td>
                <td className="num">{s.numberOfAppointments ?? t('subs.unlimited')}</td>
                <td className="num">{formatMoney(s.value)}</td>
                <td className="muted">{s.observations ?? ''}</td>
                <td className="actions">
                  <button className="icon-btn" title={t('common.edit')} aria-label={t('common.edit')}
                    onClick={() => setEditing(s)}><Pencil size={16} /></button>
                  <button className="icon-btn danger" title={t('common.delete')} aria-label={t('common.delete')}
                    onClick={() => remove(s)}><Trash2 size={16} /></button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {editing !== undefined && (
        <SubscriptionForm sub={editing} onClose={() => setEditing(undefined)}
          onSaved={() => { setEditing(undefined); void reload(); }} />
      )}
    </section>
  );
}

function SubscriptionForm({ sub, onClose, onSaved }: { sub: Subscription | null; onClose: () => void; onSaved: () => void }) {
  const { t } = useI18n();
  const [form, setForm] = useState({
    subscriptionName: sub?.subscriptionName ?? '',
    length: sub?.length != null ? String(sub.length) : '30',
    numberOfAppointments: sub?.numberOfAppointments != null ? String(sub.numberOfAppointments) : '',
    value: sub?.value != null ? String(sub.value) : '',
    observations: sub?.observations ?? '',
  });
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const set = (k: keyof typeof form) => (e: { target: { value: string } }) => setForm({ ...form, [k]: e.target.value });

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    try {
      const body: Subscription = {
        subscriptionName: form.subscriptionName.trim(),
        length: toNumberOrNull(form.length),
        numberOfAppointments: toNumberOrNull(form.numberOfAppointments),
        value: toNumberOrNull(form.value),
        observations: emptyToNull(form.observations),
        startDate: sub?.startDate ?? null,
        endDate: sub?.endDate ?? null,
      };
      if (sub?.id) await subsApi.update(sub.id, body);
      else await subsApi.create(body);
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  }

  return (
    <Modal title={sub ? t('subs.edit') : t('subs.add')} onClose={onClose}
      footer={<>
        <button type="button" className="btn" onClick={onClose}>{t('common.cancel')}</button>
        <button type="submit" form="sub-form" className="btn btn-primary" disabled={busy}>{t('common.save')}</button>
      </>}>
      <form id="sub-form" className="form-grid" onSubmit={submit}>
        <Field label={t('subs.name')} wide><input value={form.subscriptionName} onChange={set('subscriptionName')} required autoFocus /></Field>
        <Field label={t('subs.length')}><input type="number" min={1} value={form.length} onChange={set('length')} /></Field>
        <Field label={t('subs.sessions')}><input type="number" min={0} value={form.numberOfAppointments}
          onChange={set('numberOfAppointments')} placeholder={t('subs.unlimited')} /></Field>
        <Field label={t('common.value')}><input type="number" min={0} value={form.value} onChange={set('value')} /></Field>
        <Field label={t('common.observations')} wide><textarea rows={3} value={form.observations} onChange={set('observations')} /></Field>
        {error && <div className="error-banner wide" role="alert">{t('common.error', { message: error })}</div>}
      </form>
    </Modal>
  );
}
