import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { ApiError, errorMessage } from '../api/client';
import { cardsApi, peopleApi, purchasesApi } from '../api/endpoints';
import { BRAND_LABEL, type Card, type Person, type Purchase } from '../api/types';
import { Icon } from '../components/Icon';
import { ReceiptPicker } from '../components/ReceiptPicker';
import { Alert, Avatar, AvatarStack, Button, EmptyState, ErrorState, Field, MoneyInput, Spinner } from '../components/ui';
import { joinNames, splitInstallments, splitShares, statementMonthFor } from '../lib/billing';
import { personColor } from '../lib/colors';
import { formatMoney } from '../lib/money';
import { addMonths, monthLabel, shortMonthLabel, todayIso } from '../lib/months';
import { useLoad } from '../lib/useLoad';

const LAST_CARD_KEY = 'partecerta:lastCardId';
const MAX_INSTALLMENTS = 24;
const PREVIEW_BARS = 12;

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
          <p>Para registrar uma compra, o Parte Certa precisa saber em qual cartão ela foi feita.</p>
          <Link to="/cartoes?novo=1" className="btn btn-ink">
            Cadastrar cartão
          </Link>
        </EmptyState>
      </div>
    );
  }
  return <PurchaseForm cards={cards} people={people} />;
}

/** Edição: o mesmo formulário da nova compra, já preenchido. */
export function EditPurchasePage() {
  const id = Number(useParams().id);
  const data = useLoad(() => Promise.all([purchasesApi.get(id), cardsApi.list(), peopleApi.list()]), [id]);

  if (data.error) return <ErrorState error={data.error} onRetry={data.reload} />;
  if (!data.data)
    return (
      <div className="page-spinner">
        <Spinner />
      </div>
    );
  const [purchase, cards, people] = data.data;
  return <PurchaseForm cards={cards} people={people} editing={purchase} />;
}

