import { useEffect, useId, useMemo, useRef } from 'react';
import type { ReceiptInfo } from '../api/types';
import { Icon } from './Icon';

export const RECEIPT_MAX_BYTES = 5 * 1024 * 1024;
const ACCEPTED = ['image/jpeg', 'image/png', 'image/webp', 'application/pdf'];

/** Confere tipo e tamanho antes de enviar (a API confere de novo pelo conteúdo do arquivo). */
export function receiptProblem(file: File): string | undefined {
  if (!ACCEPTED.includes(file.type)) return 'Envie uma foto (JPG, PNG ou WebP) ou um PDF.';
  if (file.size > RECEIPT_MAX_BYTES) return 'O arquivo passa de 5 MB.';
  if (file.size === 0) return 'O arquivo está vazio.';
  return undefined;
}

export function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1).replace('.', ',')} MB`;
}

type Props = {
  /** arquivo novo escolhido agora (ainda não enviado) */
  file: File | null;
  /** comprovante que a compra já tem (na edição) */
  existing: ReceiptInfo | null;
  existingUrl?: string;
  error?: string;
  onPick: (file: File | null, error?: string) => void;
  onRemoveExisting: () => void;
};

/** Campo opcional de comprovante: foto ou PDF, com prévia antes de salvar. */
export function ReceiptPicker({ file, existing, existingUrl, error, onPick, onRemoveExisting }: Props) {
  const inputId = useId();
  const input = useRef<HTMLInputElement>(null);
  const preview = useMemo(() => (file && file.type.startsWith('image/') ? URL.createObjectURL(file) : null), [file]);
  useEffect(() => () => {
    if (preview) URL.revokeObjectURL(preview);
  }, [preview]);

  function choose(chosen: File | undefined) {
    if (input.current) input.current.value = ''; // permite escolher o mesmo arquivo de novo
    if (!chosen) return;
    const problem = receiptProblem(chosen);
    onPick(problem ? null : chosen, problem);
  }

  return (
    <fieldset className={`field ${error ? 'field-error' : ''}`}>
      <legend>
        Comprovante <span className="muted optional">(opcional)</span>
      </legend>
      <input
        ref={input}
        id={inputId}
        type="file"
        className="visually-hidden"
        accept={ACCEPTED.join(',')}
        onChange={(e) => choose(e.target.files?.[0])}
      />

      {file ? (
        <div className="attachment">
          {preview ? (
            <img src={preview} alt="" className="attachment-thumb" />
          ) : (
            <span className="attachment-thumb attachment-icon" aria-hidden="true">
              <Icon name="file" size={22} />
            </span>
          )}
          <span className="attachment-info">
            <strong>{file.name}</strong>
            <small>{formatBytes(file.size)} · será enviado ao salvar</small>
          </span>
          <button type="button" className="icon-btn" aria-label="Tirar o arquivo escolhido" onClick={() => onPick(null)}>
            <Icon name="close" size={18} />
          </button>
        </div>
      ) : existing ? (
        <div className="attachment">
          <span className="attachment-thumb attachment-icon" aria-hidden="true">
            <Icon name={existing.contentType === 'application/pdf' ? 'file' : 'clip'} size={22} />
          </span>
          <span className="attachment-info">
            <strong>{existing.fileName}</strong>
            <small>
              {formatBytes(existing.sizeBytes)}
              {existingUrl && (
                <>
                  {' · '}
                  <a href={existingUrl} target="_blank" rel="noopener">
                    abrir
                  </a>
                </>
              )}
            </small>
          </span>
          <label htmlFor={inputId} className="btn btn-secondary btn-sm">
            Trocar
          </label>
          <button type="button" className="icon-btn" aria-label="Remover comprovante" onClick={onRemoveExisting}>
            <Icon name="trash" size={18} />
          </button>
        </div>
      ) : (
        <label htmlFor={inputId} className="dropzone">
          <Icon name="clip" />
          <span>
            <strong>Anexar foto ou PDF</strong>
            <small>Nota fiscal, recibo da maquininha... até 5 MB</small>
          </span>
        </label>
      )}
      {error && (
        <p className="field-msg error" role="alert">
          {error}
        </p>
      )}
    </fieldset>
  );
}
