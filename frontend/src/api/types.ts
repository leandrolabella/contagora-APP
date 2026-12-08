// Tipos espelhando os DTOs do backend.

export type Me = { id: number; name: string; email: string; twoFactorEnabled: boolean };

/** Resposta do login quando a conta pede o código enviado por e-mail. */
export type TwoFactorChallenge = { twoFactorRequired: true; emailHint: string };

export type ReceiptInfo = { purchaseId: number; fileName: string; contentType: string; sizeBytes: number };

export type Person = { id: number; name: string; owner: boolean };

export const CARD_BRANDS = ['MASTERCARD', 'VISA', 'ELO', 'AMERICAN_EXPRESS', 'HIPERCARD', 'DISCOVER', 'OTHER'] as const;
export type CardBrand = (typeof CARD_BRANDS)[number];

export const BRAND_LABEL: Record<CardBrand, string> = {
  MASTERCARD: 'Mastercard',
  VISA: 'Visa',
  ELO: 'Elo',
  AMERICAN_EXPRESS: 'American Express',
  HIPERCARD: 'Hipercard',
  DISCOVER: 'Discover',
  OTHER: 'Outra',
};

export type Card = { id: number; nickname: string; brand: CardBrand; closingDay: number; dueDay: number };
export type CardInput = Omit<Card, 'id'>;

export type Installment = { number: number; amount: number; statementMonth: string };

export type Purchase = {
  id: number;
  cardId: number;
  /** Quem fez a compra (dono do cartão primeiro) e quanto do total fica com cada um. */
  people: PersonShare[];
  description: string;
  totalAmount: number;
  installmentCount: number;
  purchaseDate: string;
  installments: Installment[];
  receipt: ReceiptInfo | null;
};

export type PurchaseInput = {
  /** Vazio = o próprio dono do cartão. Com mais de uma pessoa, o valor é dividido em partes iguais. */
  personIds: number[];
  description: string;
  totalAmount: number;
  installmentCount: number;
  purchaseDate: string;
};

export type CardSummary = { id: number; nickname: string };

export type StatementItem = {
  /** Nulo nas cobranças recorrentes (aí vem `recurringId`). */
  purchaseId: number | null;
  recurringId: number | null;
  card: CardSummary;
  description: string;
  purchaseDate: string;
  /** Na recorrente: qual cobrança é esta (1 = a primeira). */
  installmentNumber: number;
  /** Na recorrente: o prazo, ou 0 quando não tem prazo. */
  installmentCount: number;
  amount: number;
  hasReceipt: boolean;
  /** Parte de cada pessoa nesta parcela (uma só, ou várias se a compra foi dividida). */
  shares: ItemShare[];
};
export type ItemShare = { personId: number; name: string; owner: boolean; amount: number };
export type PersonShare = { id: number; name: string; owner: boolean; amount: number };

export type PersonTotal = { personId: number; name: string; owner: boolean; total: number };

export type Statement = {
  month: string;
  card: CardSummary | null;
  closingDate: string | null;
  dueDate: string | null;
  total: number;
  people: PersonTotal[];
  items: StatementItem[];
};

export type RecurringPrice = { id: number; fromMonth: string; amount: number };

export type Recurring = {
  id: number;
  cardId: number;
  cardNickname: string;
  people: Person[];
  description: string;
  /** Dia da primeira cobrança; as próximas caem no mesmo dia dos meses seguintes. */
  startDate: string;
  /** Quantidade de cobranças; null = sem prazo (até encerrar). */
  chargeCount: number | null;
  /** Fatura da primeira cobrança (AAAA-MM). */
  firstMonth: string;
  /** Fatura em que foi encerrada, ou null. */
  endMonth: string | null;
  /** Última fatura com cobrança (prazo ou encerramento), ou null se não tem fim. */
  lastMonth: string | null;
  /** Histórico de valores, do mais antigo para o mais novo. */
  prices: RecurringPrice[];
};

export type RecurringInput = {
  personIds: number[];
  description: string;
  startDate: string;
  chargeCount: number | null;
};
