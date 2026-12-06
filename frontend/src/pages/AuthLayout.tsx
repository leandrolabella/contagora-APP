import type { ReactNode } from 'react';
import { Logo } from '../components/AppShell';
import { formatMoney } from '../lib/money';

/** Exemplo ilustrativo do que o app faz, ao lado do formulário (só decoração). */
const SAMPLE = [
  { name: 'Mãe', value: 1000, color: '#ff9b7a', span: 'tall' },
  { name: 'Você', value: 250.5, color: '#d4f56b', span: '' },
  { name: 'João', value: 89.9, color: '#8fd0ff', span: '' },
];

export function AuthLayout({ title, subtitle, children }: { title: string; subtitle: string; children: ReactNode }) {
  return (
    <main className="auth">
      <section className="auth-showcase" aria-hidden="true">
        <Logo />
        <h2>
          Emprestou o cartão?
          <br />
          <em>Cada um paga a sua parte.</em>
        </h2>
        <div className="auth-bento">
          {SAMPLE.map((s, i) => (
            <div key={s.name} className={`auth-tile ${s.span}`} style={{ background: s.color, ['--i' as string]: i }}>
              <span>{s.name}</span>
              <strong>{formatMoney(s.value)}</strong>
            </div>
          ))}
          <div className="auth-tile ink" style={{ ['--i' as string]: 3 }}>
            <span>Fatura de abril</span>
            <strong>{formatMoney(1340.4)}</strong>
          </div>
        </div>
      </section>
      <section className="auth-form">
        <div className="auth-form-inner">
          <div className="auth-mobile-logo">
            <Logo />
          </div>
          <h1>{title}</h1>
          <p className="muted">{subtitle}</p>
          {children}
        </div>
      </section>
    </main>
  );
}
