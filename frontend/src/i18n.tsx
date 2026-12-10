/**
 * Minimal i18n: English is the source language, Romanian is a translation.
 * To add a string, add it to `en` first; TypeScript then requires it in `ro`.
 */
import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';

const en = {
  'app.name': 'Gym Manager',
  'nav.dashboard': 'Dashboard',
  'nav.members': 'Members',
  'nav.subscriptions': 'Subscriptions',
  'nav.history': 'History',
  'nav.assistant': 'Assistant',
  'nav.logout': 'Log out',
  'lang.label': 'Language',

  'login.title': 'Sign in',
  'login.subtitle': 'Sign in to manage your gym',
  'login.username': 'Username',
  'login.password': 'Password',
  'login.submit': 'Sign in',
  'login.failed': 'Incorrect username or password.',

  'common.add': 'Add',
  'common.edit': 'Edit',
  'common.delete': 'Delete',
  'common.save': 'Save',
  'common.cancel': 'Cancel',
  'common.close': 'Close',
  'common.search': 'Search…',
  'common.loading': 'Loading…',
  'common.empty': 'Nothing here yet.',
  'common.actions': 'Actions',
  'common.observations': 'Notes',
  'common.value': 'Price',
  'common.startDate': 'Start date',
  'common.endDate': 'End date',
  'common.prev': 'Previous',
  'common.next': 'Next',
  'common.pageOf': 'Page {page} of {pages}',
  'common.confirmDelete': 'Delete {name}? This cannot be undone.',
  'common.required': 'Required',
  'common.error': 'Something went wrong: {message}',
  'common.all': 'All',

  'status.active': 'Active',
  'status.expiring': 'Expiring soon',
  'status.expired': 'Expired',
  'status.none': 'No subscription',

  'dashboard.title': 'Dashboard',
  'dashboard.totalMembers': 'Members',
  'dashboard.active': 'Active',
  'dashboard.expiring': 'Expiring in 7 days',
  'dashboard.expired': 'Expired',
  'dashboard.expiringList': 'Subscriptions ending soon',
  'dashboard.noneExpiring': 'No subscriptions end in the next 7 days.',
  'dashboard.daysLeft': '{days} days left',
  'dashboard.today': 'ends today',

  'members.title': 'Members',
  'members.add': 'Add member',
  'members.edit': 'Edit member',
  'members.name': 'Name',
  'members.familyName': 'Last name',
  'members.personalName': 'First name',
  'members.email': 'Email',
  'members.phone': 'Phone',
  'members.registered': 'Registered',
  'members.subscription': 'Subscription',
  'members.validUntil': 'Valid until',
  'members.status': 'Status',
  'members.renew': 'Renew',
  'members.history': 'History',
  'members.historyOf': 'Subscription history: {name}',
  'members.noHistory': 'No subscriptions recorded for this member.',

  'renew.title': 'Renew subscription: {name}',
  'renew.subscription': 'Subscription',
  'renew.choose': 'Choose a subscription',
  'renew.hint': 'The end date is filled in from the subscription length (in days); you can change it.',
  'renew.submit': 'Renew',

  'subs.title': 'Subscriptions',
  'subs.add': 'Add subscription',
  'subs.edit': 'Edit subscription',
  'subs.name': 'Name',
  'subs.length': 'Length (days)',
  'subs.sessions': 'Sessions',
  'subs.unlimited': 'Unlimited',

  'history.title': 'Subscription history',
  'history.edit': 'Edit history entry',
  'history.member': 'Member',
  'history.subscription': 'Subscription',
  'history.unknown': 'Unknown (#{id})',

  'assistant.title': 'AI assistant',
  'assistant.subtitle': 'Ask about members, subscriptions and revenue. It can look things up but cannot change anything.',
  'assistant.placeholder': 'Ask a question… (Enter to send, Shift+Enter for a new line)',
  'assistant.send': 'Send',
  'assistant.new': 'New conversation',
  'assistant.thinking': 'Thinking… a local model can take a little while.',
  'assistant.notReady': 'The AI model {model} is not running or not downloaded yet.',
  'assistant.lookedUp': 'Looked up',
  'assistant.noLookup': 'Answered without looking anything up: check before relying on it.',
  'assistant.toolFailed': 'failed',
  'assistant.stats': '{model} · {seconds} s',
  'assistant.tooLong': 'This conversation is long. Start a new one to keep answers accurate.',
  'assistant.you': 'You',
  'assistant.bot': 'Assistant',
  'assistant.example1': 'Who expires this week?',
  'assistant.example2': 'How much did we make last month?',
  'assistant.example3': 'Which subscriptions do we sell, and how many people have each?',
  'assistant.example4': 'Whose subscription ended in the last 30 days?',
};

