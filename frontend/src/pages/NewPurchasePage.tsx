import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { ApiError, errorMessage } from '../api/client';
import { cardsApi, peopleApi, purchasesApi } from '../api/endpoints';
import type { Card, Person } from '../api/types';
import { Alert, Button, EmptyState, ErrorState, Field, MoneyInput, PersonDot, Spinner } from '../components/ui';
import { splitInstallments, statementMonthFor } from '../lib/billing';
import { personColor } from '../lib/colors';
import { formatMoney } from '../lib/money';
import { addMonths, monthLabel, shortMonthLabel, todayIso } from '../lib/months';
import { useLoad } from '../lib/useLoad';

const LAST_CARD_KEY = 'contagora:lastCardId';
const MAX_INSTALLMENTS = 24;

export function NewPurchasePage() {
  const data = useLoad(() => Promise.all([cardsApi.list(), peopleApi.list()]), []);

  if (data.error) return <ErrorState error={data.error} onRetry={data.reload} />;
  if (!data.data)
    return (
      <div className="page-spinner">
        <Spinner />
      </div>
    );

  const [cards, people] = data.data;
  if (cards.length === 0) {
    return (
      <div className="page">
        <EmptyState icon="card" title="Cadastre um cartão primeiro">
          <p>Para registrar uma compra, o Contagora precisa saber em qual cartão ela foi feita.</p>
          <Link to="/cartoes?novo=1" className="btn btn-primary">
            Cadastrar cartão
          </Link>
        </EmptyState>
      </div>
    );
  }
  return <PurchaseForm cards={cards} people={people} />;
}

function PurchaseForm({ cards, people }: { cards: Card[]; people: Person[] }) {
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const owner = people.find((p) => p.owner)!;

  const [cardId, setCardId] = useState<number>(() => initialCard(cards, params.get('cartao')));
  const [personId, setPersonId] = useState<number>(owner.id);
  const [description, setDescription] = useState('');
  const [cents, setCents] = useState(0);
  const [installments, setInstallments] = useState(1);
  const [date, setDate] = useState(todayIso());
  const [error, setError] = useState<unknown>();
  const [busy, setBusy] = useState(false);

  useEffect(() => localStorage.setItem(LAST_CARD_KEY, String(cardId)), [cardId]);

  const card = cards.find((c) => c.id === cardId)!;
  const apiError = error instanceof ApiError ? error : undefined;
  const firstMonth = date ? statementMonthFor(date, card.closingDay, card.dueDay) : null;
  const parts = cents >= installments ? splitInstallments(cents, installments) : null;

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(undefined);
    try {
      const purchase = await purchasesApi.create(cardId, {
        personId: personId === owner.id ? null : personId,
        description,
        totalAmount: cents / 100,
        installmentCount: installments,
        purchaseDate: date,
      });
      const first = purchase.installments[0].statementMonth;
      navigate(`/?mes=${first}&cartao=${cardId}`, {
        state: { flash: `Compra "${purchase.description}" registrada na fatura de ${monthLabel(first).toLowerCase()}.` },
      });
    } catch (err) {
      setError(err);
      setBusy(false);
    }
  }

  return (
    <div className="page narrow">
      <h1 className="page-title">Nova compra</h1>
      <form className="stack panel" onSubmit={submit} noValidate>
        {error !== undefined && apiError?.code !== 'VALIDATION_ERROR' && <Alert>{errorMessage(error)}</Alert>}

        <Field label="Cartão">
          {(p) => (
            <select {...p} value={cardId} onChange={(e) => setCardId(Number(e.target.value))}>
              {cards.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.nickname}
                </option>
              ))}
            </select>
          )}
        </Field>

        <fieldset className="field">
          <legend>Quem comprou</legend>
          <div className="chips wrap">
            {people.map((p) => (
              <button
                key={p.id}
                type="button"
                className="chip"
                aria-pressed={personId === p.id}
                onClick={() => setPersonId(p.id)}
              >
                <PersonDot color={personColor(p.id, p.owner)} />
                {p.owner ? `${p.name} (você)` : p.name}
              </button>
            ))}
            <Link to="/pessoas" className="chip chip-dashed">
              + Pessoa
            </Link>
          </div>
        </fieldset>

        <Field label="Descrição" error={apiError?.fieldError('description')}>
          {(p) => (
            <input
              {...p}
              required
              maxLength={200}
              placeholder="Ex.: Geladeira, mercado, farmácia"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
            />
          )}
        </Field>

        <div className="grid-2">
          <Field label="Valor total" error={apiError?.fieldError('totalAmount')}>
            {(p) => <MoneyInput {...p} cents={cents} onChange={setCents} />}
          </Field>
          <Field label="Parcelas" error={apiError?.fieldError('installmentCount')}>
            {(p) => (
              <select {...p} value={installments} onChange={(e) => setInstallments(Number(e.target.value))}>
                {Array.from({ length: MAX_INSTALLMENTS }, (_, i) => i + 1).map((n) => (
                  <option key={n} value={n}>
                    {n === 1 ? 'À vista' : `${n}x`}
                  </option>
                ))}
              </select>
            )}
          </Field>
        </div>

        <Field label="Data da compra" error={apiError?.fieldError('purchaseDate')}>
          {(p) => <input {...p} type="date" required value={date} onChange={(e) => setDate(e.target.value)} />}
        </Field>

        {firstMonth && parts && (
          <div className="preview" aria-live="polite">
            <p>
              {installments === 1 ? (
                <>
                  Cai na fatura de <strong>{monthLabel(firstMonth).toLowerCase()}</strong>.
                </>
              ) : (
                <>
                  <strong>{installments}x</strong> de {formatMoney(parts[parts.length - 1] / 100)}
                  {parts[0] !== parts[parts.length - 1] && <> (1ª de {formatMoney(parts[0] / 100)})</>}, de{' '}
                  <strong>{shortMonthLabel(firstMonth)}</strong> a <strong>{shortMonthLabel(addMonths(firstMonth, installments - 1))}</strong>.
                </>
              )}
            </p>
            <p className="muted small">
              {card.nickname} fecha dia {card.closingDay} e vence dia {card.dueDay}.
            </p>
          </div>
        )}

        <Button type="submit" busy={busy} className="btn-block" disabled={!description.trim() || cents === 0 || !date}>
          Registrar compra
        </Button>
      </form>
    </div>
  );
}

function initialCard(cards: Card[], fromUrl: string | null): number {
  const candidates = [Number(fromUrl), Number(localStorage.getItem(LAST_CARD_KEY))];
  return candidates.find((id) => cards.some((c) => c.id === id)) ?? cards[0].id;
}
