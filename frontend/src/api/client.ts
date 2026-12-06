// Cliente HTTP mínimo sobre fetch.
// - O cookie de sessão vai sozinho: frontend e API são a mesma origem (proxy do Vite em dev).
// - Em escritas, envia o token CSRF lido do cookie XSRF-TOKEN no header X-XSRF-TOKEN.
// - Erros da API chegam como ProblemDetail ({ status, code, detail, errors? }) e viram ApiError.

export type FieldError = { field: string; message: string };

export type Problem = {
  status: number;
  code: string;
  detail: string;
  errors?: FieldError[];
};

export class ApiError extends Error {
  readonly problem: Problem;
  constructor(problem: Problem) {
    super(problem.detail);
    this.problem = problem;
  }
  get code() {
    return this.problem.code;
  }
  get status() {
    return this.problem.status;
  }
  /** Mensagem de um campo específico, para mostrar embaixo do input. */
  fieldError(field: string): string | undefined {
    return this.problem.errors?.find((e) => e.field === field)?.message;
  }
}

function readCookie(name: string): string | undefined {
  const raw = document.cookie
    .split('; ')
    .find((c) => c.startsWith(name + '='))
    ?.slice(name.length + 1);
  return raw ? decodeURIComponent(raw) : undefined;
}

async function csrfToken(): Promise<string | undefined> {
  let token = readCookie('XSRF-TOKEN');
  if (!token) {
    await fetch('/api/v1/auth/csrf', { credentials: 'same-origin' });
    token = readCookie('XSRF-TOKEN');
  }
  return token;
}

/** Chamado quando qualquer requisição volta 401: a sessão acabou (logout em outro lugar, senha trocada...). */
let onUnauthenticated: () => void = () => {};
export function setUnauthenticatedHandler(handler: () => void) {
  onUnauthenticated = handler;
}

async function request<T>(method: string, url: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = { Accept: 'application/json' };
  const isForm = body instanceof FormData;
  // FormData: o navegador monta o Content-Type multipart com o boundary
  if (body !== undefined && !isForm) headers['Content-Type'] = 'application/json';
  if (method !== 'GET') {
    const token = await csrfToken();
    if (token) headers['X-XSRF-TOKEN'] = token;
  }

  let response: Response;
  try {
    response = await fetch(url, {
      method,
      headers,
      credentials: 'same-origin',
      body: body === undefined ? undefined : isForm ? body : JSON.stringify(body),
    });
  } catch {
    throw new ApiError({ status: 0, code: 'NETWORK_ERROR', detail: 'Sem conexão com o servidor. Tente de novo em instantes.' });
  }

  if (response.ok) {
    const text = response.status === 204 ? '' : await response.text();
    return (text ? JSON.parse(text) : undefined) as T;
  }

  let problem: Problem;
  try {
    problem = await response.json();
  } catch {
    // corpo que não é JSON: típico do proxy respondendo no lugar de uma API fora do ar
    problem = [500, 502, 503, 504].includes(response.status)
      ? { status: response.status, code: 'SERVER_UNAVAILABLE', detail: 'O servidor está indisponível no momento. Tente de novo em instantes.' }
      : { status: response.status, code: 'HTTP_' + response.status, detail: 'Erro inesperado. Tente de novo.' };
  }
  if (response.status === 401 && problem.code === 'UNAUTHENTICATED') {
    onUnauthenticated();
  }
  throw new ApiError(problem);
}

export const api = {
  get: <T>(url: string) => request<T>('GET', url),
  post: <T = void>(url: string, body?: unknown) => request<T>('POST', url, body),
  put: <T = void>(url: string, body?: unknown) => request<T>('PUT', url, body),
  delete: <T = void>(url: string) => request<T>('DELETE', url),
  /** PUT multipart com um arquivo no campo "file". */
  putFile: <T>(url: string, file: File) => {
    const form = new FormData();
    form.append('file', file);
    return request<T>('PUT', url, form);
  },
};

/** Mensagem amigável para qualquer erro. */
export function errorMessage(err: unknown): string {
  // erro de validação de um campo só: a mensagem do campo diz mais que "Há campos inválidos."
  if (err instanceof ApiError) return err.problem.errors?.length === 1 ? err.problem.errors[0].message : err.message;
  return 'Erro inesperado. Tente de novo.';
}
