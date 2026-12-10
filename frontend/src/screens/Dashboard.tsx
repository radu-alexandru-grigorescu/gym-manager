import { useMemo } from 'react';
import { members as membersApi, subscriptions as subsApi } from '../api/endpoints';
import { useI18n } from '../i18n';
import { useAsync } from '../useAsync';
import { ErrorBanner, StatusBadge } from '../components/ui';
import { daysUntil, fullName, memberStatus } from '../utils';

export function Dashboard() {
  const { t, formatDate } = useI18n();
  const { data, loading, error } = useAsync(() => Promise.all([membersApi.all(), subsApi.all()]));
  const [members, subs] = data ?? [[], []];

  const stats = useMemo(() => {
    const counts = { active: 0, expiring: 0, expired: 0, none: 0 };
    for (const m of members) counts[memberStatus(m)]++;
    const expiring = members
      .filter((m) => memberStatus(m) === 'expiring')
      .sort((a, b) => (a.dateEnd ?? '').localeCompare(b.dateEnd ?? ''));
    return { counts, expiring };
  }, [members]);

  const subName = (id: number | null) => subs.find((s) => s.id === id)?.subscriptionName ?? '—';

  return (
    <section>
      <h1>{t('dashboard.title')}</h1>
      <ErrorBanner error={error} />
      <div className="stats">
        <Stat label={t('dashboard.totalMembers')} value={members.length} />
        <Stat label={t('dashboard.active')} value={stats.counts.active + stats.counts.expiring} tone="active" />
        <Stat label={t('dashboard.expiring')} value={stats.counts.expiring} tone="expiring" />
        <Stat label={t('dashboard.expired')} value={stats.counts.expired} tone="expired" />
      </div>

      <div className="card">
        <h2>{t('dashboard.expiringList')}</h2>
        {loading ? <p className="muted">{t('common.loading')}</p>
          : stats.expiring.length === 0 ? <p className="muted">{t('dashboard.noneExpiring')}</p>
          : (
            <ul className="expiring-list">
              {stats.expiring.map((m) => {
                const days = daysUntil(m.dateEnd!);
                return (
                  <li key={m.id}>
                    <div>
                      <strong>{fullName(m)}</strong>
                      <span className="muted"> · {subName(m.idSubscription)}</span>
                    </div>
                    <div className="expiring-right">
                      <span>{formatDate(m.dateEnd)}</span>
                      <StatusBadge status="expiring" />
                      <span className="muted">{days === 0 ? t('dashboard.today') : t('dashboard.daysLeft', { days })}</span>
                    </div>
                  </li>
                );
              })}
            </ul>
          )}
      </div>
    </section>
  );
}

function Stat({ label, value, tone }: { label: string; value: number; tone?: string }) {
  return (
    <div className={`stat ${tone ? `stat-${tone}` : ''}`}>
      <div className="stat-value">{value}</div>
      <div className="stat-label">{label}</div>
    </div>
  );
}
