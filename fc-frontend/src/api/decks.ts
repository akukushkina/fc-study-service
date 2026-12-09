import { request } from './client';
import type { DeckResponse, PagedResponse } from './types';

// Read-only: deck and card management lives in the deck-card frontend.
export const listDecks = (page: number, size: number) =>
  request<PagedResponse<DeckResponse>>('/api/v1/decks', { query: { page, size } });
