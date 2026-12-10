import { useState, type FormEvent } from 'react';
import { ApiError, errorMessage } from '../api/client';
import { authApi } from '../api/endpoints';
import { useAuth, useMe } from '../auth/AuthContext';
import { Alert, Avatar, Button, Field, PasswordInput } from '../components/ui';
import { OWNER_COLOR } from '../lib/colors';
import { TwoFactorSection } from './TwoFactorSection';

export function AccountPage() {
  const me = useMe();
  const { logout } = useAuth();
  const [current, setCurrent] = useState('');
  const [next, setNext] = useState('');
  const [error, setError] = useState<unknown>();
  const [saved, setSaved] = useState(false);
  const [busy, setBusy] = useState(false);
  const [leaving, setLeaving] = useState(false);
  const [logoutFailed, setLogoutFailed] = useState(false);
  const apiError = error instanceof ApiError ? error : undefined;

  async function leave() {
    setLeaving(true);
    setLogoutFailed(false);
    try {
      await logout();
    } catch {
      setLogoutFailed(true);
      setLeaving(false);
    }
  }

  async function changePassword(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(undefined);
    setSaved(false);
    try {
      await authApi.changePassword(current, next);
      setCurrent('');
      setNext('');
      setSaved(true);
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="page narrow">
      <section className="profile">
        <Avatar name={me.name} color={OWNER_COLOR} size={72} />
        <div>
          <span className="kicker">Minha conta</span>
          <h1 className="display">{me.name}</h1>
          <p className="muted">{me.email}</p>
        </div>
      </section>

      <form className="surface stack" onSubmit={changePassword} noValidate>
        <h2 className="section-title">Trocar senha</h2>
        {saved && <Alert tone="success">Senha alterada. Sua conta foi desconectada dos outros aparelhos.</Alert>}
        {error !== undefined && apiError?.code !== 'VALIDATION_ERROR' && <Alert>{errorMessage(error)}</Alert>}
        <Field label="Senha atual">
          {(p) => (
            <PasswordInput {...p} autoComplete="current-password" value={current} onChange={(e) => setCurrent(e.target.value)} />
          )}
        </Field>
        <Field label="Nova senha" error={apiError?.fieldError('newPassword')} hint="Pelo menos 8 caracteres.">
          {(p) => <PasswordInput {...p} autoComplete="new-password" value={next} onChange={(e) => setNext(e.target.value)} />}
        </Field>
        <div className="row-end">
          <Button type="submit" variant="ink" busy={busy} disabled={!current || !next}>
            Trocar senha
          </Button>
        </div>
      </form>

      <TwoFactorSection />

      {logoutFailed && (
        <Alert>Não deu para sair: você ainda está conectado neste aparelho. Confira a internet e tente de novo.</Alert>
      )}
      <Button variant="danger-ghost" icon="logout" className="btn-block" busy={leaving} onClick={leave}>
        Sair
      </Button>
    </div>
  );
}
