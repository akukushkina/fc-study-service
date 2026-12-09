import { createContext, useCallback, useContext, useMemo, useState, type ReactNode } from 'react';
import { clearUserId, getUserId, setUserId } from '../api/client';

interface AuthState {
  userId: string | null;
  login: (userId: string) => void;
  logout: () => void;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [userId, setUserIdState] = useState<string | null>(() => getUserId());

  const login = useCallback((id: string) => {
    setUserId(id);
    setUserIdState(id);
  }, []);

  const logout = useCallback(() => {
    clearUserId();
    setUserIdState(null);
  }, []);

  const value = useMemo(() => ({ userId, login, logout }), [userId, login, logout]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}
