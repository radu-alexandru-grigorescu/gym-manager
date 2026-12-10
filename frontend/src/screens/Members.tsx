import { useMemo, useState, type FormEvent } from 'react';
import { History as HistoryIcon, Pencil, Plus, RefreshCw, Trash2 } from 'lucide-react';
import { members as membersApi, subscriptions as subsApi } from '../api/endpoints';
import type { Member, Subscription } from '../api/types';
import { useI18n } from '../i18n';
import { useAsync } from '../useAsync';
import { ErrorBanner, Field, Modal, Pagination, StatusBadge, errorMessage } from '../components/ui';
import { addDays, emptyToNull, fullName, memberStatus, todayIso, toNumberOrNull, type MemberStatus } from '../utils';

const PAGE_SIZE = 10;

type Dialog =
  | { kind: 'edit'; member: Member | null }
  | { kind: 'renew'; member: Member }
  | { kind: 'history'; member: Member }
  | null;

export function Members() {
  const { t, formatDate } = useI18n();
  const { data, loading, error, reload, setError } = useAsync(() => Promise.all([membersApi.all(), subsApi.all()]));
  const [members, subs] = data ?? [[], []];
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState<MemberStatus | 'all'>('all');
  const [page, setPage] = useState(1);
  const [dialog, setDialog] = useState<Dialog>(null);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return members
      .filter((m) => status === 'all' || memberStatus(m) === status)
      .filter((m) => !q || [fullName(m), m.email, m.phone].some((v) => v?.toLowerCase().includes(q)))
      .sort((a, b) => fullName(a).localeCompare(fullName(b)));
  }, [members, search, status]);

  const pages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
  const current = Math.min(page, pages);
  const visible = filtered.slice((current - 1) * PAGE_SIZE, current * PAGE_SIZE);
  const subName = (id: number | null) => subs.find((s) => s.id === id)?.subscriptionName ?? '—';

  async function remove(m: Member) {
    if (!confirm(t('common.confirmDelete', { name: fullName(m) }))) return;
    try {
      await membersApi.remove(m.id!);
      await reload();
    } catch (e) {
      setError(errorMessage(e));
    }
  }

  const closeAndReload = () => { setDialog(null); void reload(); };

  return (
    <section>
      <div className="page-header">
        <h1>{t('members.title')}</h1>
        <button className="btn btn-primary" onClick={() => setDialog({ kind: 'edit', member: null })}>
          <Plus size={16} /> {t('members.add')}
        </button>
      </div>
      <ErrorBanner error={error} />

      <div className="toolbar">
        <input className="search" placeholder={t('common.search')} value={search}
          onChange={(e) => { setSearch(e.target.value); setPage(1); }} />
        <select value={status} onChange={(e) => { setStatus(e.target.value as MemberStatus | 'all'); setPage(1); }}
          aria-label={t('members.status')}>
          <option value="all">{t('common.all')}</option>
          {(['active', 'expiring', 'expired', 'none'] as const).map((s) => <option key={s} value={s}>{t(`status.${s}`)}</option>)}
        </select>
      </div>

      <div className="card table-card">
        <table>
          <thead>
            <tr>
              <th>{t('members.name')}</th>
              <th>{t('members.email')}</th>
              <th>{t('members.phone')}</th>
              <th>{t('members.subscription')}</th>
              <th>{t('members.validUntil')}</th>
              <th>{t('members.status')}</th>
              <th className="actions">{t('common.actions')}</th>
            </tr>
          </thead>
          <tbody>
            {loading && members.length === 0 ? (
              <tr><td colSpan={7} className="muted center">{t('common.loading')}</td></tr>
            ) : visible.length === 0 ? (
              <tr><td colSpan={7} className="muted center">{t('common.empty')}</td></tr>
            ) : visible.map((m) => (
              <tr key={m.id}>
                <td><strong>{fullName(m)}</strong></td>
                <td>{m.email}</td>
                <td>{m.phone ?? '—'}</td>
                <td>{subName(m.idSubscription)}</td>
                <td>{formatDate(m.dateEnd)}</td>
                <td><StatusBadge status={memberStatus(m)} /></td>
                <td className="actions">
                  <button className="icon-btn" title={t('members.renew')} aria-label={t('members.renew')}
                    onClick={() => setDialog({ kind: 'renew', member: m })}><RefreshCw size={16} /></button>
                  <button className="icon-btn" title={t('members.history')} aria-label={t('members.history')}
                    onClick={() => setDialog({ kind: 'history', member: m })}><HistoryIcon size={16} /></button>
                  <button className="icon-btn" title={t('common.edit')} aria-label={t('common.edit')}
                    onClick={() => setDialog({ kind: 'edit', member: m })}><Pencil size={16} /></button>
                  <button className="icon-btn danger" title={t('common.delete')} aria-label={t('common.delete')}
                    onClick={() => remove(m)}><Trash2 size={16} /></button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <Pagination page={current} pages={pages} onPage={setPage} />

      {dialog?.kind === 'edit' && <MemberForm member={dialog.member} onClose={() => setDialog(null)} onSaved={closeAndReload} />}
      {dialog?.kind === 'renew' && <RenewForm member={dialog.member} subs={subs} onClose={() => setDialog(null)} onSaved={closeAndReload} />}
      {dialog?.kind === 'history' && <MemberHistory member={dialog.member} subs={subs} onClose={() => setDialog(null)} />}
    </section>
  );
}

function MemberForm({ member, onClose, onSaved }: { member: Member | null; onClose: () => void; onSaved: () => void }) {
  const { t } = useI18n();
  const [form, setForm] = useState({
    familyName: member?.familyName ?? '',
    personalName: member?.personalName ?? '',
    email: member?.email ?? '',
    phone: member?.phone ?? '',
    dateRegister: member?.dateRegister?.slice(0, 10) ?? todayIso(),
    observations: member?.observations ?? '',
  });
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const set = (k: keyof typeof form) => (e: { target: { value: string } }) => setForm({ ...form, [k]: e.target.value });

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    try {
      const body: Member = {
        // keep the subscription fields, which are changed through "Renew"
        idSubscription: member?.idSubscription ?? null,
        dateStart: member?.dateStart ?? null,
        dateEnd: member?.dateEnd ?? null,
        familyName: form.familyName.trim(),
        personalName: form.personalName.trim(),
        email: form.email.trim(),
        phone: emptyToNull(form.phone),
        dateRegister: emptyToNull(form.dateRegister),
        observations: emptyToNull(form.observations),
      };
      if (member?.id) await membersApi.update(member.id, body);
      else await membersApi.create(body);
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  }

  return (
    <Modal title={member ? t('members.edit') : t('members.add')} onClose={onClose}
      footer={<>
        <button type="button" className="btn" onClick={onClose}>{t('common.cancel')}</button>
        <button type="submit" form="member-form" className="btn btn-primary" disabled={busy}>{t('common.save')}</button>
      </>}>
      <form id="member-form" className="form-grid" onSubmit={submit}>
        <Field label={t('members.familyName')}><input value={form.familyName} onChange={set('familyName')} required autoFocus /></Field>
        <Field label={t('members.personalName')}><input value={form.personalName} onChange={set('personalName')} required /></Field>
        <Field label={t('members.email')}><input type="email" value={form.email} onChange={set('email')} required /></Field>
        <Field label={t('members.phone')}><input type="tel" value={form.phone} onChange={set('phone')} /></Field>
        <Field label={t('members.registered')}><input type="date" value={form.dateRegister} onChange={set('dateRegister')} /></Field>
        <Field label={t('common.observations')} wide><textarea rows={3} value={form.observations} onChange={set('observations')} /></Field>
        {error && <div className="error-banner wide" role="alert">{t('common.error', { message: error })}</div>}
      </form>
    </Modal>
  );
}

function RenewForm({ member, subs, onClose, onSaved }: {
  member: Member; subs: Subscription[]; onClose: () => void; onSaved: () => void;
}) {
  const { t } = useI18n();
  // Continue from the current subscription if it hasn't ended yet, otherwise start today.
  const start = member.dateEnd && member.dateEnd.slice(0, 10) >= todayIso() ? addDays(member.dateEnd.slice(0, 10), 1) : todayIso();
  const initialSub = subs.find((s) => s.id === member.idSubscription) ?? null;
  const [form, setForm] = useState({
    idPackage: initialSub?.id ? String(initialSub.id) : '',
    dateStart: start,
    dateEnd: initialSub?.length ? addDays(start, initialSub.length - 1) : '',
    value: initialSub?.value != null ? String(initialSub.value) : '',
    observations: '',
  });
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  function pickSub(id: string) {
    const s = subs.find((x) => String(x.id) === id);
    setForm({
      ...form,
      idPackage: id,
      dateEnd: s?.length ? addDays(form.dateStart, s.length - 1) : form.dateEnd,
      value: s?.value != null ? String(s.value) : form.value,
    });
  }

  function changeStart(dateStart: string) {
    const s = subs.find((x) => String(x.id) === form.idPackage);
    setForm({ ...form, dateStart, dateEnd: s?.length && dateStart ? addDays(dateStart, s.length - 1) : form.dateEnd });
  }

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    try {
      await membersApi.renew(member.id!, {
        idPackage: Number(form.idPackage),
        dateStart: form.dateStart,
        dateEnd: form.dateEnd,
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
    <Modal title={t('renew.title', { name: fullName(member) })} onClose={onClose}
      footer={<>
        <button type="button" className="btn" onClick={onClose}>{t('common.cancel')}</button>
        <button type="submit" form="renew-form" className="btn btn-primary" disabled={busy}>{t('renew.submit')}</button>
      </>}>
      <form id="renew-form" className="form-grid" onSubmit={submit}>
        <Field label={t('renew.subscription')} wide>
          <select value={form.idPackage} onChange={(e) => pickSub(e.target.value)} required autoFocus>
            <option value="" disabled>{t('renew.choose')}</option>
            {subs.map((s) => <option key={s.id} value={s.id}>{s.subscriptionName}</option>)}
          </select>
        </Field>
        <Field label={t('common.startDate')}><input type="date" value={form.dateStart} onChange={(e) => changeStart(e.target.value)} required /></Field>
        <Field label={t('common.endDate')}><input type="date" value={form.dateEnd} min={form.dateStart}
          onChange={(e) => setForm({ ...form, dateEnd: e.target.value })} required /></Field>
        <Field label={t('common.value')}><input type="number" min={0} value={form.value}
          onChange={(e) => setForm({ ...form, value: e.target.value })} /></Field>
        <Field label={t('common.observations')} wide><textarea rows={2} value={form.observations}
          onChange={(e) => setForm({ ...form, observations: e.target.value })} /></Field>
        <p className="muted wide small">{t('renew.hint')}</p>
        {error && <div className="error-banner wide" role="alert">{t('common.error', { message: error })}</div>}
      </form>
    </Modal>
  );
}

function MemberHistory({ member, subs, onClose }: { member: Member; subs: Subscription[]; onClose: () => void }) {
  const { t, formatDate, formatMoney } = useI18n();
  const { data, loading, error } = useAsync(() => membersApi.history(member.id!), [member.id]);
  const rows = [...(data ?? [])].sort((a, b) => (b.dateStart ?? '').localeCompare(a.dateStart ?? ''));

  return (
    <Modal title={t('members.historyOf', { name: fullName(member) })} onClose={onClose}>
      <ErrorBanner error={error} />
      {loading ? <p className="muted">{t('common.loading')}</p>
        : rows.length === 0 ? <p className="muted">{t('members.noHistory')}</p>
        : (
          <table>
            <thead>
              <tr>
                <th>{t('history.subscription')}</th>
                <th>{t('common.startDate')}</th>
                <th>{t('common.endDate')}</th>
                <th className="num">{t('common.value')}</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((h) => (
                <tr key={h.id}>
                  <td>{subs.find((s) => s.id === h.idPackage)?.subscriptionName ?? t('history.unknown', { id: h.idPackage })}</td>
                  <td>{formatDate(h.dateStart)}</td>
                  <td>{formatDate(h.dateEnd)}</td>
                  <td className="num">{formatMoney(h.value)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
    </Modal>
  );
}
