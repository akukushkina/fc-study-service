import { useQuery } from '@tanstack/react-query';
import { Link, useParams } from 'react-router-dom';
import { getReviews, getSession } from '../api/sessions';
import { qualityLabel } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import ErrorBanner from '../components/ErrorBanner';
import { formatDate, formatDateTime, formatDays } from '../format';
import { getStoredSession } from '../session/sessionStore';

export default function SummaryPage() {
  const { sessionId = '' } = useParams();
  const { userId } = useAuth();

  const session = useQuery({ queryKey: ['session', sessionId], queryFn: () => getSession(sessionId) });
  const reviews = useQuery({ queryKey: ['reviews', sessionId], queryFn: () => getReviews(sessionId) });

  // The server stores only card ids. Card fronts come from the list saved when the session started.
  const stored = userId ? getStoredSession(userId, sessionId) : null;
  const fronts = new Map(stored?.cards.map((card) => [card.id, card.front]) ?? []);

  const state = session.data;
  const list = reviews.data ?? [];
  const completed = state?.status === 'COMPLETED';
  // avgQualityRating is set by the server on completion; while active, show the average so far.
  const average = completed
    ? state.avgQualityRating
    : list.length > 0
      ? list.reduce((sum, r) => sum + r.qualityRating, 0) / list.length
      : null;
  const failed = list.filter((r) => r.qualityRating < 3).length;

  return (
    <>
      <div className="page-header">
        <div>
          <h1>{completed ? 'Session complete' : 'Session in progress'}</h1>
          {stored && <p className="muted">{stored.deckName}</p>}
        </div>
        <div className="row-actions">
          {state?.status === 'ACTIVE' && stored && (
            <Link className="btn btn-primary" to={`/study/${sessionId}`}>
              Continue studying
            </Link>
          )}
          <Link className="btn" to="/">
            Back to decks
          </Link>
        </div>
      </div>

      <ErrorBanner error={session.error ?? reviews.error} />

      {session.isPending && <p className="muted">Loading session...</p>}

      {state && (
        <ul className="stats">
          <li className="card-panel stat">
            <span className="stat-label">Status</span>
            <span className={`badge ${completed ? 'badge-done' : 'badge-active'}`}>{state.status}</span>
          </li>
          <li className="card-panel stat">
            <span className="stat-label">Reviewed</span>
            <span className="stat-value">
              {list.length} / {state.totalCards}
            </span>
          </li>
          <li className="card-panel stat">
            <span className="stat-label">Average rating</span>
            <span className="stat-value">{average !== null ? average.toFixed(1) : '–'}</span>
          </li>
          <li className="card-panel stat">
            <span className="stat-label">To repeat tomorrow</span>
            <span className="stat-value">{failed}</span>
          </li>
          <li className="card-panel stat stat-wide">
            <span className="stat-label">Started</span>
            <span>{formatDateTime(state.startedAt)}</span>
            {state.completedAt && (
              <>
                <span className="stat-label">Completed</span>
                <span>{formatDateTime(state.completedAt)}</span>
              </>
            )}
          </li>
        </ul>
      )}

      {list.length > 0 && (
        <section className="section">
          <h2>Reviews</h2>
          <div className="card-panel table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>Card</th>
                  <th>Rating</th>
                  <th>Next interval</th>
                  <th>Next review</th>
                </tr>
              </thead>
              <tbody>
                {list.map((r) => (
                  <tr key={r.reviewId}>
                    <td className="cell-card">{fronts.get(r.cardId) ?? <span className="muted small">{r.cardId}</span>}</td>
                    <td>
                      <span className={`badge ${r.qualityRating < 3 ? 'badge-fail' : 'badge-pass'}`}>
                        {r.qualityRating} · {qualityLabel(r.qualityRating)}
                      </span>
                    </td>
                    <td>{formatDays(r.newInterval)}</td>
                    <td>{formatDate(r.nextReviewDate)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {reviews.isSuccess && list.length === 0 && (
        <div className="empty">
          <p>No cards reviewed yet.</p>
        </div>
      )}
    </>
  );
}
