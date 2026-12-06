import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { cardsApi, purchasesApi } from '../api/endpoints';
import { Icon } from '../components/Icon';
import { Button, ConfirmDialog, ErrorState, Spinner } from '../components/ui';
import { formatMoney } from '../lib/money';
import { formatDate, monthLabel } from '../lib/months';
import { useLoad } from '../lib/useLoad';

export function PurchasePage() {
  const id = Number(useParams().id);
  const navigate = useNavigate();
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
  const first = purchase.installments[0].statementMonth;

  return (
    <div className="page narrow">
      <Link to={`/?mes=${first}&cartao=${purchase.cardId}`} className="back-link">
        <Icon name="arrowLeft" size={18} /> Voltar para a fatura
      </Link>
      <section className="panel stack">
        <div>
          <span className="eyebrow">{card?.nickname}</span>
          <h1 className="page-title">{purchase.description}</h1>
        </div>
        <dl className="details">
          <div>
            <dt>Valor total</dt>
            <dd className="amount">{formatMoney(purchase.totalAmount)}</dd>
          </div>
          <div>
            <dt>Quem comprou</dt>
            <dd>{purchase.person.name}</dd>
          </div>
          <div>
            <dt>Data</dt>
            <dd>{formatDate(purchase.purchaseDate)}</dd>
          </div>
          <div>
            <dt>Parcelas</dt>
            <dd>{purchase.installmentCount === 1 ? 'À vista' : `${purchase.installmentCount}x`}</dd>
          </div>
        </dl>

        <h2 className="panel-title">Em quais faturas</h2>
        <ul className="installments">
          {purchase.installments.map((i) => (
            <li key={i.number}>
              <Link to={`/?mes=${i.statementMonth}&cartao=${purchase.cardId}`}>
                <span className="badge">
                  {i.number}/{purchase.installmentCount}
                </span>
                <span>{monthLabel(i.statementMonth)}</span>
                <span className="amount">{formatMoney(i.amount)}</span>
              </Link>
            </li>
          ))}
        </ul>

        <div className="row-end">
          <Button variant="danger" icon="trash" onClick={() => setConfirming(true)}>
            Excluir compra
          </Button>
        </div>
      </section>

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
            state: { flash: `Compra "${purchase.description}" excluída.` },
          });
        }}
      />
    </div>
  );
}
