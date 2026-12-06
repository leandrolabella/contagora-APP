import { api } from './client';
import type { Card, CardInput, Me, Person, Purchase, PurchaseInput, Statement } from './types';

export const authApi = {
  me: () => api.get<Me>('/api/v1/me'),
  login: (email: string, password: string) => api.post<Me>('/api/v1/auth/login', { email, password }),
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
};

export const statementsApi = {
  ofUser: (month: string) => api.get<Statement>(`/api/v1/statements/${month}`),
  ofCard: (cardId: number, month: string) => api.get<Statement>(`/api/v1/cards/${cardId}/statements/${month}`),
};
