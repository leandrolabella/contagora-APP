import { useState, type FormEvent } from 'react';
import { errorMessage } from '../api/client';
import { peopleApi } from '../api/endpoints';
import type { Person } from '../api/types';
import { Alert, Button, ConfirmDialog, ErrorState, Field, IconButton, Modal, PersonDot, Spinner } from '../components/ui';
import { personColor } from '../lib/colors';
import { useLoad } from '../lib/useLoad';

export function PeoplePage() {
  const people = useLoad(() => peopleApi.list(), []);
  const [name, setName] = useState('');
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const [renaming, setRenaming] = useState<Person | null>(null);
  const [removing, setRemoving] = useState<Person | null>(null);

  async function add(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(undefined);
    try {
      await peopleApi.create(name);
      setName('');
      people.reload();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="page narrow">
      <h1 className="page-title">Pessoas</h1>
      <p className="muted">Quem usa seus cartões. Você aparece na lista para as suas próprias compras.</p>

      <form className="panel inline-form" onSubmit={add} noValidate>
        <Field label="Adicionar pessoa" error={error}>
          {(p) => (
            <input {...p} maxLength={100} placeholder="Ex.: Mãe, João" value={name} onChange={(e) => setName(e.target.value)} />
          )}
        </Field>
        <Button type="submit" icon="plus" busy={busy} disabled={!name.trim()}>
          Adicionar
        </Button>
      </form>

      {people.error ? (
        <ErrorState error={people.error} onRetry={people.reload} />
      ) : !people.data ? (
        <div className="page-spinner">
          <Spinner />
        </div>
      ) : (
        <ul className="panel list">
          {people.data.map((p) => (
            <li key={p.id} className="list-row">
              <PersonDot color={personColor(p.id, p.owner)} />
              <span className="person-name">
                {p.name}
                {p.owner && <span className="muted"> (você)</span>}
              </span>
              {!p.owner && (
                <span className="list-actions">
                  <IconButton icon="edit" label={`Renomear ${p.name}`} onClick={() => setRenaming(p)} />
                  <IconButton icon="trash" label={`Remover ${p.name}`} onClick={() => setRemoving(p)} />
                </span>
              )}
            </li>
          ))}
        </ul>
      )}

      <Modal open={renaming !== null} title="Renomear pessoa" onClose={() => setRenaming(null)}>
        {renaming && (
          <RenameForm
            person={renaming}
            onSaved={() => {
              setRenaming(null);
              people.reload();
            }}
          />
        )}
      </Modal>

      <ConfirmDialog
        open={removing !== null}
        title="Remover pessoa?"
        message={<>"{removing?.name}" sai da sua lista. Só é possível remover quem não tem compras registradas.</>}
        confirmLabel="Remover"
        onClose={() => setRemoving(null)}
        onConfirm={async () => {
          await peopleApi.remove(removing!.id);
          people.reload();
        }}
      />
    </div>
  );
}

function RenameForm({ person, onSaved }: { person: Person; onSaved: () => void }) {
  const [name, setName] = useState(person.name);
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    try {
      await peopleApi.rename(person.id, name);
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  }

  return (
    <form className="stack" onSubmit={submit} noValidate>
      {error && <Alert>{error}</Alert>}
      <Field label="Nome">
        {(p) => <input {...p} required maxLength={100} value={name} onChange={(e) => setName(e.target.value)} autoFocus />}
      </Field>
      <div className="row-end">
        <Button type="submit" busy={busy} disabled={!name.trim()}>
          Salvar
        </Button>
      </div>
    </form>
  );
}
