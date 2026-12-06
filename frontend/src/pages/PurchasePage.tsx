import { useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { cardsApi, purchasesApi } from '../api/endpoints';
import { Icon } from '../components/Icon';
import type { ReceiptInfo } from '../api/types';
import { formatBytes } from '../components/ReceiptPicker';
import { Alert, Avatar, AvatarStack, Button, ConfirmDialog, ErrorState, Spinner } from '../components/ui';
import { joinNames } from '../lib/billing';
import { personColor } from '../lib/colors';
import { formatMoney } from '../lib/money';
import { currentMonth, formatDate, monthLabel } from '../lib/months';
import { useLoad } from '../lib/useLoad';

/** Detalhe da compra em formato de "recibo", com a linha do tempo das parcelas. */
export function PurchasePage() {
  const id = Number(useParams().id);
  const navigate = useNavigate();
  const { flash, flashTone } = (useLocation().state as { flash?: string; flashTone?: 'error' } | null) ?? {};
  const [confirming, setConfirming] = useState(false);
  const data = useLoad(() => Promise.all([purchasesApi.get(id), cardsApi.list()]), [id]);

  if (data.error) return <ErrorState error={data.error} onRetry={data.reload} />;
  if (!data.data)
    return (
      <div className="page-spinner">
        <Spinner />
      </div>
    );

  const [purchase, cards] = data.data;
  const card = cards.find((c) => c.id === purchase.cardId);
  const shared = purchase.people.length > 1;
  const first = purchase.installments[0].statementMonth;
  const today = currentMonth();
  const charged = purchase.installments.filter((i) => i.statementMonth < today).length;

  return (
    <div className="page narrow">
      <Link to={`/?mes=${first}&cartao=${purchase.cardId}`} className="back-link">
        <Icon name="arrowLeft" size={18} /> Voltar ao acerto
      </Link>

      {flash && <Alert tone={flashTone ?? 'success'}>{flash}</Alert>}

      <article className="ticket">
        <header className="ticket-head">
          <AvatarStack people={purchase.people} size={56} />
          <div>
            <span className="kicker">{card?.nickname}</span>
            <h1>{purchase.description}</h1>
            <p className="muted">
              {joinNames(purchase.people)} · {formatDate(purchase.purchaseDate)}
            </p>
          </div>
        </header>

        <p className="ticket-total">{formatMoney(purchase.totalAmount)}</p>
        <p className="ticket-sub">
          {purchase.installmentCount === 1 ? 'À vista' : `${purchase.installmentCount}x`}
          {shared && ` · dividida entre ${purchase.people.length} pessoas`}
        </p>

        {shared && (
          <ul className="share-list" aria-label="Parte de cada pessoa">
            {purchase.people.map((p) => (
              <li key={p.id}>
                <Avatar name={p.owner ? 'Você' : p.name} color={personColor(p.id, p.owner)} size={32} />
                <span>{p.owner ? 'Você' : p.name}</span>
                <strong>{formatMoney(p.amount)}</strong>
              </li>
            ))}
          </ul>
        )}

        {purchase.installmentCount > 1 && (
          <div className="progress" aria-label={`${charged} de ${purchase.installmentCount} parcelas já em faturas passadas`}>
            <span style={{ width: `${(charged / purchase.installmentCount) * 100}%` }} />
          </div>
        )}

        <ol className="steps">
          {purchase.installments.map((i) => {
            const status = i.statementMonth < today ? 'past' : i.statementMonth === today ? 'now' : 'future';
            return (
              <li key={i.number} className={`step step-${status}`} style={{ ['--i' as string]: i.number }}>
                <Link to={`/?mes=${i.statementMonth}&cartao=${purchase.cardId}`}>
                  <span className="step-dot" aria-hidden="true">
                    {status === 'past' ? <Icon name="check" size={12} /> : i.number}
                  </span>
                  <span className="step-month">
                    {monthLabel(i.statementMonth)}
                    <small>{status === 'past' ? 'fatura passada' : status === 'now' ? 'fatura deste mês' : 'próximas faturas'}</small>
                  </span>
                  <span className="step-amount">{formatMoney(i.amount)}</span>
                </Link>
              </li>
            );
          })}
        </ol>
      </article>

      {purchase.receipt && <ReceiptCard purchaseId={purchase.id} receipt={purchase.receipt} />}

      <div className="ticket-actions">
        <Link to={`/compras/${id}/editar`} className="btn btn-ink">
          <Icon name="edit" size={18} /> Editar
        </Link>
        <Button variant="danger-ghost" icon="trash" onClick={() => setConfirming(true)}>
          Excluir
        </Button>
      </div>

      <ConfirmDialog
        open={confirming}
        title="Excluir compra?"
        message={
          <>
            "{purchase.description}" e {purchase.installmentCount === 1 ? 'a parcela' : `as ${purchase.installmentCount} parcelas`} saem
            de todas as faturas. Não dá para desfazer.
          </>
        }
        confirmLabel="Excluir"
        onClose={() => setConfirming(false)}
        onConfirm={async () => {
          await purchasesApi.remove(id);
          navigate(`/?mes=${first}&cartao=${purchase.cardId}`, {
            replace: true,
            state: { flash: `"${purchase.description}" foi excluída.` },
          });
        }}
      />
    </div>
  );
}

/** Comprovante anexado: foto aparece em miniatura; PDF vira um cartão de arquivo. Os dois abrem em outra aba. */
function ReceiptCard({ purchaseId, receipt }: { purchaseId: number; receipt: ReceiptInfo }) {
  const url = purchasesApi.receiptUrl(purchaseId);
  const isImage = receipt.contentType.startsWith('image/');
  return (
    <section className="receipt-card" aria-label="Comprovante">
      <a href={url} target="_blank" rel="noopener" className="receipt-card-link">
        {isImage ? (
          <img src={url} alt={`Comprovante: ${receipt.fileName}`} className="receipt-card-image" loading="lazy" />
        ) : (
          <span className="attachment-thumb attachment-icon" aria-hidden="true">
            <Icon name="file" size={24} />
          </span>
        )}
        <span className="attachment-info">
          <span className="kicker">Comprovante</span>
          <strong>{receipt.fileName}</strong>
          <small>
            {formatBytes(receipt.sizeBytes)} · abrir em outra aba
          </small>
        </span>
      </a>
    </section>
  );
}
