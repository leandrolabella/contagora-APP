import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { ApiError, errorMessage } from '../api/client';
import { authApi } from '../api/endpoints';
import { useAuth } from '../auth/AuthContext';
import { Alert, Button, Field } from '../components/ui';
import { AuthLayout } from './AuthLayout';

/** Pede o link de redefinição. A resposta é a mesma com ou sem conta para o e-mail. */
export function ForgotPasswordPage() {
  const initial = (useLocation().state as { email?: string } | null)?.email ?? '';
  const [email, setEmail] = useState(initial);
  const [sentTo, setSentTo] = useState<string>();
  const [error, setError] = useState<unknown>();
  const [busy, setBusy] = useState(false);
  const apiError = error instanceof ApiError ? error : undefined;

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(undefined);
    try {
      await authApi.forgotPassword(email.trim());
      setSentTo(email.trim());
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  if (sentTo) {
    return (
      <AuthLayout title="Confira seu e-mail" subtitle={`Se existir uma conta com ${sentTo}, mandamos um link para criar uma senha nova.`}>
        <div className="stack">
          <p className="muted">O link vale por 30 minutos e só pode ser usado uma vez. Não chegou? Veja a caixa de spam ou peça de novo.</p>
          <Button variant="secondary" className="btn-block" onClick={() => setSentTo(undefined)}>
            Pedir outro link
          </Button>
        </div>
        <p className="auth-switch">
          Lembrou? <Link to="/entrar">Voltar para o login</Link>
        </p>
      </AuthLayout>
    );
  }

  return (
    <AuthLayout title="Esqueceu a senha?" subtitle="Digite o e-mail da sua conta e mandamos um link para criar uma senha nova.">
      <form className="stack" onSubmit={submit} noValidate>
        {error !== undefined && apiError?.code !== 'VALIDATION_ERROR' && <Alert>{errorMessage(error)}</Alert>}
        <Field label="E-mail" error={apiError?.fieldError('email') && 'Digite um e-mail válido.'}>
          {(p) => (
            <input {...p} type="email" autoComplete="email" autoFocus required value={email} onChange={(e) => setEmail(e.target.value)} />
          )}
        </Field>
        <Button type="submit" busy={busy} disabled={!email.trim()} className="btn-block">
          Enviar link
        </Button>
      </form>
      <p className="auth-switch">
        Lembrou? <Link to="/entrar">Voltar para o login</Link>
      </p>
    </AuthLayout>
  );
}

/** Aberta pelo link do e-mail: /redefinir-senha?token=... */
export function ResetPasswordPage() {
  const [params] = useSearchParams();
  const token = params.get('token') ?? '';
  const navigate = useNavigate();
  const { user, logout } = useAuth();
  const [password, setPassword] = useState('');
  const [error, setError] = useState<unknown>();
  const [busy, setBusy] = useState(false);
  const apiError = error instanceof ApiError ? error : undefined;
  const invalidLink = !token || apiError?.code === 'INVALID_RESET_TOKEN';

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(undefined);
    try {
      await authApi.resetPassword(token, password);
      // a API encerrou todas as sessões da conta; se este navegador estava logado, sai também
      if (user) await logout().catch(() => {});
      navigate('/entrar', { replace: true, state: { flash: 'Senha alterada. Entre com a senha nova.' } });
    } catch (err) {
      setError(err);
      setBusy(false);
    }
  }

  if (invalidLink) {
    return (
      <AuthLayout title="Link inválido" subtitle="Este link de redefinição expirou ou já foi usado.">
        <Link to="/esqueci-senha" className="btn btn-primary btn-block">
          Pedir um link novo
        </Link>
        <p className="auth-switch">
          <Link to="/entrar">Voltar para o login</Link>
        </p>
      </AuthLayout>
    );
  }

  return (
    <AuthLayout title="Crie uma senha nova" subtitle="Depois de salvar, todos os aparelhos conectados à sua conta serão desconectados.">
      <form className="stack" onSubmit={submit} noValidate>
        {error !== undefined && apiError?.code !== 'VALIDATION_ERROR' && <Alert>{errorMessage(error)}</Alert>}
        <Field label="Nova senha" error={apiError?.fieldError('newPassword')} hint="Pelo menos 8 caracteres.">
          {(p) => (
            <input
              {...p}
              type="password"
              autoComplete="new-password"
              autoFocus
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          )}
        </Field>
        <Button type="submit" busy={busy} disabled={!password} className="btn-block">
          Salvar senha nova
        </Button>
      </form>
    </AuthLayout>
  );
}
