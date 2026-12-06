// Meses no formato da API: "AAAA-MM". Uma fatura é identificada pelo mês de VENCIMENTO.

export function currentMonth(today = new Date()): string {
  return toMonth(today.getFullYear(), today.getMonth() + 1);
}

export function toMonth(year: number, month: number): string {
  return `${year}-${String(month).padStart(2, '0')}`;
}

export function parseMonth(value: string): { year: number; month: number } {
  const [y, m] = value.split('-').map(Number);
  return { year: y, month: m };
}

export function addMonths(value: string, delta: number): string {
  const { year, month } = parseMonth(value);
  const index = year * 12 + (month - 1) + delta;
  return toMonth(Math.floor(index / 12), (index % 12) + 1);
}

export function isValidMonth(value: string | null): value is string {
  return !!value && /^\d{4}-(0[1-9]|1[0-2])$/.test(value);
}

/** "2026-04" -> "Abril de 2026" (ou "Abril" quando omitYear) */
export function monthLabel(value: string, omitYear = false): string {
  const { year, month } = parseMonth(value);
  const name = new Date(year, month - 1, 1).toLocaleDateString('pt-BR', { month: 'long' });
  const cap = name.charAt(0).toUpperCase() + name.slice(1);
  return omitYear ? cap : `${cap} de ${year}`;
}

/** "2026-04" -> "abr/26" */
export function shortMonthLabel(value: string): string {
  const { year, month } = parseMonth(value);
  const name = new Date(year, month - 1, 1).toLocaleDateString('pt-BR', { month: 'short' }).replace('.', '');
  return `${name}/${String(year).slice(2)}`;
}

/** "2026-03-10" -> "10/03/2026" */
export function formatDate(iso: string): string {
  const [y, m, d] = iso.split('-');
  return `${d}/${m}/${y}`;
}

/** "2026-03-10" -> "10 mar" */
export function formatShortDate(iso: string): string {
  const [y, m, d] = iso.split('-').map(Number);
  const name = new Date(y, m - 1, d).toLocaleDateString('pt-BR', { month: 'short' }).replace('.', '');
  return `${d} ${name}`;
}

/** Data local de hoje em "AAAA-MM-DD" (não usar toISOString, que converte para UTC). */
export function todayIso(today = new Date()): string {
  return `${toMonth(today.getFullYear(), today.getMonth() + 1)}-${String(today.getDate()).padStart(2, '0')}`;
}
