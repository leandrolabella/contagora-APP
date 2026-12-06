# Contagora

[![CI](https://github.com/leandrolabella/contagora-APP/actions/workflows/ci.yml/badge.svg)](https://github.com/leandrolabella/contagora-APP/actions/workflows/ci.yml)

Controle de compras feitas em cartões de crédito emprestados para a família.

Quando alguém pega o cartão emprestado, a compra é registrada com quem comprou, o valor e as parcelas.
Na hora da fatura, o Contagora mostra quanto cada pessoa deve em cada mês, já considerando o dia de
fechamento e de vencimento de cada cartão.

## Estrutura

| Pasta | O que é |
|---|---|
| [`backend/`](backend) | API em Java 21 + Spring Boot 4 (Spring Security com sessão, JPA, Flyway, PostgreSQL, OpenPDF) |
| [`frontend/`](frontend) | Interface em React 19 + TypeScript + Vite |

## Rodar localmente

Pré-requisitos: Java 21, Node 22+ e Docker.

```bash
# 1. banco (Postgres, porta 5434) e Mailpit (caixa de e-mail falsa: SMTP 1026, interface 8026)
cd backend
docker compose up -d

# 2. API (porta 8081)
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# 3. frontend (porta 5174), em outro terminal
cd frontend
npm install
npm run dev
```

Abra http://localhost:5174 e crie uma conta. Os e-mails do app (código da verificação em duas etapas,
link de "esqueci minha senha") não saem para a internet no dev: aparecem em http://localhost:8026.

Em produção, a API precisa também de `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`,
`MAIL_FROM` e `APP_URL` (endereço do frontend, usado nos links dos e-mails).

## Testes

```bash
cd backend && ./mvnw test        # usa Testcontainers: precisa do Docker rodando
cd frontend && npm run build     # typecheck + build
```

## Como as faturas são calculadas

- Uma fatura é identificada pelo mês de **vencimento** ("fatura de abril" = a que vence em abril).
- Compras feitas a partir do dia de fechamento vão para a fatura seguinte.
- Se o vencimento é depois do fechamento (fecha 5, vence 15), vence no mesmo mês; senão (fecha 28, vence 8), no mês seguinte.
- Dias que não existem no mês (31 em abril) viram o último dia do mês.
- Na divisão em parcelas, os centavos que sobram vão para a primeira.
