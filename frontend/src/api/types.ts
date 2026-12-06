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
  purchaseId: number;
  card: CardSummary;
  description: string;
  purchaseDate: string;
  installmentNumber: number;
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
