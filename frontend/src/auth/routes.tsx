import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from './AuthContext';
import { FullPageSpinner } from '../components/ui';

/** Só deixa passar quem está logado; senão manda para o login lembrando de onde veio. */
export function RequireAuth() {
  const { user } = useAuth();
  const location = useLocation();
  if (user === undefined) return <FullPageSpinner />;
  if (user === null) return <Navigate to="/entrar" replace state={{ from: location.pathname + location.search }} />;
  return <Outlet />;
}

/**
 * Login/cadastro: quem já está logado sai daqui. É este componente que leva a pessoa adiante depois
 * de entrar (para a página que ela tentou abrir, ou para o cadastro de cartão logo após criar a conta).
 */
export function PublicOnly() {
  const { user } = useAuth();
  const state = useLocation().state as { from?: string; next?: string; welcome?: boolean } | null;
  if (user === undefined) return <FullPageSpinner />;
  if (user) {
    return <Navigate to={state?.next ?? state?.from ?? '/'} replace state={state?.welcome ? { welcome: true } : undefined} />;
  }
  return <Outlet />;
}
