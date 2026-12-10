import { api } from './client';
import type {
  AssistantAnswer, AssistantStatus, ChatTurn, CurrentUser, History, Member, Page, Subscription,
} from './types';

export const auth = {
  me: () => api.get<CurrentUser>('/api/auth/me'),
  /** Spring Security login (form-encoded): answers 204 on success, 401 on bad credentials. */
  login: (username: string, password: string) =>
    api.post<void>('/api/auth/login', new URLSearchParams({ username, password })),
  logout: () => api.post<void>('/api/auth/logout'),
};

export const members = {
  all: () => api.get<Member[]>('/api/members/all'),
  get: (id: number) => api.get<Member>(`/api/members/${id}`),
  create: (m: Member) => api.post<Member>('/api/members', m),
  update: (id: number, m: Member) => api.put<Member>(`/api/members/${id}`, m),
  remove: (id: number) => api.delete<void>(`/api/members/${id}`),
  history: (id: number) => api.get<History[]>(`/api/members/${id}/history`),
  /** Records a history entry and makes it the member's current subscription. */
  renew: (id: number, h: Omit<History, 'id' | 'idMember'>) =>
    api.post<History>(`/api/members/${id}/renew`, h),
};

export const subscriptions = {
  all: () => api.get<Subscription[]>('/api/subscriptions/all'),
  create: (s: Subscription) => api.post<Subscription>('/api/subscriptions', s),
  update: (id: number, s: Subscription) => api.put<Subscription>(`/api/subscriptions/${id}`, s),
  remove: (id: number) => api.delete<void>(`/api/subscriptions/${id}`),
};

export const history = {
  page: (page: number, size: number) => api.get<Page<History>>('/api/history', { page, size }),
  update: (id: number, h: History) => api.put<History>(`/api/history/${id}`, h),
  remove: (id: number) => api.delete<void>(`/api/history/${id}`),
};

export const assistant = {
  /** Sends the whole conversation; the server keeps nothing between calls. */
  chat: (turns: ChatTurn[]) =>
    api.post<AssistantAnswer>('/api/assistant/chat', {
      messages: turns.map(({ role, content }) => ({ role, content })),
    }),
  status: () => api.get<AssistantStatus>('/api/assistant/status'),
};
