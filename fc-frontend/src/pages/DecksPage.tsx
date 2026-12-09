import { keepPreviousData, useMutation, useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { listDecks } from '../api/decks';
import { startSession } from '../api/sessions';
import type { DeckResponse } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import ErrorBanner from '../components/ErrorBanner';
import Pagination from '../components/Pagination';
import { formatDateTime } from '../format';
import { listStoredSessions, saveStoredSession } from '../session/sessionStore';

const PAGE_SIZE = 12;

export default function DecksPage() {
  const { userId } = useAuth();
  const navigate = useNavigate();
  const [page, setPage] = useState(0);
  const [nothingDue, setNothingDue] = useState<{ deckId: string; message: string } | null>(null);

  const decks = useQuery({
    queryKey: ['decks', page],
    queryFn: () => listDecks(page, PAGE_SIZE),
    placeholderData: keepPreviousData,
  });

  // A mutation, not a query: starting a session creates data, so it must only run on a click.
  const start = useMutation({
    mutationFn: (deck: DeckResponse) => startSession(deck.id),
    onSuccess: (response, deck) => {
      if (!response.sessionId) {
        setNothingDue({ deckId: deck.id, message: response.message ?? 'No cards are due in this deck.' });
        return;
      }
      saveStoredSession(userId!, {
        sessionId: response.sessionId,
        deckId: deck.id,
        deckName: deck.name,
        startedAt: new Date().toISOString(),
        cards: response.dueCards,
      });
      navigate(`/study/${response.sessionId}`);
    },
  });

  const handleStudy = (deck: DeckResponse) => {
    setNothingDue(null);
    start.mutate(deck);
  };

  const recent = userId ? listStoredSessions(userId) : [];

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Study</h1>
          <p className="muted">Pick a deck. A session contains up to 50 cards that are due today.</p>
        </div>
      </div>

      <ErrorBanner error={decks.error ?? start.error} />

      {decks.isPending && <p className="muted">Loading decks...</p>}

      {decks.data && decks.data.content.length === 0 && (
        <div className="empty">
          <p>You have no decks yet. Create decks and cards in the deck app first.</p>
        </div>
      )}

      {decks.data && decks.data.content.length > 0 && (
        <>
          <ul className="grid">
            {decks.data.content.map((deck) => {
              const starting = start.isPending && start.variables?.id === deck.id;
              return (
                <li key={deck.id} className="card-panel deck-card">
                  <div>
                    <h3>{deck.name}</h3>
                    {deck.description && <p className="muted">{deck.description}</p>}
                  </div>
                  {nothingDue?.deckId === deck.id && <p className="notice">{nothingDue.message}</p>}
                  <div className="row-actions">
                    <button className="btn btn-primary" onClick={() => handleStudy(deck)} disabled={start.isPending}>
                      {starting ? 'Starting...' : 'Study'}
                    </button>
                  </div>
                </li>
              );
            })}
          </ul>
          <Pagination page={decks.data.page} totalPages={decks.data.totalPages} onChange={setPage} />
        </>
      )}

      {recent.length > 0 && (
        <section className="section">
          <h2>Recent sessions</h2>
          <ul className="list">
            {recent.map((session) => (
              <li key={session.sessionId} className="card-panel card-item">
                <div className="card-text">
                  <span className="card-front">{session.deckName}</span>
                  <span className="muted small">
                    {formatDateTime(session.startedAt)} · {session.cards.length} cards
                  </span>
                </div>
                <div className="row-actions">
                  <Link className="btn btn-small" to={`/sessions/${session.sessionId}`}>
                    View
                  </Link>
                </div>
              </li>
            ))}
          </ul>
        </section>
      )}
    </>
  );
}
