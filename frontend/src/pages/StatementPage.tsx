import { useState } from 'react';
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { cardsApi, statementsApi } from '../api/endpoints';
import type { Statement } from '../api/types';
import { Icon } from '../components/Icon';
import { Alert, Button, EmptyState, ErrorState, IconButton, PersonDot, Spinner } from '../components/ui';
import { personColor } from '../lib/colors';
import { formatMoney } from '../lib/money';
import { addMonths, currentMonth, formatDate, formatShortDate, isValidMonth, monthLabel, shortMonthLabel } from '../lib/months';
import { useLoad } from '../lib/useLoad';

export function StatementPage() {
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();
  const flash = (useLocation().state as { flash?: string } | null)?.flash;

  const month = isValidMonth(params.get('mes')) ? params.get('mes')! : currentMonth();
  const cardId = Number(params.get('cartao')) || null;
  const [personFilter, setPersonFilter] = useState<number | null>(null);

  const cards = useLoad(() => cardsApi.list(), []);
  const statement = useLoad(
    () => (cardId ? statementsApi.ofCard(cardId, month) : statementsApi.ofUser(month)),
    [cardId, month],
  );

  function update(next: { mes?: string; cartao?: number | null }) {
    const p = new URLSearchParams(params);
    if (next.mes !== undefined) p.set('mes', next.mes);
    if (next.cartao !== undefined) {
      if (next.cartao) p.set('cartao', String(next.cartao));
      else p.delete('cartao');
    }
    setPersonFilter(null);
    setParams(p, { replace: true });
  }

  if (cards.error) return <ErrorState error={cards.error} onRetry={cards.reload} />;
  if (!cards.data) return <PageSpinner />;

  if (cards.data.length === 0) {
    return (
      <div className="page">
        <EmptyState icon="card" title="Comece cadastrando um cartão">
          <p>Informe o dia em que a fatura fecha e o dia em que ela vence. Assim o Contagora sabe em qual fatura cai cada parcela.</p>
          <Link to="/cartoes?novo=1" className="btn btn-primary">
            Cadastrar cartão
          </Link>
        </EmptyState>
      </div>
    );
  }

  const data = statement.data;
  const items = data?.items.filter((i) => personFilter === null || i.personId === personFilter) ?? [];

  return (
    <div className="page">
      {flash && <Alert tone="success">{flash}</Alert>}

      <div className="month-nav">
        <IconButton icon="chevronLeft" label="Mês anterior" onClick={() => update({ mes: addMonths(month, -1) })} />
        <div className="month-nav-title">
          <span className="eyebrow">Fatura de</span>
          <h1>{monthLabel(month)}</h1>
        </div>
        <IconButton icon="chevronRight" label="Próximo mês" onClick={() => update({ mes: addMonths(month, 1) })} />
      </div>
      {month !== currentMonth() && (
        <p className="center">
          <button className="link-btn" onClick={() => update({ mes: currentMonth() })}>
            Voltar para {monthLabel(currentMonth(), true).toLowerCase()}
          </button>
        </p>
      )}

      <div className="chips" role="group" aria-label="Filtrar por cartão">
        <button className="chip" aria-pressed={cardId === null} onClick={() => update({ cartao: null })}>
          Todos os cartões
        </button>
        {cards.data.map((c) => (
          <button key={c.id} className="chip" aria-pressed={cardId === c.id} onClick={() => update({ cartao: c.id })}>
            {c.nickname}
          </button>
        ))}
      </div>

      {statement.error ? (
        <ErrorState error={statement.error} onRetry={statement.reload} />
      ) : !data ? (
        <PageSpinner />
      ) : (
        <div className={statement.loading ? 'stack is-reloading' : 'stack'}>
          <section className="panel total-panel" aria-label="Total da fatura">
            <div>
              <span className="eyebrow">Total {cardId ? 'da fatura' : 'das faturas'}</span>
              <p className="total-value">{formatMoney(data.total)}</p>
              {data.closingDate && data.dueDate && (
                <p className="muted small">
                  Fecha em {formatDate(data.closingDate)} · Vence em {formatDate(data.dueDate)}
                </p>
              )}
            </div>
            {data.total > 0 && <ShareButton statement={data} />}
          </section>

          {data.people.length > 0 && (
            <section className="panel">
              <h2 className="panel-title">Quem deve quanto</h2>
              <ul className="people-totals">
                {data.people.map((p) => {
                  const color = personColor(p.personId, p.owner);
                  const share = data.total > 0 ? (p.total / data.total) * 100 : 0;
                  const active = personFilter === p.personId;
                  return (
                    <li key={p.personId}>
                      <button
                        className="person-total"
                        aria-pressed={active}
                        onClick={() => setPersonFilter(active ? null : p.personId)}
                        title={active ? 'Mostrar todas as compras' : `Mostrar só as compras de ${p.name}`}
                      >
                        <span className="person-total-head">
                          <PersonDot color={color} />
                          <span className="person-name">
                            {p.name}
                            {p.owner && <span className="muted"> (você)</span>}
                          </span>
                          <span className="amount">{formatMoney(p.total)}</span>
                        </span>
                        <span className="bar" aria-hidden="true">
                          <span style={{ width: `${share}%`, background: color }} />
                        </span>
                      </button>
                    </li>
                  );
                })}
              </ul>
            </section>
          )}

          <section className="panel">
            <div className="panel-title-row">
              <h2 className="panel-title">
                Compras {personFilter !== null && <span className="muted">de {data.people.find((p) => p.personId === personFilter)?.name}</span>}
              </h2>
              {personFilter !== null && (
                <button className="link-btn" onClick={() => setPersonFilter(null)}>
                  Ver todas
                </button>
              )}
            </div>
            {items.length === 0 ? (
              <div className="empty-inline">
                <p className="muted">Nenhuma compra nesta fatura.</p>
                <Button icon="plus" variant="secondary" onClick={() => navigate('/nova-compra' + (cardId ? `?cartao=${cardId}` : ''))}>
                  Registrar compra
                </Button>
              </div>
            ) : (
              <ul className="items">
                {items.map((item) => {
                  const owner = data.people.find((p) => p.personId === item.personId)?.owner ?? false;
                  return (
                    <li key={`${item.purchaseId}-${item.installmentNumber}`}>
                      <Link to={`/compras/${item.purchaseId}`} className="item">
                        <span className="item-date">{formatShortDate(item.purchaseDate)}</span>
                        <span className="item-main">
                          <span className="item-desc">{item.description}</span>
                          <span className="item-meta">
                            <PersonDot color={personColor(item.personId, owner)} />
                            {item.personName}
                            {!cardId && <> · {item.card.nickname}</>}
                            {item.installmentCount > 1 && (
                              <span className="badge">
                                {item.installmentNumber}/{item.installmentCount}
                              </span>
                            )}
                          </span>
                        </span>
                        <span className="amount">{formatMoney(item.amount)}</span>
                        <Icon name="chevronRight" size={16} />
                      </Link>
                    </li>
                  );
                })}
              </ul>
            )}
          </section>
        </div>
      )}
    </div>
  );
}

/** Copia (ou compartilha, no celular) um resumo em texto para mandar no grupo da família. */
function ShareButton({ statement }: { statement: Statement }) {
  const [done, setDone] = useState(false);
  const text = [
    `Fatura de ${shortMonthLabel(statement.month)}${statement.card ? ` (${statement.card.nickname})` : ''}`,
    ...statement.people.map((p) => `• ${p.name}: ${formatMoney(p.total)}`),
    `Total: ${formatMoney(statement.total)}`,
  ].join('\n');

  async function share() {
    try {
      if (navigator.share && matchMedia('(pointer: coarse)').matches) {
        await navigator.share({ text });
        return;
      }
      await navigator.clipboard.writeText(text);
      setDone(true);
      setTimeout(() => setDone(false), 2500);
    } catch {
      // usuário cancelou o compartilhamento: nada a fazer
    }
  }

  return (
    <Button variant="secondary" onClick={share} aria-live="polite">
      {done ? 'Resumo copiado!' : 'Copiar resumo'}
    </Button>
  );
}

function PageSpinner() {
  return (
    <div className="page-spinner">
      <Spinner />
    </div>
  );
}
