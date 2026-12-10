import { useEffect, useId, useRef, useState, type ButtonHTMLAttributes, type InputHTMLAttributes, type ReactNode } from 'react';
import { errorMessage } from '../api/client';
import { initials, personColor } from '../lib/colors';
import { formatCents } from '../lib/money';
import { Icon, type IconName } from './Icon';

export function Spinner({ label = 'Carregando' }: { label?: string }) {
  return <span className="spinner" role="status" aria-label={label} />;
}

export function FullPageSpinner() {
  return (
    <div className="full-page-center">
      <Spinner />
    </div>
  );
}

type ButtonProps = ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: 'primary' | 'secondary' | 'danger' | 'danger-ghost' | 'ghost' | 'lime' | 'ink';
  icon?: IconName;
  busy?: boolean;
};

export function Button({ variant = 'primary', icon, busy, children, className = '', disabled, ...rest }: ButtonProps) {
  return (
    <button className={`btn btn-${variant} ${className}`} disabled={disabled || busy} aria-busy={busy} {...rest}>
      {busy ? <Spinner label="Aguarde" /> : icon && <Icon name={icon} size={18} />}
      {children}
    </button>
  );
}

export function IconButton({ icon, label, ...rest }: ButtonHTMLAttributes<HTMLButtonElement> & { icon: IconName; label: string }) {
  return (
    <button className="icon-btn" aria-label={label} title={label} {...rest}>
      <Icon name={icon} />
    </button>
  );
}

/** Rótulo + controle + mensagem de erro/ajuda, com os ids ligados para leitores de tela. */
export function Field({
  label,
  error,
  hint,
  children,
}: {
  label: string;
  error?: string;
  hint?: ReactNode;
  children: (props: { id: string; 'aria-invalid'?: boolean; 'aria-describedby'?: string }) => ReactNode;
}) {
  const id = useId();
  const descId = `${id}-desc`;
  return (
    <div className={`field ${error ? 'field-error' : ''}`}>
      <label htmlFor={id}>{label}</label>
      {children({ id, 'aria-invalid': error ? true : undefined, 'aria-describedby': error || hint ? descId : undefined })}
      {(error || hint) && (
        <p id={descId} className={error ? 'field-msg error' : 'field-msg'}>
          {error ?? hint}
        </p>
      )}
    </div>
  );
}

/** Campo de senha com o botão de olho para conferir o que foi digitado. */
export function PasswordInput(props: Omit<InputHTMLAttributes<HTMLInputElement>, 'type'>) {
  const [visible, setVisible] = useState(false);
  return (
    <div className="password-input">
      <input {...props} type={visible ? 'text' : 'password'} autoCapitalize="none" autoCorrect="off" spellCheck={false} />
      <IconButton
        type="button"
        icon={visible ? 'eyeOff' : 'eye'}
        label={visible ? 'Ocultar senha' : 'Mostrar senha'}
        aria-controls={props.id}
        // não tira o foco do campo: no celular, o teclado continua aberto
        onMouseDown={(e) => e.preventDefault()}
        onClick={() => setVisible((v) => !v)}
      />
    </div>
  );
}

/** Campo de dinheiro estilo maquininha: os dígitos entram pela direita (digitar 1234 = 12,34). */
export function MoneyInput({
  cents,
  onChange,
  hero,
  ...rest
}: {
  cents: number;
  onChange: (cents: number) => void;
  hero?: boolean;
  id?: string;
  'aria-invalid'?: boolean;
  'aria-describedby'?: string;
}) {
  return (
    <div className={hero ? 'money-input money-hero' : 'money-input'}>
      <span aria-hidden="true">R$</span>
      <input
        {...rest}
        inputMode="numeric"
        autoComplete="off"
        value={formatCents(cents)}
        onChange={(e) => {
          const digits = e.target.value.replace(/\D/g, '').slice(0, 12);
          onChange(Number(digits || '0'));
        }}
      />
    </div>
  );
}

