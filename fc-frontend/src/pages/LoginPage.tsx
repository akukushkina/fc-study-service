import { useState, type FormEvent } from 'react';
import { Navigate, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';

// DEV ONLY placeholder, same as the deck-card frontend. It stores a user id that is sent as X-User-Id.
// Replace it with an email/password form that calls POST /api/v1/auth/login once the gateway exists.
export default function LoginPage() {
  const { userId, login } = useAuth();
  const navigate = useNavigate();
  const [value, setValue] = useState('');

  if (userId) {
    return <Navigate to="/" replace />;
  }

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault();
    login(value.trim());
    navigate('/');
  };

  return (
    <div className="login-wrap">
      <form className="card-panel form" onSubmit={handleSubmit}>
        <h1>Flashcards · Study</h1>
        <div className="notice">
          Development mode. Enter the same user id you use in the deck app, so you see your own decks.
        </div>
        <label>
          User id
          <input value={value} onChange={(e) => setValue(e.target.value)} placeholder="e.g. 42" required autoFocus />
        </label>
        <button type="submit" className="btn btn-primary" disabled={value.trim() === ''}>
          Continue
        </button>
      </form>
    </div>
  );
}
