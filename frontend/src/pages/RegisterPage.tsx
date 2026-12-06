import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ApiError, errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { Alert, Button, Field } from '../components/ui';
import { PERSON_MAX, personNameProblem } from '../lib/names';
import { AuthLayout } from './AuthLayout';

export function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<unknown>();
  const [nameError, setNameError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const apiError = error instanceof ApiError ? error : undefined;
  const fieldErrors = apiError?.code === 'VALIDATION_ERROR';

  async function submit(e: FormEvent) {
    e.preventDefault();
    const problem = personNameProblem(name);
    setNameError(problem);
    if (problem) return;
    setBusy(true);
    setError(undefined);
    try {
      // antes de logar: diz ao PublicOnly para onde ir depois (o cadastro do primeiro cartão)
      navigate('.', { replace: true, state: { next: '/cartoes?novo=1', welcome: true } });
      await register(name, email, password);
    } catch (err) {
      setError(err);
      setBusy(false);
    }
  }

  return (
    <AuthLayout title="Criar conta" subtitle="Cadastre seus cartões e as pessoas para quem você empresta.">
      <form className="stack" onSubmit={submit} noValidate>
        {error !== undefined && !fieldErrors && <Alert>{errorMessage(error)}</Alert>}
        <Field label="Seu nome" error={nameError ?? apiError?.fieldError('name')}>
          {(p) => <input {...p} autoComplete="name" required maxLength={PERSON_MAX} value={name} onChange={(e) => { setName(e.target.value); setNameError(undefined); }} />}
        </Field>
        <Field label="E-mail" error={apiError?.fieldError('email')}>
          {(p) => (
            <input {...p} type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
          )}
        </Field>
        <Field label="Senha" error={apiError?.fieldError('password')} hint="Pelo menos 8 caracteres.">
          {(p) => (
            <input
              {...p}
              type="password"
              autoComplete="new-password"
              required
              minLength={8}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          )}
        </Field>
        <Button type="submit" busy={busy} className="btn-block">
          Criar conta
        </Button>
      </form>
      <p className="auth-switch">
        Já tem conta? <Link to="/entrar">Entrar</Link>
      </p>
    </AuthLayout>
  );
}
