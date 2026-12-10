import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from 'react';
import { RotateCcw, Send, Sparkles } from 'lucide-react';
import { assistant } from '../api/endpoints';
import type { AssistantAnswer, AssistantStatus, ChatTurn } from '../api/types';
import { useI18n, type MessageKey } from '../i18n';
import { ErrorBanner, errorMessage } from '../components/ui';

/** The server accepts up to 40 messages per conversation. */
const MAX_TURNS = 40;
const EXAMPLES: MessageKey[] = ['assistant.example1', 'assistant.example2', 'assistant.example3', 'assistant.example4'];

export function Assistant() {
  const { t } = useI18n();
  const [turns, setTurns] = useState<ChatTurn[]>([]);
  const [input, setInput] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [status, setStatus] = useState<AssistantStatus | null>(null);
  const endRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLTextAreaElement>(null);

  useEffect(() => {
    assistant.status().then(setStatus, () => setStatus(null));
  }, []);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' });
  }, [turns, busy]);

  const full = turns.length >= MAX_TURNS - 1;

  async function ask(question: string) {
    const text = question.trim();
    if (!text || busy || full) return;
    const conversation: ChatTurn[] = [...turns, { role: 'user', content: text }];
    setTurns(conversation);
    setInput('');
    setError(null);
    setBusy(true);
    try {
      const reply = await assistant.chat(conversation);
      setTurns([...conversation, { role: 'assistant', content: reply.answer, meta: reply }]);
    } catch (e) {
      // Put the question back so it can be retried.
      setTurns(turns);
      setInput(text);
      setError(errorMessage(e));
    } finally {
      setBusy(false);
      inputRef.current?.focus();
    }
  }

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    void ask(input);
  }

  function onKeyDown(e: KeyboardEvent<HTMLTextAreaElement>) {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      void ask(input);
    }
  }

  function reset() {
    setTurns([]);
    setError(null);
    setInput('');
    inputRef.current?.focus();
  }

  return (
    <div className="assistant">
      <div className="page-header">
        <div>
          <h1><Sparkles size={22} className="title-icon" /> {t('assistant.title')}</h1>
          <p className="muted assistant-subtitle">{t('assistant.subtitle')}</p>
        </div>
        {turns.length > 0 && (
          <button className="btn" onClick={reset} disabled={busy}><RotateCcw size={16} /> {t('assistant.new')}</button>
        )}
      </div>

      {status && !status.available && (
        <div className="error-banner" role="status">{t('assistant.notReady', { model: status.model })}</div>
      )}
      <ErrorBanner error={error} />

      <div className="card chat">
        {turns.length === 0 && (
          <div className="chat-empty">
            {EXAMPLES.map((key) => (
              <button key={key} className="chip" onClick={() => void ask(t(key))} disabled={busy}>
                {t(key)}
              </button>
            ))}
          </div>
        )}

        {turns.map((turn, i) => (
          <div key={i} className={`bubble-row ${turn.role}`}>
            <div className={`bubble ${turn.role}`}>
              <div className="bubble-author">{t(turn.role === 'user' ? 'assistant.you' : 'assistant.bot')}</div>
              <div className="bubble-text">{turn.content}</div>
              {turn.meta && <AnswerDetails meta={turn.meta} />}
            </div>
          </div>
        ))}

        {busy && (
          <div className="bubble-row assistant">
            <div className="bubble assistant thinking"><span className="dots" aria-hidden="true" /> {t('assistant.thinking')}</div>
          </div>
        )}
        <div ref={endRef} />
      </div>

      {full && <p className="muted small">{t('assistant.tooLong')}</p>}

      <form className="chat-input" onSubmit={onSubmit}>
        <textarea
          ref={inputRef}
          rows={2}
          value={input}
          maxLength={2000}
          placeholder={t('assistant.placeholder')}
          onChange={(e) => setInput(e.target.value)}
          onKeyDown={onKeyDown}
          disabled={busy || full}
          autoFocus
        />
        <button className="btn btn-primary" type="submit" disabled={busy || full || !input.trim()}>
          <Send size={16} /> {t('assistant.send')}
        </button>
      </form>
    </div>
  );
}

/** Which tools the assistant used, so staff can see where an answer came from. */
function AnswerDetails({ meta }: { meta: AssistantAnswer }) {
  const { t } = useI18n();
  const seconds = (meta.durationMs / 1000).toFixed(1);
  return (
    <div className="bubble-meta">
      {meta.toolSteps.length === 0 ? (
        <div className="no-lookup">{t('assistant.noLookup')}</div>
      ) : (
        <details>
          <summary>{t('assistant.lookedUp')}: {meta.toolSteps.map((s) => s.name).join(', ')}</summary>
          <ul>
            {meta.toolSteps.map((s, i) => (
              <li key={i}>
                <code>{s.name}({formatArgs(s.arguments)})</code>
                {s.error && <span className="tool-failed"> · {t('assistant.toolFailed')}</span>}
              </li>
            ))}
          </ul>
        </details>
      )}
      <div className="answer-stats">{t('assistant.stats', { model: meta.model, seconds })}</div>
    </div>
  );
}

const formatArgs = (args: Record<string, unknown>) =>
  Object.entries(args).map(([k, v]) => `${k}: ${JSON.stringify(v)}`).join(', ');