export function ErrorState({ error, onRetry }: { error: unknown; onRetry?: () => void }) {
  return (
    <div className="state-box" role="alert">
      <p>{errorMessage(error)}</p>
      {onRetry && (
        <Button variant="secondary" onClick={onRetry}>
          Tentar de novo
        </Button>
      )}
    </div>
  );
}

export function EmptyState({ icon, title, children }: { icon: IconName; title: string; children?: ReactNode }) {
  return (
    <div className="state-box empty">
      <span className="empty-icon">
        <Icon name={icon} size={28} />
      </span>
      <h3>{title}</h3>
      {children}
    </div>
  );
}

export function Alert({ children, tone = 'error' }: { children: ReactNode; tone?: 'error' | 'success' }) {
  return (
    <div className={`alert alert-${tone}`} role={tone === 'error' ? 'alert' : 'status'}>
      {children}
    </div>
  );
}

/** Diálogo modal com <dialog> nativo (foco preso, Esc fecha, fundo inerte). */
export function Modal({ open, title, onClose, children }: { open: boolean; title: string; onClose: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) return;
    if (open && !dialog.open) dialog.showModal();
    if (!open && dialog.open) dialog.close();
  }, [open]);
  return (
    <dialog
      ref={ref}
      className="modal"
      onClose={onClose}
      onClick={(e) => e.target === ref.current && onClose()}
      aria-labelledby="modal-title"
    >
      <div className="modal-body">
        <header className="modal-header">
          <h2 id="modal-title">{title}</h2>
          <IconButton icon="close" label="Fechar" onClick={onClose} type="button" />
        </header>
        {open && children}
      </div>
    </dialog>
  );
}

/** Confirmação para ações destrutivas. onConfirm pode lançar erro: ele aparece dentro do diálogo. */
export function ConfirmDialog({
  open,
  title,
  message,
  confirmLabel,
  onConfirm,
  onClose,
}: {
  open: boolean;
  title: string;
  message: ReactNode;
  confirmLabel: string;
  onConfirm: () => Promise<void>;
  onClose: () => void;
}) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<unknown>();
  useEffect(() => {
    if (open) setError(undefined);
  }, [open]);
  return (
    <Modal open={open} title={title} onClose={onClose}>
      <div className="stack">
        <p>{message}</p>
        {error !== undefined && <Alert>{errorMessage(error)}</Alert>}
        <div className="row-end">
          <Button variant="secondary" type="button" onClick={onClose}>
            Cancelar
          </Button>
          <Button
            variant="danger"
            type="button"
            busy={busy}
            onClick={async () => {
              setBusy(true);
              try {
                await onConfirm();
                onClose();
              } catch (err) {
                setError(err);
              } finally {
                setBusy(false);
              }
            }}
          >
            {confirmLabel}
          </Button>
        </div>
      </div>
    </Modal>
  );
}

/** Bolinha com as iniciais na cor da pessoa. */
/** Até 3 avatares sobrepostos e um "+N" para o resto: as pessoas de uma compra dividida. */
export function AvatarStack({
  people,
  size = 36,
}: {
  people: { id: number; name: string; owner: boolean }[];
  size?: number;
}) {
  if (people.length === 1) {
    const p = people[0];
    return <Avatar name={p.owner ? 'Você' : p.name} color={personColor(p.id, p.owner)} size={size} />;
  }
  const shown = people.slice(0, people.length > 3 ? 2 : 3);
  const rest = people.length - shown.length;
  return (
    <span className="avatar-stack" style={{ ['--size' as string]: `${size}px` }} aria-hidden="true">
      {shown.map((p) => (
        <Avatar key={p.id} name={p.owner ? 'Você' : p.name} color={personColor(p.id, p.owner)} size={size * 0.8} />
      ))}
      {rest > 0 && <span className="avatar-bubble avatar-more" style={{ width: size * 0.8, height: size * 0.8, fontSize: size * 0.28 }}>+{rest}</span>}
    </span>
  );
}

export function Avatar({ name, color, size = 36 }: { name: string; color: string; size?: number }) {
  return (
    <span className="avatar-bubble" style={{ background: color, width: size, height: size, fontSize: size * 0.38 }} aria-hidden="true">
      {initials(name)}
    </span>
  );
}
