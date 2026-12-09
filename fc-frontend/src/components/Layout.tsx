import { useQueryClient } from '@tanstack/react-query';
import { Link, Navigate, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';

export default function Layout() {
  const { userId, logout } = useAuth();
  const queryClient = useQueryClient();
  const navigate = useNavigate();

  if (!userId) {
    return <Navigate to="/login" replace />;
  }

  const handleLogout = () => {
    logout();
    queryClient.clear(); // never show one user's cached data to the next user
    navigate('/login');
  };

  return (
    <>
      <header className="topbar">
        <Link to="/" className="brand">
          Flashcards <span className="muted">· Study</span>
        </Link>
        <div className="topbar-right">
          <span className="user-chip" title="Current user id">
            {userId}
          </span>
          <button className="btn" onClick={handleLogout}>
            Sign out
          </button>
        </div>
      </header>
      <main className="container">
        <Outlet />
      </main>
    </>
  );
}
