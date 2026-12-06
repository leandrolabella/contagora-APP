import { useCallback, useEffect, useRef, useState } from 'react';

type State<T> = { data: T | undefined; error: unknown; loading: boolean };

/**
 * Carrega dados assíncronos e recarrega quando as dependências mudam.
 * Ignora respostas que chegam fora de ordem (ex.: trocar de mês rapidamente).
 */
export function useLoad<T>(loader: () => Promise<T>, deps: unknown[]) {
  const [state, setState] = useState<State<T>>({ data: undefined, error: undefined, loading: true });
  const requestId = useRef(0);

  // eslint-disable-next-line react-hooks/exhaustive-deps
  const load = useCallback(loader, deps);

  const run = useCallback(() => {
    const id = ++requestId.current;
    setState((s) => ({ ...s, loading: true, error: undefined }));
    load().then(
      (data) => id === requestId.current && setState({ data, error: undefined, loading: false }),
      (error) => id === requestId.current && setState((s) => ({ ...s, error, loading: false })),
    );
  }, [load]);

  useEffect(run, [run]);

  return { ...state, reload: run };
}
