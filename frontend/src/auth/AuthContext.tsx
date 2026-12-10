import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { ApiError, setUnauthenticatedHandler } from '../api/client';
import { authApi } from '../api/endpoints';
import type { Me, TwoFactorChallenge } from '../api/types';

type AuthState = {
  /** undefined = ainda verificando a sessão; null = não logado */
  user: Me | null | undefined;
  /** Devolve o desafio quando a conta pede o código do e-mail; aí o login termina em verifyLoginCode. */
  login: (email: string, password: string, remember: boolean) => Promise<TwoFactorChallenge | null>;
  verifyLoginCode: (code: string) => Promise<void>;
  /** Atualiza os dados da conta na tela (ex.: depois de ativar a verificação em duas etapas). */
  updateUser: (me: Me) => void;
  register: (name: string, email: string, password: string) => Promise<void>;
  /** Rejeita quando não deu para encerrar a sessão; nesse caso a pessoa continua conectada. */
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

  const login = useCallback(async (email: string, password: string, remember: boolean) => {
    const result = await authApi.login(email, password, remember);
    if ('twoFactorRequired' in result) return result;
    setUser(result);
    return null;
  }, []);

  const verifyLoginCode = useCallback(async (code: string) => {
    setUser(await authApi.verifyLoginCode(code));
  }, []);

  const updateUser = useCallback((me: Me) => setUser(me), []);

  const register = useCallback(async (name: string, email: string, password: string) => {
    setUser(await authApi.register(name, email, password));
  }, []);

  const logout = useCallback(async () => {
    // se falhar (sem internet), a sessão continua aberta no aparelho: a tela não pode fingir que saiu
    await authApi.logout();
    setUser(null);
  }, []);

  const value = useMemo(
    () => ({ user, login, verifyLoginCode, updateUser, register, logout }),
    [user, login, verifyLoginCode, updateUser, register, logout],
  );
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
