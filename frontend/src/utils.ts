import type { Member } from './api/types';

/** Today as "yyyy-MM-dd" in local time. */
export function todayIso(): string {
  return toIso(new Date());
}

export function toIso(d: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

export function addDays(iso: string, days: number): string {
  const [y, m, d] = iso.split('-').map(Number);
  return toIso(new Date(y, m - 1, d + days));
}

/** Whole days from today to `iso` (negative when in the past). */
export function daysUntil(iso: string): number {
  const [y, m, d] = iso.slice(0, 10).split('-').map(Number);
  const now = new Date();
  const today = new Date(now.getFullYear(), now.getMonth(), now.getDate());
  return Math.round((new Date(y, m - 1, d).getTime() - today.getTime()) / 86_400_000);
}

export type MemberStatus = 'active' | 'expiring' | 'expired' | 'none';
export const EXPIRING_DAYS = 7;

export function memberStatus(m: Member): MemberStatus {
  if (!m.dateEnd) return 'none';
  const left = daysUntil(m.dateEnd);
  if (left < 0) return 'expired';
  if (left <= EXPIRING_DAYS) return 'expiring';
  return 'active';
}

export const fullName = (m: Pick<Member, 'familyName' | 'personalName'>) =>
  `${m.familyName ?? ''} ${m.personalName ?? ''}`.trim();

/** Empty strings from inputs become null; numeric strings are converted by the caller. */
export const emptyToNull = (s: string | null | undefined) => (s == null || s.trim() === '' ? null : s);
export const toNumberOrNull = (s: string) => (s.trim() === '' ? null : Number(s));
