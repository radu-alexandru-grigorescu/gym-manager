import { useState, type FormEvent } from 'react';
import { Dumbbell } from 'lucide-react';
import { auth } from '../api/endpoints';
import { ApiError } from '../api/client';
import type { CurrentUser } from '../api/types';
import { useI18n } from '../i18n';
import { LanguageSwitch } from '../components/LanguageSwitch';
import { errorMessage } from '../components/ui';

export function Login({ onLoggedIn }: { onLoggedIn: (u: CurrentUser) => void }) {
  const { t } = useI18n();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await auth.login(username, password);
      onLoggedIn(await auth.me());
    } catch (err) {
      setError(err instanceof ApiError && err.status === 401 ? t('login.failed') : errorMessage(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="login-page">
      <div className="login-lang"><LanguageSwitch /></div>
      <form className="login-card" onSubmit={submit}>
        <div className="brand brand-large"><Dumbbell size={28} /> {t('app.name')}</div>
        <h1>{t('login.title')}</h1>
        <p className="muted">{t('login.subtitle')}</p>
        <label className="field">
          <span>{t('login.username')}</span>
          <input autoFocus autoComplete="username" value={username} onChange={(e) => setUsername(e.target.value)} required />
        </label>
        <label className="field">
          <span>{t('login.password')}</span>
          <input type="password" autoComplete="current-password" value={password}
            onChange={(e) => setPassword(e.target.value)} required />
        </label>
        {error && <div className="error-banner" role="alert">{error}</div>}
        <button className="btn btn-primary btn-block" disabled={busy}>{t('login.submit')}</button>
      </form>
    </div>
  );
}
