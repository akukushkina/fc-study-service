import type { DueCard } from '../api/types';

// study-service returns the card list only once, when the session starts. GET /sessions/{id} has no cards.
// So the browser keeps the list, which lets a page reload continue the session and lets the
// summary show card fronts. Stored per user, newest first, last 10 sessions.

export interface StoredSession {
  sessionId: string;
  deckId: string;
  deckName: string;
  startedAt: string;
  cards: DueCard[];
}

const MAX_SESSIONS = 10;
const storageKey = (userId: string) => `fc.study.sessions.${userId}`;

export function listStoredSessions(userId: string): StoredSession[] {
  try {
    const raw = localStorage.getItem(storageKey(userId));
    return raw ? (JSON.parse(raw) as StoredSession[]) : [];
  } catch {
    return [];
  }
}

export function getStoredSession(userId: string, sessionId: string): StoredSession | null {
  return listStoredSessions(userId).find((s) => s.sessionId === sessionId) ?? null;
}

export function saveStoredSession(userId: string, session: StoredSession): void {
  const others = listStoredSessions(userId).filter((s) => s.sessionId !== session.sessionId);
  localStorage.setItem(storageKey(userId), JSON.stringify([session, ...others].slice(0, MAX_SESSIONS)));
}
