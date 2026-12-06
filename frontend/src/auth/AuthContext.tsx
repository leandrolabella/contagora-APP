import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { ApiError, setUnauthenticatedHandler } from '../api/client';
import { authApi } from '../api/endpoints';
import type { Me } from '../api/types';

type AuthState = {
  /** undefined = ainda verificando a sessão; null = não logado */
  user: Me | null | undefined;
  login: (email: string, password: string) => Promise<void>;
  register: (name: string, email: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
};

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<Me | null | undefined>(undefined);

  useEffect(() => {
    setUnauthenticatedHandler(() => setUser(null));
    authApi.me().then(setUser, (err) => {
      // 401 = sem sessão. Outros erros (servidor fora do ar) também levam ao login, que mostra o erro ao tentar.
      if (!(err instanceof ApiError) || err.status !== 401) console.warn('Falha ao verificar sessão', err);
      setUser(null);
    });
  }, []);

  const login = useCallback(async (email: string, password: string) => {
    setUser(await authApi.login(email, password));
  }, []);

  const register = useCallback(async (name: string, email: string, password: string) => {
    setUser(await authApi.register(name, email, password));
  }, []);

  const logout = useCallback(async () => {
    try {
      await authApi.logout();
    } finally {
      setUser(null);
    }
  }, []);

  const value = useMemo(() => ({ user, login, register, logout }), [user, login, register, logout]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth fora do AuthProvider');
  return ctx;
}

/** Usuário logado (só usar dentro de rotas protegidas). */
export function useMe(): Me {
  const { user } = useAuth();
  if (!user) throw new Error('useMe sem usuário logado');
  return user;
}
