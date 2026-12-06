// Cada pessoa tem uma cor de "bloco" estável (pelo id). O dono é sempre o lima da marca.
// Todas as cores são claras o bastante para texto em --ink por cima (contraste >= 7:1).
const PALETTE = ['#ff9b7a', '#8fd0ff', '#c8b6ff', '#ffd46b', '#7ee2b8', '#ff9fcf', '#b5c7ff', '#ffb86b'];
export const OWNER_COLOR = '#d4f56b';

export function personColor(personId: number, owner: boolean): string {
  return owner ? OWNER_COLOR : PALETTE[personId % PALETTE.length];
}

export function initials(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return '?';
  const first = parts[0][0];
  const last = parts.length > 1 ? parts[parts.length - 1][0] : '';
  return (first + last).toUpperCase();
}
