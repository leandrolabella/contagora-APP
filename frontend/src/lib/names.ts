// Mesmas regras de br.com.devleo.partecerta.common.text.Names, para avisar antes de enviar.
// A API valida de novo; aqui é só para a pessoa não esperar a ida e volta.

export const PERSON_MAX = 40;
export const CARD_MAX = 30;

const PERSON = /^\p{L}[\p{L}\p{M} '’.-]*$/u;
const CARD = /^[\p{L}\p{N}][\p{L}\p{M}\p{N} '’.&/+()-]*$/u;

export function cleanName(value: string): string {
  return value.normalize('NFC').trim().replace(/\s+/g, ' ');
}

const length = (s: string) => [...s].length;

export function personNameProblem(value: string): string | undefined {
  const name = cleanName(value);
  if (!name) return 'Informe o nome.';
  if (length(name) < 2) return 'O nome precisa ter pelo menos 2 letras.';
  if (length(name) > PERSON_MAX) return `O nome pode ter até ${PERSON_MAX} caracteres.`;
  if (!PERSON.test(name)) return 'Use só letras, espaços, apóstrofo, hífen ou ponto. O nome começa com uma letra.';
  return undefined;
}

export function cardNicknameProblem(value: string): string | undefined {
  const nickname = cleanName(value);
  if (!nickname) return 'Informe o apelido do cartão.';
  if (length(nickname) < 2) return 'O apelido precisa ter pelo menos 2 caracteres.';
  if (length(nickname) > CARD_MAX) return `O apelido pode ter até ${CARD_MAX} caracteres.`;
  if (!CARD.test(nickname)) return 'Use letras, números, espaços e os sinais - . & / + ( ). O apelido começa com letra ou número.';
  return undefined;
}