export type MessageKey = keyof typeof en;

const ro: Record<MessageKey, string> = {
  'app.name': 'Gym Manager',
  'nav.dashboard': 'Panou',
  'nav.members': 'Membri',
  'nav.subscriptions': 'Abonamente',
  'nav.history': 'Istoric',
  'nav.assistant': 'Asistent',
  'nav.logout': 'Deconectare',
  'lang.label': 'Limbă',

  'login.title': 'Autentificare',
  'login.subtitle': 'Autentifică-te pentru a administra sala',
  'login.username': 'Utilizator',
  'login.password': 'Parolă',
  'login.submit': 'Intră în cont',
  'login.failed': 'Utilizator sau parolă incorecte.',

  'common.add': 'Adaugă',
  'common.edit': 'Modifică',
  'common.delete': 'Șterge',
  'common.save': 'Salvează',
  'common.cancel': 'Renunță',
  'common.close': 'Închide',
  'common.search': 'Caută…',
  'common.loading': 'Se încarcă…',
  'common.empty': 'Nu există înregistrări.',
  'common.actions': 'Acțiuni',
  'common.observations': 'Observații',
  'common.value': 'Valoare',
  'common.startDate': 'Data început',
  'common.endDate': 'Data sfârșit',
  'common.prev': 'Înapoi',
  'common.next': 'Înainte',
  'common.pageOf': 'Pagina {page} din {pages}',
  'common.confirmDelete': 'Ștergi {name}? Operația nu poate fi anulată.',
  'common.required': 'Obligatoriu',
  'common.error': 'A apărut o eroare: {message}',
  'common.all': 'Toți',

  'status.active': 'Activ',
  'status.expiring': 'Expiră curând',
  'status.expired': 'Expirat',
  'status.none': 'Fără abonament',

  'dashboard.title': 'Panou',
  'dashboard.totalMembers': 'Membri',
  'dashboard.active': 'Activi',
  'dashboard.expiring': 'Expiră în 7 zile',
  'dashboard.expired': 'Expirați',
  'dashboard.expiringList': 'Abonamente care expiră curând',
  'dashboard.noneExpiring': 'Niciun abonament nu expiră în următoarele 7 zile.',
  'dashboard.daysLeft': 'mai sunt {days} zile',
  'dashboard.today': 'expiră azi',

  'members.title': 'Membri',
  'members.add': 'Adaugă membru',
  'members.edit': 'Modifică membru',
  'members.name': 'Nume',
  'members.familyName': 'Nume',
  'members.personalName': 'Prenume',
  'members.email': 'Email',
  'members.phone': 'Telefon',
  'members.registered': 'Înscris',
  'members.subscription': 'Abonament',
  'members.validUntil': 'Valabil până la',
  'members.status': 'Stare',
  'members.renew': 'Reînnoiește',
  'members.history': 'Istoric',
  'members.historyOf': 'Istoric abonamente: {name}',
  'members.noHistory': 'Nu există abonamente înregistrate pentru acest membru.',

  'renew.title': 'Reînnoire abonament: {name}',
  'renew.subscription': 'Abonament',
  'renew.choose': 'Alege un abonament',
  'renew.hint': 'Data de sfârșit se completează din durata abonamentului (în zile); o poți modifica.',
  'renew.submit': 'Reînnoiește',

  'subs.title': 'Abonamente',
  'subs.add': 'Adaugă abonament',
  'subs.edit': 'Modifică abonament',
  'subs.name': 'Denumire',
  'subs.length': 'Durată (zile)',
  'subs.sessions': 'Ședințe',
  'subs.unlimited': 'Nelimitat',

  'history.title': 'Istoric abonamente',
  'history.edit': 'Modifică înregistrarea',
  'history.member': 'Membru',
  'history.subscription': 'Abonament',
  'history.unknown': 'Necunoscut (#{id})',

  'assistant.title': 'Asistent AI',
  'assistant.subtitle': 'Întreabă despre membri, abonamente și încasări. Poate căuta informații, dar nu poate modifica nimic.',
  'assistant.placeholder': 'Pune o întrebare… (Enter trimite, Shift+Enter rând nou)',
  'assistant.send': 'Trimite',
  'assistant.new': 'Conversație nouă',
  'assistant.thinking': 'Se gândește… un model local poate dura puțin.',
  'assistant.notReady': 'Modelul AI {model} nu rulează sau nu este descărcat încă.',
  'assistant.lookedUp': 'A căutat',
  'assistant.noLookup': 'A răspuns fără să caute nimic: verifică înainte să te bazezi pe răspuns.',
  'assistant.toolFailed': 'eșuat',
  'assistant.stats': '{model} · {seconds} s',
  'assistant.tooLong': 'Conversația este lungă. Începe una nouă pentru răspunsuri corecte.',
  'assistant.you': 'Tu',
  'assistant.bot': 'Asistent',
  'assistant.example1': 'Cui îi expiră abonamentul săptămâna aceasta?',
  'assistant.example2': 'Cât am încasat luna trecută?',
  'assistant.example3': 'Ce abonamente vindem și câți membri are fiecare?',
  'assistant.example4': 'Cui i-a expirat abonamentul în ultimele 30 de zile?',
};

