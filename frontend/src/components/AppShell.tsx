import { NavLink, Outlet, Link } from 'react-router-dom';
import { useMe } from '../auth/AuthContext';
import { Icon, type IconName } from './Icon';

const NAV: { to: string; label: string; icon: IconName; end?: boolean }[] = [
  { to: '/', label: 'Fatura', icon: 'receipt', end: true },
  { to: '/cartoes', label: 'Cartões', icon: 'card' },
  { to: '/pessoas', label: 'Pessoas', icon: 'people' },
];

export function AppShell() {
  const me = useMe();
  return (
    <div className="app">
      <a href="#main" className="skip-link">
        Pular para o conteúdo
      </a>
      <header className="topbar">
        <div className="topbar-inner">
          <Link to="/" className="brand" aria-label="Contagora, início">
            <img src="/favicon.svg" alt="" width={28} height={28} />
            <span>Contagora</span>
          </Link>
          <nav className="desktop-nav" aria-label="Principal">
            {NAV.map((item) => (
              <NavLink key={item.to} to={item.to} end={item.end}>
                {item.label}
              </NavLink>
            ))}
          </nav>
          <div className="topbar-actions">
            <Link to="/nova-compra" className="btn btn-primary desktop-only">
              <Icon name="plus" size={18} />
              Nova compra
            </Link>
            <NavLink to="/conta" className="avatar desktop-only" aria-label={`Minha conta (${me.name})`} title="Minha conta">
              {me.name.trim().charAt(0).toUpperCase()}
            </NavLink>
          </div>
        </div>
      </header>

      <main id="main" className="content">
        <Outlet />
      </main>

      <nav className="tabbar" aria-label="Principal">
        <NavLink to="/" end>
          <Icon name="receipt" />
          <span>Fatura</span>
        </NavLink>
        <NavLink to="/cartoes">
          <Icon name="card" />
          <span>Cartões</span>
        </NavLink>
        <NavLink to="/nova-compra" className="tab-add" aria-label="Nova compra">
          <span className="tab-add-circle">
            <Icon name="plus" size={26} />
          </span>
        </NavLink>
        <NavLink to="/pessoas">
          <Icon name="people" />
          <span>Pessoas</span>
        </NavLink>
        <NavLink to="/conta">
          <Icon name="user" />
          <span>Conta</span>
        </NavLink>
      </nav>
    </div>
  );
}
