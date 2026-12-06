import { useState, type FormEvent } from 'react';
import { useLocation, useSearchParams } from 'react-router-dom';
import { ApiError, errorMessage } from '../api/client';
import { cardsApi } from '../api/endpoints';
import { BRAND_LABEL, CARD_BRANDS, type Card, type CardBrand, type CardInput } from '../api/types';
import { Alert, Button, ConfirmDialog, EmptyState, ErrorState, Field, IconButton, Modal, Spinner } from '../components/ui';
import { useLoad } from '../lib/useLoad';

const DAYS = Array.from({ length: 31 }, (_, i) => i + 1);

export function CardsPage() {
  const [params, setParams] = useSearchParams();
  const welcome = (useLocation().state as { welcome?: boolean } | null)?.welcome;
  const cards = useLoad(() => cardsApi.list(), []);
  const [editing, setEditing] = useState<Card | 'new' | null>(params.get('novo') ? 'new' : null);
  const [removing, setRemoving] = useState<Card | null>(null);

  function closeForm() {
    setEditing(null);
    if (params.get('novo')) setParams({}, { replace: true });
  }

  return (
    <div className="page">
      <div className="page-head">
        <h1 className="page-title">Cartões</h1>
        <Button icon="plus" onClick={() => setEditing('new')}>
          Novo cartão
        </Button>
      </div>
      {welcome && <Alert tone="success">Conta criada! Agora cadastre o cartão que você costuma emprestar.</Alert>}

      {cards.error ? (
        <ErrorState error={cards.error} onRetry={cards.reload} />
      ) : !cards.data ? (
        <div className="page-spinner">
          <Spinner />
        </div>
      ) : cards.data.length === 0 ? (
        <EmptyState icon="card" title="Nenhum cartão ainda">
          <p>Cadastre os cartões que você empresta para a família.</p>
        </EmptyState>
      ) : (
        <ul className="card-grid">
          {cards.data.map((c) => (
            <li key={c.id} className="credit-card">
              <div className="credit-card-top">
                <span className="credit-card-brand">{BRAND_LABEL[c.brand]}</span>
                <span className="credit-card-actions">
                  <IconButton icon="edit" label={`Editar ${c.nickname}`} onClick={() => setEditing(c)} />
                  <IconButton icon="trash" label={`Excluir ${c.nickname}`} onClick={() => setRemoving(c)} />
                </span>
              </div>
              <span className="credit-card-name">{c.nickname}</span>
              <span className="credit-card-days">
                Fecha dia {c.closingDay} · Vence dia {c.dueDay}
              </span>
            </li>
          ))}
        </ul>
      )}

      <Modal open={editing !== null} title={editing === 'new' ? 'Novo cartão' : 'Editar cartão'} onClose={closeForm}>
        {editing !== null && (
          <CardForm
            card={editing === 'new' ? undefined : editing}
            onSaved={() => {
              closeForm();
              cards.reload();
            }}
          />
        )}
      </Modal>

      <ConfirmDialog
        open={removing !== null}
        title="Excluir cartão?"
        message={<>O cartão "{removing?.nickname}" será removido. Só é possível excluir cartões sem compras registradas.</>}
        confirmLabel="Excluir"
        onClose={() => setRemoving(null)}
        onConfirm={async () => {
          await cardsApi.remove(removing!.id);
          cards.reload();
        }}
      />
    </div>
  );
}

function CardForm({ card, onSaved }: { card?: Card; onSaved: () => void }) {
  const [form, setForm] = useState<CardInput>(
    card ?? { nickname: '', brand: 'MASTERCARD', closingDay: 1, dueDay: 10 },
  );
  const [error, setError] = useState<unknown>();
  const [busy, setBusy] = useState(false);
  const apiError = error instanceof ApiError ? error : undefined;
  const set = <K extends keyof CardInput>(key: K, value: CardInput[K]) => setForm((f) => ({ ...f, [key]: value }));

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(undefined);
    try {
      if (card) await cardsApi.update(card.id, form);
      else await cardsApi.create(form);
      onSaved();
    } catch (err) {
      setError(err);
      setBusy(false);
    }
  }

  return (
    <form className="stack" onSubmit={submit} noValidate>
      {error !== undefined && apiError?.code !== 'VALIDATION_ERROR' && <Alert>{errorMessage(error)}</Alert>}
      <Field label="Apelido" error={apiError?.fieldError('nickname')} hint="Como você chama o cartão. Ex.: Nubank, Itaú da mãe.">
        {(p) => <input {...p} required autoFocus maxLength={60} value={form.nickname} onChange={(e) => set('nickname', e.target.value)} />}
      </Field>
      <Field label="Bandeira">
        {(p) => (
          <select {...p} value={form.brand} onChange={(e) => set('brand', e.target.value as CardBrand)}>
            {CARD_BRANDS.map((b) => (
              <option key={b} value={b}>
                {BRAND_LABEL[b]}
              </option>
            ))}
          </select>
        )}
      </Field>
      <div className="grid-2">
        <Field label="Dia do fechamento" error={apiError?.fieldError('closingDay')}>
          {(p) => (
            <select {...p} value={form.closingDay} onChange={(e) => set('closingDay', Number(e.target.value))}>
              {DAYS.map((d) => (
                <option key={d}>{d}</option>
              ))}
            </select>
          )}
        </Field>
        <Field label="Dia do vencimento" error={apiError?.fieldError('dueDay')}>
          {(p) => (
            <select {...p} value={form.dueDay} onChange={(e) => set('dueDay', Number(e.target.value))}>
              {DAYS.map((d) => (
                <option key={d}>{d}</option>
              ))}
            </select>
          )}
        </Field>
      </div>
      <p className="muted small">
        Compras feitas a partir do dia do fechamento vão para a fatura seguinte. Os dois dias aparecem no app do banco.
        {card && ' Mudar os dias vale só para as próximas compras.'}
      </p>
      <div className="row-end">
        <Button type="submit" busy={busy} disabled={!form.nickname.trim()}>
          {card ? 'Salvar' : 'Cadastrar cartão'}
        </Button>
      </div>
    </form>
  );
}
