/** Mirrors the JPA entities in com.radu.model. Dates are "yyyy-MM-dd" strings. */

export interface Member {
  id?: number;
  familyName: string;
  personalName: string;
  email: string;
  phone: string | null;
  dateRegister: string | null;
  idSubscription: number | null;
  dateStart: string | null;
  dateEnd: string | null;
  observations: string | null;
}

export interface Subscription {
  id?: number;
  subscriptionName: string;
  /** Assumed to be in days. */
  length: number | null;
  numberOfAppointments: number | null;
  startDate: string | null;
  endDate: string | null;
  value: number | null;
  observations: string | null;
}

export interface History {
  id?: number;
  idMember: number;
  idPackage: number;
  dateStart: string | null;
  dateEnd: string | null;
  value: number | null;
  observations: string | null;
}

export interface Page<T> {
  items: T[];
  total: number;
  page: number;
  size: number;
}

export interface CurrentUser {
  username: string;
  personalName?: string;
  familyName?: string;
  email?: string;
  role?: string;
}

/** A tool the assistant called while answering. */
export interface AssistantToolStep {
  name: string;
  arguments: Record<string, unknown>;
  error: boolean;
  durationMs: number;
}

/** POST /api/assistant/chat */
export interface AssistantAnswer {
  answer: string;
  toolSteps: AssistantToolStep[];
  /** e.g. "ollama/ornith:9b" */
  model: string;
  durationMs: number;
  inputTokens: number;
  outputTokens: number;
  /** false when the assistant hit its step limit */
  completed: boolean;
}

export interface AssistantStatus {
  model: string;
  /** whether the model is running and downloaded */
  available: boolean;
}

export interface ChatTurn {
  role: 'user' | 'assistant';
  content: string;
  /** details of how an assistant turn was answered */
  meta?: AssistantAnswer;
}
