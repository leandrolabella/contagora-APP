import { api } from './client';
import type {
  Card,
  CardInput,
  Me,
  Person,
  Purchase,
  PurchaseInput,
  ReceiptInfo,
  Recurring,
  RecurringInput,
  Statement,
  TwoFactorChallenge,
} from './types';

export const authApi = {
  me: () => api.get<Me>('/api/v1/me'),
  /** `remember`: continua conectado depois de fechar o navegador. */
  login: (email: string, password: string, remember: boolean) =>
    api.post<Me | TwoFactorChallenge>('/api/v1/auth/login', { email, password, remember }),
  verifyLoginCode: (code: string) => api.post<Me>('/api/v1/auth/login/2fa', { code }),
  resendLoginCode: () => api.post('/api/v1/auth/login/2fa/resend'),
  forgotPassword: (email: string) => api.post('/api/v1/auth/password/forgot', { email }),
  resetPassword: (token: string, newPassword: string) => api.post('/api/v1/auth/password/reset', { token, newPassword }),
  startTwoFactorSetup: () => api.post('/api/v1/me/2fa/setup'),
  enableTwoFactor: (code: string) => api.post<Me>('/api/v1/me/2fa/enable', { code }),
  disableTwoFactor: (password: string) => api.post<Me>('/api/v1/me/2fa/disable', { password }),
  register: (name: string, email: string, password: string) =>
    api.post<Me>('/api/v1/auth/register', { name, email, password }),
  logout: () => api.post('/api/v1/auth/logout'),
  changePassword: (currentPassword: string, newPassword: string) =>
    api.put('/api/v1/me/password', { currentPassword, newPassword }),
};

export const peopleApi = {
  list: () => api.get<Person[]>('/api/v1/people'),
  create: (name: string) => api.post<Person>('/api/v1/people', { name }),
  rename: (id: number, name: string) => api.put<Person>(`/api/v1/people/${id}`, { name }),
  remove: (id: number) => api.delete(`/api/v1/people/${id}`),
};

export const cardsApi = {
  list: () => api.get<Card[]>('/api/v1/cards'),
  create: (input: CardInput) => api.post<Card>('/api/v1/cards', input),
  update: (id: number, input: CardInput) => api.put<Card>(`/api/v1/cards/${id}`, input),
  remove: (id: number) => api.delete(`/api/v1/cards/${id}`),
};

export const purchasesApi = {
  create: (cardId: number, input: PurchaseInput) => api.post<Purchase>(`/api/v1/cards/${cardId}/purchases`, input),
  listByCard: (cardId: number) => api.get<Purchase[]>(`/api/v1/cards/${cardId}/purchases`),
  get: (id: number) => api.get<Purchase>(`/api/v1/purchases/${id}`),
  update: (id: number, input: PurchaseInput & { cardId: number }) => api.put<Purchase>(`/api/v1/purchases/${id}`, input),
  remove: (id: number) => api.delete(`/api/v1/purchases/${id}`),
  uploadReceipt: (id: number, file: File) => api.putFile<ReceiptInfo>(`/api/v1/purchases/${id}/receipt`, file),
  removeReceipt: (id: number) => api.delete(`/api/v1/purchases/${id}/receipt`),
  /** Endereço do arquivo: abre direto no navegador (o cookie de sessão vai junto). */
  receiptUrl: (id: number) => `/api/v1/purchases/${id}/receipt`,
};

export const recurringApi = {
  list: () => api.get<Recurring[]>('/api/v1/recurring'),
  get: (id: number) => api.get<Recurring>(`/api/v1/recurring/${id}`),
  create: (cardId: number, input: RecurringInput & { amount: number }) =>
    api.post<Recurring>(`/api/v1/cards/${cardId}/recurring`, input),
  update: (id: number, input: RecurringInput & { cardId: number }) =>
    api.put<Recurring>(`/api/v1/recurring/${id}`, input),
  /** Novo valor a partir da fatura `fromMonth`; as anteriores ficam como estavam. */
  setPrice: (id: number, fromMonth: string, amount: number) =>
    api.post<Recurring>(`/api/v1/recurring/${id}/prices`, { fromMonth, amount }),
  removePrice: (id: number, priceId: number) => api.delete<Recurring>(`/api/v1/recurring/${id}/prices/${priceId}`),
  /** Encerra depois da fatura `lastMonth`; null reativa. */
  end: (id: number, lastMonth: string | null) => api.put<Recurring>(`/api/v1/recurring/${id}/end`, { lastMonth }),
  remove: (id: number) => api.delete(`/api/v1/recurring/${id}`),
};

export const statementsApi = {
  ofUser: (month: string) => api.get<Statement>(`/api/v1/statements/${month}`),
  ofCard: (cardId: number, month: string) => api.get<Statement>(`/api/v1/cards/${cardId}/statements/${month}`),
  /** PDF do acerto do mês (todos os cartões ou um só). */
  reportUrl: (month: string, cardId?: number | null) =>
    `/api/v1/statements/${month}/report.pdf${cardId ? `?cardId=${cardId}` : ''}`,
};
