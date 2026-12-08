import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './auth/AuthContext';
import { PublicOnly, RequireAuth } from './auth/routes';
import { AppShell } from './components/AppShell';
import { AccountPage } from './pages/AccountPage';
import { CardsPage } from './pages/CardsPage';
import { LoginPage } from './pages/LoginPage';
import { ForgotPasswordPage, ResetPasswordPage } from './pages/PasswordResetPages';
import { EditPurchasePage, NewPurchasePage } from './pages/NewPurchasePage';
import { PeoplePage } from './pages/PeoplePage';
import { PurchasePage } from './pages/PurchasePage';
import { EditRecurringPage, RecurringListPage, RecurringPage } from './pages/RecurringPages';
import { RegisterPage } from './pages/RegisterPage';
import { StatementPage } from './pages/StatementPage';
import '@fontsource-variable/outfit';
import './styles.css';

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          <Route element={<PublicOnly />}>
            <Route path="/entrar" element={<LoginPage />} />
            <Route path="/criar-conta" element={<RegisterPage />} />
            <Route path="/esqueci-senha" element={<ForgotPasswordPage />} />
          </Route>
          {/* aberta pelo link do e-mail, logado ou não */}
          <Route path="/redefinir-senha" element={<ResetPasswordPage />} />
          <Route element={<RequireAuth />}>
            <Route element={<AppShell />}>
              <Route index element={<StatementPage />} />
              <Route path="/nova-compra" element={<NewPurchasePage />} />
              <Route path="/compras/:id" element={<PurchasePage />} />
              <Route path="/compras/:id/editar" element={<EditPurchasePage />} />
              <Route path="/recorrentes" element={<RecurringListPage />} />
              <Route path="/recorrentes/:id" element={<RecurringPage />} />
              <Route path="/recorrentes/:id/editar" element={<EditRecurringPage />} />
              <Route path="/cartoes" element={<CardsPage />} />
              <Route path="/pessoas" element={<PeoplePage />} />
              <Route path="/conta" element={<AccountPage />} />
            </Route>
          </Route>
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  </StrictMode>,
);
