import { useI18n, type Lang } from '../i18n';

const options: { value: Lang; label: string }[] = [
  { value: 'en', label: 'EN' },
  { value: 'ro', label: 'RO' },
];

export function LanguageSwitch() {
  const { lang, setLang, t } = useI18n();
  return (
    <div className="lang-switch" role="group" aria-label={t('lang.label')}>
      {options.map((o) => (
        <button key={o.value} className={lang === o.value ? 'active' : ''} aria-pressed={lang === o.value}
          onClick={() => setLang(o.value)}>
          {o.label}
        </button>
      ))}
    </div>
  );
}
