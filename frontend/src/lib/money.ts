const brl = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });

/** 1234.5 -> "R$ 1.234,50" */
export function formatMoney(value: number): string {
  return brl.format(value);
}

/** Centavos inteiros -> "1.234,50" (sem o símbolo), para o campo de valor. */
export function formatCents(cents: number): string {
  return (cents / 100).toLocaleString('pt-BR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}
