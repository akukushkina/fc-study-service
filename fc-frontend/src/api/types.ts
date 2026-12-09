// From deck-card-service (public API).
export interface DeckResponse {
  id: string;
  ownerId: string;
  name: string;
  description: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface PagedResponse<T> {
  content: T[];
  page: number;
  pageSize: number;
  totalElements: number;
  totalPages: number;
}

// From study-service. These mirror the DTOs in com.platform.study.service.model.
// The backend omits null fields, so optional fields may be missing entirely.

export interface DueCard {
  id: string;
  deckId: string;
  front: string;
  back: string;
  easeFactor?: number;
  interval?: number;
  nextReviewDate?: string;
}

/** POST /api/v1/sessions. 201 with sessionId, or 200 with an empty list and a message when nothing is due. */
export interface SessionResponse {
  sessionId?: string;
  dueCards: DueCard[];
  message?: string;
}

export type SessionStatus = 'ACTIVE' | 'COMPLETED';

export interface SessionStateResponse {
  sessionId: string;
  deckId: string;
  status: SessionStatus;
  startedAt: string;
  completedAt?: string;
  totalCards: number;
  avgQualityRating: number;
}

export interface ReviewRequest {
  cardId: string;
  qualityRating: number;
}

export interface ReviewResponse {
  reviewId: string;
  cardId: string;
  qualityRating: number;
  newInterval: number;
  newEaseFactor: number;
  nextReviewDate: string;
  /** Only set on the POST response: COMPLETED after the last card of the session. */
  sessionStatus?: SessionStatus;
}

// SM-2 quality scale. 0 to 2 count as a failure: the card comes back tomorrow.
export const QUALITY_RATINGS = [
  { value: 0, label: 'Blackout', hint: 'No memory at all' },
  { value: 1, label: 'Wrong', hint: 'Wrong, but I recognised the answer' },
  { value: 2, label: 'Almost', hint: 'Wrong, but the answer felt familiar' },
  { value: 3, label: 'Hard', hint: 'Correct with serious effort' },
  { value: 4, label: 'Good', hint: 'Correct after a short pause' },
  { value: 5, label: 'Easy', hint: 'Perfect, instant recall' },
] as const;

export function qualityLabel(value: number): string {
  return QUALITY_RATINGS.find((r) => r.value === value)?.label ?? String(value);
}
