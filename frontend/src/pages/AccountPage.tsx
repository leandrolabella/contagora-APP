import { useState, type FormEvent } from 'react';
import { ApiError, errorMessage } from '../api/client';
import { authApi } from '../api/endpoints';
import { useAuth, useMe } from '../auth/AuthContext';
import { Alert, Button, Field } from '../components/ui';

export function AccountPage() {
  const me = useMe();
  const { logout } = useAuth();
  const [current, setCurrent] = useState('');
  const [next, setNext] = useState('');
  const [error, setError] = useState<unknown>();
  const [saved, setSaved] = useState(false);
  const [busy, setBusy] = useState(false);
  const apiError = error instanceof ApiError ? error : undefined;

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
      <h1 className="page-title">Minha conta</h1>
      <section className="panel">
        <dl className="details">
          <div>
            <dt>Nome</dt>
            <dd>{me.name}</dd>
          </div>
          <div>
            <dt>E-mail</dt>
            <dd>{me.email}</dd>
          </div>
        </dl>
      </section>

      <form className="panel stack" onSubmit={changePassword} noValidate>
        <h2 className="panel-title">Trocar senha</h2>
        {saved && <Alert tone="success">Senha alterada. Os outros aparelhos conectados foram desconectados.</Alert>}
        {error !== undefined && apiError?.code !== 'VALIDATION_ERROR' && <Alert>{errorMessage(error)}</Alert>}
        <Field label="Senha atual">
          {(p) => (
            <input {...p} type="password" autoComplete="current-password" value={current} onChange={(e) => setCurrent(e.target.value)} />
          )}
        </Field>
        <Field label="Nova senha" error={apiError?.fieldError('newPassword')} hint="Pelo menos 8 caracteres.">
          {(p) => <input {...p} type="password" autoComplete="new-password" value={next} onChange={(e) => setNext(e.target.value)} />}
        </Field>
        <div className="row-end">
          <Button type="submit" busy={busy} disabled={!current || !next}>
            Trocar senha
          </Button>
        </div>
      </form>

      <Button variant="secondary" icon="logout" className="btn-block" onClick={logout}>
        Sair
      </Button>
    </div>
  );
}
