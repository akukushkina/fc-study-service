import { ApiError, request } from './client';
import type { ReviewRequest, ReviewResponse, SessionResponse, SessionStateResponse } from './types';

const BASE = '/api/v1/sessions';

export const startSession = (deckId: string) =>
  request<SessionResponse>(BASE, { method: 'POST', body: { deckId } });

export const getSession = (sessionId: string) => request<SessionStateResponse>(`${BASE}/${sessionId}`);

export const submitReview = (sessionId: string, body: ReviewRequest) =>
  request<ReviewResponse>(`${BASE}/${sessionId}/reviews`, { method: 'POST', body });

export const getReviews = (sessionId: string) => request<ReviewResponse[]>(`${BASE}/${sessionId}/reviews`);

// study-service answers 409 for three different reasons. The messages come from ReviewServiceImpl.
export const isAlreadyReviewed = (error: unknown) =>
  error instanceof ApiError && error.status === 409 && /already reviewed/i.test(error.message);

export const isSessionNotActive = (error: unknown) =>
  error instanceof ApiError && error.status === 409 && /not active/i.test(error.message);
