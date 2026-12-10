import { useState, type FormEvent } from 'react';
import { ApiError, errorMessage } from '../api/client';
import { authApi } from '../api/endpoints';
import { useAuth, useMe } from '../auth/AuthContext';
import { Icon } from '../components/Icon';
import { Alert, Button, Field, PasswordInput } from '../components/ui';

type Step = 'idle' | 'code' | 'disable';

/** Verificação em duas etapas: ativar (com código enviado ao e-mail) e desativar (com a senha). */
export function TwoFactorSection() {
  const me = useMe();
  const { updateUser } = useAuth();
  const [step, setStep] = useState<Step>('idle');
  const [code, setCode] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<unknown>();
  const [done, setDone] = useState<string>();
  const [busy, setBusy] = useState(false);
  const apiError = error instanceof ApiError ? error : undefined;

  function reset(next: Step) {
    setStep(next);
    setCode('');
    setPassword('');
    setError(undefined);
  }

  async function run(action: () => Promise<void>) {
    setBusy(true);
    setError(undefined);
    setDone(undefined);
    try {
      await action();
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  const sendCode = () =>
    run(async () => {
      await authApi.startTwoFactorSetup();
      reset('code');
    });

  const confirm = (e: FormEvent) => {
    e.preventDefault();
    run(async () => {
      updateUser(await authApi.enableTwoFactor(code));
      reset('idle');
      setDone('Verificação em duas etapas ativada. Todo login agora pede um código enviado para o seu e-mail, e os outros aparelhos foram desconectados.');
    });
  };

  const disable = (e: FormEvent) => {
    e.preventDefault();
    run(async () => {
      updateUser(await authApi.disableTwoFactor(password));
      reset('idle');
      setDone('Verificação em duas etapas desativada.');
    });
  };

  const errorAlert = error !== undefined && apiError?.code !== 'VALIDATION_ERROR' && <Alert>{errorMessage(error)}</Alert>;

  return (
    <section className="surface stack" aria-labelledby="two-factor-title">
      <div className="two-factor-head">
        <span className={`two-factor-badge ${me.twoFactorEnabled ? 'on' : ''}`} aria-hidden="true">
          <Icon name="shield" size={22} />
        </span>
        <div>
          <h2 className="section-title" id="two-factor-title">
            Verificação em duas etapas
          </h2>
          <p className="muted small">
            {me.twoFactorEnabled
              ? `Ativa. Todo login pede um código enviado para ${me.email}.`
              : 'Além da senha, pede um código enviado para o seu e-mail a cada login.'}
          </p>
        </div>
      </div>

      {done && <Alert tone="success">{done}</Alert>}

      {step === 'idle' &&
        (me.twoFactorEnabled ? (
          <div className="row-end">
            <Button variant="secondary" onClick={() => reset('disable')}>
              Desativar
            </Button>
          </div>
        ) : (
          <>
            {errorAlert}
            <div className="row-end">
              <Button variant="ink" busy={busy} onClick={sendCode}>
                Ativar
              </Button>
            </div>
          </>
        ))}

      {step === 'code' && (
        <form className="stack" onSubmit={confirm} noValidate>
          <p>
            Mandamos um código de 6 números para <strong>{me.email}</strong>. Digite abaixo para ativar.
          </p>
          {errorAlert}
          <Field label="Código" error={apiError?.code === 'VALIDATION_ERROR' ? 'O código tem 6 números.' : undefined}>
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
          <div className="row-end">
            <Button variant="ghost" type="button" onClick={() => reset('idle')}>
              Cancelar
            </Button>
            <Button variant="secondary" type="button" onClick={sendCode} disabled={busy}>
              Reenviar
            </Button>
            <Button variant="ink" type="submit" busy={busy} disabled={code.length !== 6}>
              Ativar
            </Button>
          </div>
        </form>
      )}

      {step === 'disable' && (
        <form className="stack" onSubmit={disable} noValidate>
          <p>Para desativar, confirme sua senha.</p>
          {errorAlert}
          <Field label="Senha">
            {(p) => (
              <PasswordInput
                {...p}
                autoComplete="current-password"
                autoFocus
                value={password}
                onChange={(e) => setPassword(e.target.value)}
              />
            )}
          </Field>
          <div className="row-end">
            <Button variant="ghost" type="button" onClick={() => reset('idle')}>
              Cancelar
            </Button>
            <Button variant="danger" type="submit" busy={busy} disabled={!password}>
              Desativar
            </Button>
          </div>
        </form>
      )}
    </section>
  );
}
