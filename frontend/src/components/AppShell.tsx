import { Link, NavLink, Outlet } from 'react-router-dom';
import { useMe } from '../auth/AuthContext';
import { OWNER_COLOR } from '../lib/colors';
import { Icon, type IconName } from './Icon';
import { Avatar } from './ui';

const NAV: { to: string; label: string; icon: IconName; end?: boolean }[] = [
  { to: '/', label: 'Acerto', icon: 'pie', end: true },
  { to: '/recorrentes', label: 'Recorrentes', icon: 'repeat' },
  { to: '/cartoes', label: 'Cartões', icon: 'card' },
  { to: '/pessoas', label: 'Pessoas', icon: 'people' },
  { to: '/conta', label: 'Conta', icon: 'user' },
];

export function Logo() {
  return (
    <span className="logo">
      <span className="logo-mark" aria-hidden="true">
        <span />
        <span />
      </span>
      partecerta
    </span>
  );
}

/**
 * Computador: barra lateral escura com a navegação e o botão de nova compra.
 * Celular: cabeçalho simples + uma doca flutuante (pílula) com as seções e o "+".
 */
export function AppShell() {
  const me = useMe();
  return (
    <div className="shell">
      <a href="#main" className="skip-link">
        Pular para o conteúdo
      </a>

      <aside className="sidebar" aria-label="Navegação">
        <Link to="/" className="sidebar-logo" aria-label="Parte Certa, início">
          <Logo />
        </Link>
        <Link to="/nova-compra" className="btn btn-lime btn-block sidebar-cta">
          <Icon name="plus" size={20} />
          Nova compra
        </Link>
        <nav className="sidebar-nav" aria-label="Principal">
          {NAV.map((item) => (
            <NavLink key={item.to} to={item.to} end={item.end}>
              <Icon name={item.icon} />
              {item.label}
            </NavLink>
          ))}
        </nav>
        <div className="sidebar-me">
          <Avatar name={me.name} color={OWNER_COLOR} size={36} />
          <span>
            <strong>{me.name}</strong>
            <small>{me.email}</small>
          </span>
        </div>
      </aside>

      <header className="mobile-header">
        <Link to="/" aria-label="Parte Certa, início">
          <Logo />
        </Link>
        <Link to="/conta" aria-label={`Minha conta (${me.name})`}>
          <Avatar name={me.name} color={OWNER_COLOR} size={34} />
        </Link>
      </header>

      <main id="main" className="main">
        <Outlet />
      </main>

      <nav className="dock" aria-label="Principal">
        {NAV.slice(0, 4).map((item) => (
          <NavLink key={item.to} to={item.to} end={item.end} aria-label={item.label}>
            <Icon name={item.icon} size={22} />
            <span>{item.label}</span>
          </NavLink>
        ))}
        <Link to="/nova-compra" className="dock-add" aria-label="Nova compra">
          <Icon name="plus" size={26} />
        </Link>
      </nav>
    </div>
  );
}
