import { useEffect, useState, type FormEvent } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { ApiError, errorMessage } from '../api/client';
import { authApi } from '../api/endpoints';
import type { TwoFactorChallenge } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { Alert, Button, Field, PasswordInput } from '../components/ui';
import { AuthLayout } from './AuthLayout';

export function LoginPage() {
  const { login } = useAuth();
  const flash = (useLocation().state as { flash?: string } | null)?.flash;
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [remember, setRemember] = useState(false);
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const [challenge, setChallenge] = useState<TwoFactorChallenge | null>(null);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(undefined);
    try {
      // sem verificação em duas etapas, PublicOnly leva para 'from' assim que o usuário fica logado
      setChallenge(await login(email.trim(), password, remember));
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  }

  if (challenge) {
    return (
      <CodeStep
        challenge={challenge}
        onRestart={(message) => {
          setChallenge(null);
          setPassword('');
          setError(message);
        }}
      />
    );
  }

  return (
    <AuthLayout title="Entrar" subtitle="Anote quem comprou o quê no seu cartão e veja quanto cada pessoa deve na fatura.">
      <form className="stack" onSubmit={submit} noValidate>
        {flash && !error && <Alert tone="success">{flash}</Alert>}
        {error && <Alert>{error}</Alert>}
        <Field label="E-mail">
          {(p) => (
            <input {...p} type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
          )}
        </Field>
        <Field label="Senha">
          {(p) => (
            <PasswordInput
              {...p}
              autoComplete="current-password"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          )}
        </Field>
        <div className="login-options">
          <label className="check">
            <input type="checkbox" checked={remember} onChange={(e) => setRemember(e.target.checked)} />
            Lembrar de mim
          </label>
          <Link to="/esqueci-senha" state={{ email }} className="forgot-link">
            Esqueci minha senha
          </Link>
        </div>
        <Button type="submit" busy={busy} className="btn-block">
          Entrar
        </Button>
      </form>
      <p className="auth-switch">
        Ainda não tem conta? <Link to="/criar-conta">Criar conta</Link>
      </p>
    </AuthLayout>
  );
}

const RESEND_SECONDS = 30;

/** Segunda etapa: o código de 6 dígitos que chegou por e-mail. */
function CodeStep({ challenge, onRestart }: { challenge: TwoFactorChallenge; onRestart: (message?: string) => void }) {
  const { verifyLoginCode } = useAuth();
  const [code, setCode] = useState('');
  const [error, setError] = useState<string>();
  const [info, setInfo] = useState<string>();
  const [busy, setBusy] = useState(false);
  const [wait, setWait] = useState(RESEND_SECONDS);

  useEffect(() => {
    if (wait <= 0) return;
    const t = setTimeout(() => setWait((w) => w - 1), 1000);
    return () => clearTimeout(t);
  }, [wait]);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(undefined);
    setInfo(undefined);
    try {
      await verifyLoginCode(code);
    } catch (err) {
      if (err instanceof ApiError && err.code === 'LOGIN_EXPIRED') {
        onRestart(err.message);
        return;
      }
      setError(err instanceof ApiError && err.code === 'VALIDATION_ERROR' ? 'O código tem 6 números.' : errorMessage(err));
      setCode('');
      setBusy(false);
    }
  }

  async function resend() {
    setError(undefined);
    try {
      await authApi.resendLoginCode();
      setInfo('Enviamos um código novo. O anterior deixou de valer.');
      setWait(RESEND_SECONDS);
    } catch (err) {
      if (err instanceof ApiError && err.code === 'LOGIN_EXPIRED') onRestart(err.message);
      else setError(errorMessage(err));
    }
  }

  return (
    <AuthLayout title="Confirme que é você" subtitle={`Mandamos um código de 6 números para ${challenge.emailHint}.`}>
      <form className="stack" onSubmit={submit} noValidate>
        {error && <Alert>{error}</Alert>}
        {info && !error && <Alert tone="success">{info}</Alert>}
        <Field label="Código" hint="Vale por 10 minutos. Confira também a caixa de spam.">
          {(p) => (
            <input
              {...p}
              className="code-input"
              inputMode="numeric"
              autoComplete="one-time-code"
              autoFocus
              placeholder="000000"
              value={code}
              onChange={(e) => setCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
            />
          )}
        </Field>
        <Button type="submit" busy={busy} disabled={code.length !== 6} className="btn-block">
          Entrar
        </Button>
        <div className="code-actions">
          <button type="button" className="link-btn" onClick={() => onRestart()}>
            Voltar
          </button>
          <button type="button" className="link-btn" onClick={resend} disabled={wait > 0}>
            {wait > 0 ? `Reenviar código em ${wait}s` : 'Reenviar código'}
          </button>
        </div>
      </form>
    </AuthLayout>
  );
}
