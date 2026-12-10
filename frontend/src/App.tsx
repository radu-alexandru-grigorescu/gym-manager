import { useEffect, useState } from 'react';
import { CreditCard, Dumbbell, History as HistoryIcon, LayoutDashboard, LogOut, Sparkles, Users } from 'lucide-react';
import { auth } from './api/endpoints';
import { setUnauthorizedHandler } from './api/client';
import type { CurrentUser } from './api/types';
import { useI18n, type MessageKey } from './i18n';
import { LanguageSwitch } from './components/LanguageSwitch';
import { Login } from './screens/Login';
import { Dashboard } from './screens/Dashboard';
import { Members } from './screens/Members';
import { Subscriptions } from './screens/Subscriptions';
import { HistoryScreen } from './screens/HistoryScreen';
import { Assistant } from './screens/Assistant';

const screens = {
  dashboard: { label: 'nav.dashboard', icon: LayoutDashboard, component: Dashboard },
  members: { label: 'nav.members', icon: Users, component: Members },
  subscriptions: { label: 'nav.subscriptions', icon: CreditCard, component: Subscriptions },
  history: { label: 'nav.history', icon: HistoryIcon, component: HistoryScreen },
  assistant: { label: 'nav.assistant', icon: Sparkles, component: Assistant },
} satisfies Record<string, { label: MessageKey; icon: unknown; component: () => JSX.Element }>;

type ScreenId = keyof typeof screens;

const screenFromHash = (): ScreenId => {
  const id = window.location.hash.replace(/^#\/?/, '');
  return id in screens ? (id as ScreenId) : 'dashboard';
};

export function App() {
  const { t } = useI18n();
  // undefined = still checking the session, null = signed out
  const [user, setUser] = useState<CurrentUser | null | undefined>(undefined);
  const [screen, setScreen] = useState<ScreenId>(screenFromHash);

  useEffect(() => {
    // Also makes Spring set the XSRF-TOKEN cookie needed for the login POST.
    auth.me().then(setUser, () => setUser(null));
    setUnauthorizedHandler(() => setUser(null));
    const onHash = () => setScreen(screenFromHash());
    window.addEventListener('hashchange', onHash);
    return () => {
      setUnauthorizedHandler(null);
      window.removeEventListener('hashchange', onHash);
    };
  }, []);

  async function logout() {
    try { await auth.logout(); } finally {
      setUser(null);
      void auth.me().catch(() => undefined); // fetch a fresh CSRF token for the next login
    }
  }

  if (user === undefined) return <div className="splash">{t('common.loading')}</div>;
  if (user === null) return <Login onLoggedIn={setUser} />;

  const Screen = screens[screen].component;
  const displayName = [user.personalName, user.familyName].filter(Boolean).join(' ') || user.username;

  return (
    <div className="layout">
      <aside className="sidebar">
        <div className="brand"><Dumbbell size={22} /> {t('app.name')}</div>
        <nav>
          {(Object.keys(screens) as ScreenId[]).map((id) => {
            const { label, icon: Icon } = screens[id];
            return (
              <a key={id} href={`#/${id}`} className={id === screen ? 'active' : ''}>
                <Icon size={18} /> {t(label)}
              </a>
            );
          })}
        </nav>
        <div className="sidebar-footer">
          <LanguageSwitch />
          <div className="user">{displayName}</div>
          <button className="btn btn-ghost" onClick={logout}><LogOut size={16} /> {t('nav.logout')}</button>
        </div>
      </aside>
      <main className="content">
        <Screen />
      </main>
    </div>
  );
}