function PurchaseForm({ cards, people, editing }: { cards: Card[]; people: Person[]; editing?: Purchase }) {
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const owner = people.find((p) => p.owner)!;

  const [cardId, setCardId] = useState<number>(() => editing?.cardId ?? initialCard(cards, params.get('cartao')));
  const [personIds, setPersonIds] = useState<number[]>(editing?.people.map((p) => p.id) ?? [owner.id]);
  const [description, setDescription] = useState(editing?.description ?? '');
  const [cents, setCents] = useState(editing ? Math.round(editing.totalAmount * 100) : 0);
  const [installments, setInstallments] = useState(editing?.installmentCount ?? 1);
  const [date, setDate] = useState(editing?.purchaseDate ?? todayIso());
  const [receiptFile, setReceiptFile] = useState<File | null>(null);
  const [receiptRemoved, setReceiptRemoved] = useState(false);
  const [receiptError, setReceiptError] = useState<string>();
  const [error, setError] = useState<unknown>();
  const [busy, setBusy] = useState(false);
  const existingReceipt = editing && !receiptRemoved ? editing.receipt : null;

  useEffect(() => {
    if (!editing) localStorage.setItem(LAST_CARD_KEY, String(cardId));
  }, [cardId, editing]);
  const backTo = editing ? `/compras/${editing.id}` : '/';
  const maxInstallments = Math.max(MAX_INSTALLMENTS, editing?.installmentCount ?? 0);

  const card = cards.find((c) => c.id === cardId)!;
  // mesma ordem do backend: a lista de pessoas já vem com o dono primeiro e depois por nome
  const chosen = people.filter((p) => personIds.includes(p.id));
  const shared = chosen.length > 1;
  const apiError = error instanceof ApiError ? error : undefined;
  const firstMonth = date ? statementMonthFor(date, card.closingDay, card.dueDay) : null;
  const parts = splitInstallments(Math.max(cents, installments), installments);
  const tooSmall = cents > 0 && cents < installments * chosen.length;
  // parte de cada pessoa no total (os centavos que sobram ficam com a primeira)
  const shares = splitShares(Math.max(cents, chosen.length), chosen.length);
  const ready = description.trim() !== '' && cents > 0 && !tooSmall && !!date;

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(undefined);
    try {
      const input = {
        personIds,
        description,
        totalAmount: cents / 100,
        installmentCount: installments,
        purchaseDate: date,
      };
      const purchase = editing
        ? await purchasesApi.update(editing.id, { ...input, cardId })
        : await purchasesApi.create(cardId, input);

      // o comprovante vai depois: se falhar, a compra já está salva e a pessoa tenta de novo na edição
      try {
        if (receiptFile) await purchasesApi.uploadReceipt(purchase.id, receiptFile);
        else if (editing?.receipt && receiptRemoved) await purchasesApi.removeReceipt(purchase.id);
      } catch (err) {
        navigate(`/compras/${purchase.id}`, {
          replace: !!editing,
          state: { flash: `A compra foi salva, mas o comprovante não: ${errorMessage(err)}`, flashTone: 'error' },
        });
        return;
      }

      if (editing) {
        navigate(backTo, { replace: true, state: { flash: `"${purchase.description}" foi atualizada.` } });
        return;
      }
      const first = purchase.installments[0].statementMonth;
      navigate(`/?mes=${first}&cartao=${cardId}`, {
        state: { flash: `"${purchase.description}" entrou no acerto de ${monthLabel(first).toLowerCase()}.` },
      });
    } catch (err) {
      setError(err);
      setBusy(false);
    }
  }

  return (
    <form className="compose" onSubmit={submit} noValidate>
      <div className="compose-main">
        <div className="compose-head">
          <span className="kicker">{editing ? 'Editar compra' : 'Nova compra'}</span>
          <Link to={backTo} className="icon-btn" aria-label="Cancelar e voltar">
            <Icon name="close" />
          </Link>
        </div>

        {error !== undefined && apiError?.code !== 'VALIDATION_ERROR' && <Alert>{errorMessage(error)}</Alert>}

        <Field
          label="Quanto foi?"
          error={apiError?.fieldError('totalAmount') ?? (tooSmall
              ? shared
                ? 'Valor pequeno demais para dividir assim.'
                : 'Valor pequeno demais para tantas parcelas.'
              : undefined)}
        >
          {(p) => <MoneyInput {...p} hero cents={cents} onChange={setCents} />}
        </Field>

        <fieldset className="field">
          <legend>Quem comprou?</legend>
          <p className="field-msg who-hint">
            {shared ? `Dividindo em partes iguais entre ${chosen.length} pessoas.` : 'Marque mais de uma pessoa para dividir a compra.'}
          </p>
          <div className="who">
            {people.map((p) => (
              <button
                key={p.id}
                type="button"
                className="who-option"
                aria-pressed={personIds.includes(p.id)}
                onClick={() => setPersonIds((ids) => togglePerson(ids, p.id))}
              >
                <Avatar name={p.owner ? 'Você' : p.name} color={personColor(p.id, p.owner)} size={52} />
                <span>{p.owner ? 'Você' : p.name}</span>
              </button>
            ))}
            <Link to="/pessoas" className="who-option who-add">
              <span className="who-add-circle">
                <Icon name="plus" />
              </span>
              <span>Pessoa</span>
            </Link>
          </div>
        </fieldset>

        <fieldset className="field">
          <legend>Em qual cartão?</legend>
          <div className="card-picker">
            {cards.map((c, i) => (
              <button
                key={c.id}
                type="button"
                className={`mini-card mini-card-${i % 4}`}
                aria-pressed={cardId === c.id}
                onClick={() => setCardId(c.id)}
              >
                <span className="mini-card-brand">{BRAND_LABEL[c.brand]}</span>
                <span className="mini-card-name">{c.nickname}</span>
                {cardId === c.id && (
                  <span className="mini-card-check">
                    <Icon name="check" size={14} />
                  </span>
                )}
              </button>
            ))}
          </div>
        </fieldset>

        <div className="grid-2">
          <Field label="O que foi?" error={apiError?.fieldError('description')}>
            {(p) => (
              <input
                {...p}
                required
                maxLength={200}
                placeholder="Geladeira, mercado..."
                value={description}
                onChange={(e) => setDescription(e.target.value)}
              />
            )}
          </Field>
          <Field label="Quando?" error={apiError?.fieldError('purchaseDate')}>
            {(p) => <input {...p} type="date" required value={date} onChange={(e) => setDate(e.target.value)} />}
          </Field>
        </div>

        <Field label="Parcelas" error={apiError?.fieldError('installmentCount')}>
          {(p) => (
            <div className="installments-control">
              <input
                {...p}
                type="range"
                min={1}
                max={maxInstallments}
                value={installments}
                onChange={(e) => setInstallments(Number(e.target.value))}
                aria-valuetext={installments === 1 ? 'À vista' : `${installments} parcelas`}
                style={{ ['--fill' as string]: `${((installments - 1) / (maxInstallments - 1)) * 100}%` }}
              />
              <span className="installments-value">{installments === 1 ? 'à vista' : `${installments}x`}</span>
            </div>
          )}
        </Field>

        <ReceiptPicker
          file={receiptFile}
          existing={existingReceipt}
          existingUrl={editing ? purchasesApi.receiptUrl(editing.id) : undefined}
          error={receiptError}
          onPick={(file, problem) => {
            setReceiptFile(file);
            setReceiptError(problem);
          }}
          onRemoveExisting={() => setReceiptRemoved(true)}
        />
      </div>

      <aside className="compose-preview" aria-live="polite">
        <div className="receipt">
          <span className="kicker">Como fica</span>
          <div className="receipt-who">
            <AvatarStack people={chosen} size={44} />
            <div>
              <strong>{description.trim() || 'Nova compra'}</strong>
              <small>
                {joinNames(chosen)} · {card.nickname}
              </small>
            </div>
          </div>
          <p className="receipt-total">{formatMoney(cents / 100)}</p>
          {shared && cents > 0 && !tooSmall && (
            <ul className="receipt-split">
              {chosen.map((p, i) => (
                <li key={p.id}>
                  <span className="receipt-split-dot" style={{ background: personColor(p.id, p.owner) }} />
                  {p.owner ? 'Você' : p.name}
                  <strong>{formatMoney(shares[i] / 100)}</strong>
                </li>
              ))}
            </ul>
          )}
          {firstMonth && cents > 0 && !tooSmall ? (
            <>
              <p className="receipt-line">
                {installments === 1 ? (
                  <>
                    Entra no acerto de <strong>{monthLabel(firstMonth).toLowerCase()}</strong>
                  </>
                ) : (
                  <>
                    <strong>{installments}x</strong> de {formatMoney(parts[parts.length - 1] / 100)}
                    {parts[0] !== parts[parts.length - 1] && <> (1ª de {formatMoney(parts[0] / 100)})</>}
                  </>
                )}
              </p>
              <div className="receipt-bars" aria-hidden="true">
                {parts.slice(0, PREVIEW_BARS).map((_, i) => (
                  <span key={`${installments}-${i}`} style={{ ['--i' as string]: i }}>
                    <i />
                    <small>{shortMonthLabel(addMonths(firstMonth, i)).split('/')[0]}</small>
                  </span>
                ))}
                {installments > PREVIEW_BARS && <em>+{installments - PREVIEW_BARS}</em>}
              </div>
              {installments > 1 && (
                <p className="receipt-note">
                  De {shortMonthLabel(firstMonth)} a {shortMonthLabel(addMonths(firstMonth, installments - 1))}
                </p>
              )}
            </>
          ) : (
            <p className="receipt-note">Digite o valor para ver em quais faturas a compra cai.</p>
          )}
          <p className="receipt-note">
            {card.nickname}: fecha dia {card.closingDay}, vence dia {card.dueDay}.
          </p>
          {(receiptFile || existingReceipt) && (
            <p className="receipt-note receipt-attached">
              <Icon name="clip" size={16} /> {receiptFile?.name ?? existingReceipt?.fileName}
            </p>
          )}
        </div>
        <Button type="submit" variant="ink" busy={busy} className="btn-block btn-lg" disabled={!ready}>
          {editing ? 'Salvar alterações' : <>Registrar {cents > 0 ? formatMoney(cents / 100) : 'compra'}</>}
        </Button>
      </aside>
    </form>
  );
}

/** Marca ou desmarca a pessoa. Sempre fica pelo menos uma: desmarcar a última não faz nada. */
function togglePerson(ids: number[], id: number): number[] {
  if (!ids.includes(id)) return [...ids, id];
  return ids.length === 1 ? ids : ids.filter((x) => x !== id);
}

function initialCard(cards: Card[], fromUrl: string | null): number {
  const candidates = [Number(fromUrl), Number(localStorage.getItem(LAST_CARD_KEY))];
  return candidates.find((id) => cards.some((c) => c.id === id)) ?? cards[0].id;
}
