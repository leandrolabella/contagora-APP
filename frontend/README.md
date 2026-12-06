# Parte Certa: frontend

React 19 + TypeScript + Vite. Conversa com a API do Parte Certa (Spring Boot) em `/api/v1`.

## Rodar em desenvolvimento

1. Banco: `docker compose up -d db` (na pasta `backend`)
2. API: `mvnw spring-boot:run -Dspring-boot.run.profiles=dev` (na pasta `backend`; sobe na porta **8081**)
3. Frontend: `npm install` e `npm run dev` (nesta pasta; abre em **http://localhost:5174**)

O Vite repassa `/api` para a porta 8081, então para o navegador tudo é a mesma origem e o cookie de sessão e o
token CSRF funcionam como em produção.

## Estrutura

- `src/api`: cliente HTTP (sessão, CSRF, erros) e chamadas da API
- `src/auth`: sessão do usuário e proteção das rotas
- `src/pages`: telas (fatura, nova compra, compra, cartões, pessoas, conta, login, cadastro)
- `src/lib`: dinheiro, meses e a mesma regra de fatura do backend (só para pré-visualizar)