export type Lang = 'en' | 'ro';
const dictionaries: Record<Lang, Record<MessageKey, string>> = { en, ro };
const locales: Record<Lang, string> = { en: 'en-GB', ro: 'ro-RO' };
const STORAGE_KEY = 'gym-manager.lang';

interface I18n {
  lang: Lang;
  setLang: (l: Lang) => void;
  t: (key: MessageKey, vars?: Record<string, string | number>) => string;
  formatDate: (iso: string | null | undefined) => string;
  formatMoney: (n: number | null | undefined) => string;
}

const I18nContext = createContext<I18n | null>(null);

export function I18nProvider({ children }: { children: ReactNode }) {
  const [lang, setLang] = useState<Lang>(() => (localStorage.getItem(STORAGE_KEY) === 'ro' ? 'ro' : 'en'));

  useEffect(() => {
    localStorage.setItem(STORAGE_KEY, lang);
    document.documentElement.lang = lang;
  }, [lang]);

  const t = useCallback<I18n['t']>((key, vars) => {
    let s = dictionaries[lang][key] ?? en[key] ?? key;
    for (const [k, v] of Object.entries(vars ?? {})) s = s.split(`{${k}}`).join(String(v));
    return s;
  }, [lang]);

  const value = useMemo<I18n>(() => {
    const dateFmt = new Intl.DateTimeFormat(locales[lang], { day: '2-digit', month: '2-digit', year: 'numeric' });
    const moneyFmt = new Intl.NumberFormat(locales[lang], { style: 'currency', currency: 'RON', maximumFractionDigits: 0 });
    return {
      lang,
      setLang,
      t,
      formatDate: (iso) => {
        if (!iso) return '—';
        const [y, m, d] = iso.slice(0, 10).split('-').map(Number);
        return dateFmt.format(new Date(y, m - 1, d));
      },
      formatMoney: (n) => (n == null ? '—' : moneyFmt.format(n)),
    };
  }, [lang, t]);

  return <I18nContext.Provider value={value}>{children}</I18nContext.Provider>;
}

export function useI18n(): I18n {
  const ctx = useContext(I18nContext);
  if (!ctx) throw new Error('useI18n must be used inside I18nProvider');
  return ctx;
}
