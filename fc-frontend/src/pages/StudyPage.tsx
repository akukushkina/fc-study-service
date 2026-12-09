import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, Navigate, useNavigate, useParams } from 'react-router-dom';
import { getReviews, isAlreadyReviewed, isSessionNotActive, submitReview } from '../api/sessions';
import { QUALITY_RATINGS, type ReviewResponse } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import ErrorBanner from '../components/ErrorBanner';
import { formatDate, formatDays } from '../format';
import { getStoredSession } from '../session/sessionStore';

export default function StudyPage() {
  const { sessionId = '' } = useParams();
  const { userId } = useAuth();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const stored = useMemo(() => (userId ? getStoredSession(userId, sessionId) : null), [userId, sessionId]);

  // Reviews already saved on the server, so a reload continues where the user stopped.
  const reviews = useQuery({
    queryKey: ['reviews', sessionId],
    queryFn: () => getReviews(sessionId),
    enabled: stored !== null,
  });

  const [doneIds, setDoneIds] = useState<Set<string>>(() => new Set());
  const [revealed, setRevealed] = useState(false);
  const [lastResult, setLastResult] = useState<ReviewResponse | null>(null);

  const reviewedIds = useMemo(() => {
    const ids = new Set(doneIds);
    reviews.data?.forEach((r) => ids.add(r.cardId));
    return ids;
  }, [doneIds, reviews.data]);

  const cards = stored?.cards ?? [];
  const remaining = cards.filter((card) => !reviewedIds.has(card.id));
  const current = remaining[0];
  const sessionLoaded = stored !== null && reviews.isSuccess;
  const finished = sessionLoaded && remaining.length === 0;

  const markDone = (cardId: string) => {
    setDoneIds((prev) => new Set(prev).add(cardId));
    setRevealed(false);
  };

  const review = useMutation({
    mutationFn: (vars: { cardId: string; qualityRating: number }) => submitReview(sessionId, vars),
    onSuccess: (result) => {
      setLastResult(result);
      markDone(result.cardId);
    },
    onError: (error, vars) => {
      // A double click or a second tab already saved this card: just move on.
      if (isAlreadyReviewed(error)) {
        markDone(vars.cardId);
      } else if (isSessionNotActive(error)) {
        navigate(`/sessions/${sessionId}`, { replace: true });
      }
    },
    onSettled: () => {
      // Keep the cached session and reviews current, so the summary page never shows stale data.
      void queryClient.invalidateQueries({ queryKey: ['session', sessionId] });
      void queryClient.invalidateQueries({ queryKey: ['reviews', sessionId] });
    },
  });

  const { mutate, isPending } = review;

  const rate = useCallback(
    (qualityRating: number) => {
      if (current && !isPending) {
        mutate({ cardId: current.id, qualityRating });
      }
    },
    [current, isPending, mutate],
  );

  // Keyboard: Space or Enter shows the answer, 0 to 5 rates it.
  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      if (!current || isPending || event.target instanceof HTMLInputElement) {
        return;
      }
      if (!revealed && (event.key === ' ' || event.key === 'Enter')) {
        event.preventDefault();
        setRevealed(true);
      } else if (revealed && /^[0-5]$/.test(event.key)) {
        rate(Number(event.key));
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [current, revealed, isPending, rate]);

  if (!stored) {
    return (
      <div className="empty">
        <p>This browser does not have the card list for this session, so it cannot continue here.</p>
        <p className="muted small">Card lists are kept in the browser where the session was started.</p>
        <div className="row-actions center">
          <Link className="btn" to={`/sessions/${sessionId}`}>
            View session
          </Link>
          <Link className="btn btn-primary" to="/">
            Start a new session
          </Link>
        </div>
      </div>
    );
  }

  if (finished) {
    return <Navigate to={`/sessions/${sessionId}`} replace />;
  }

  const reviewedCount = cards.length - remaining.length;
  const shownError = isAlreadyReviewed(review.error) ? null : review.error;

  return (
    <>
      <div className="page-header">
        <div>
          <h1>{stored.deckName}</h1>
          <p className="muted">
            Card {Math.min(reviewedCount + 1, cards.length)} of {cards.length}
          </p>
        </div>
        <Link className="btn" to="/">
          Finish later
        </Link>
      </div>

      <div className="progress" aria-label={`${reviewedCount} of ${cards.length} reviewed`}>
        <div className="progress-bar" style={{ width: `${cards.length ? (reviewedCount / cards.length) * 100 : 0}%` }} />
      </div>

      <ErrorBanner error={reviews.error ?? shownError} />

      {lastResult && (
        <p className="notice result-notice">
          Saved. You will see that card again in {formatDays(lastResult.newInterval)}, on{' '}
          {formatDate(lastResult.nextReviewDate)}.
        </p>
      )}

      {!sessionLoaded && !reviews.error && <p className="muted">Loading session...</p>}

      {sessionLoaded && current && (
        <section className="card-panel study-card">
          <div className="study-face">
            <span className="face-label">Question</span>
            <p className="study-text">{current.front}</p>
          </div>

          {revealed ? (
            <>
              <div className="study-face study-answer">
                <span className="face-label">Answer</span>
                <p className="study-text">{current.back}</p>
              </div>
              <p className="muted small center">How well did you remember it? Press 0 to 5 or click.</p>
              <div className="rating-grid">
                {QUALITY_RATINGS.map((rating) => (
                  <button
                    key={rating.value}
                    className={`btn rating-btn ${rating.value < 3 ? 'rating-fail' : 'rating-pass'}`}
                    onClick={() => rate(rating.value)}
                    disabled={isPending}
                    title={rating.hint}
                  >
                    <strong>
                      {rating.value} · {rating.label}
                    </strong>
                    <span className="small">{rating.hint}</span>
                  </button>
                ))}
              </div>
            </>
          ) : (
            <div className="center">
              <button className="btn btn-primary" onClick={() => setRevealed(true)} autoFocus>
                Show answer
              </button>
              <p className="muted small">or press Space</p>
            </div>
          )}
        </section>
      )}
    </>
  );
}
