// Cor estável por pessoa (pelo id), para chips e barras. O dono sempre usa a cor principal.
const PALETTE = ['#d9622b', '#7a5bd1', '#c2417a', '#2f80c9', '#b58a12', '#8a5a3c', '#5b6bd1'];

export function personColor(personId: number, owner: boolean): string {
  return owner ? 'var(--primary)' : PALETTE[personId % PALETTE.length];
}
