# Parte Certa

[![CI](https://github.com/leandrolabella/partecerta-APP/actions/workflows/ci.yml/badge.svg)](https://github.com/leandrolabella/partecerta-APP/actions/workflows/ci.yml)

Controle de compras feitas em cartões de crédito emprestados para a família.

Quando alguém pega o cartão emprestado, a compra é registrada com quem comprou, o valor e as parcelas.
Na hora da fatura, o Parte Certa mostra quanto cada pessoa deve em cada mês, já considerando o dia de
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

## Produção

Uma imagem Docker só: o Spring Boot serve a API e o frontend no mesmo endereço, que é o que o cookie de sessão
e a proteção CSRF esperam. O [`Dockerfile`](Dockerfile) faz o build do frontend, coloca o resultado dentro do
jar e roda com um JRE, sem usuário root. A cada push na `main`, a CI testa e publica a imagem em
`ghcr.io/leandrolabella/partecerta` (tags `latest` e o hash do commit).

### No servidor (o mesmo do daterboxd)

`partecerta.com.br` roda no mesmo servidor do daterboxd, mas em projeto Compose próprio
([`docker-compose.prod.yml`](docker-compose.prod.yml)): app e Postgres só do Parte Certa, volume próprio, nada
publicado na internet. Como só um programa pode ocupar as portas 80/443, quem recebe o acesso é o **Caddy do
daterboxd**: ele cuida do HTTPS de `partecerta.com.br` e repassa pela rede Docker `edge`, onde o Parte Certa
responde como `partecerta-app:8080`. O bloco desse domínio fica no `deploy/Caddyfile` do daterboxd.

```
internet ──443──▶ Caddy (compose do daterboxd) ──┬── daterboxd.com.br ──▶ app do daterboxd
                                                 └── partecerta.com.br ──(rede edge)──▶ partecerta-app:8080 ──▶ Postgres do Parte Certa
```

**1. DNS.** Registro **A** de `partecerta.com.br` apontando para o mesmo IP estático do servidor do daterboxd.

**2. Rede `edge` e Caddy.** Uma vez por servidor: `docker network create edge`. O Caddy do daterboxd precisa
estar com a versão do `deploy/Caddyfile` e do `docker-compose.prod.yml` que já conhece o Parte Certa; se o
daterboxd já estava no ar antes disso, copie os dois arquivos novos para `~/daterboxd/` e rode lá
`docker compose -f docker-compose.prod.yml up -d` (só o Caddy é recriado).

**3. Arquivos do Parte Certa.** O servidor não precisa do código, só do compose e do `.env`:

```bash
# no servidor
mkdir -p ~/partecerta
# no seu computador, na pasta do projeto
scp -i LightsailDefaultKey.pem docker-compose.prod.yml .env.example ubuntu@SEU_IP:~/partecerta/
# de volta ao servidor
cd ~/partecerta && cp .env.example .env && nano .env && chmod 600 .env   # DB_PASSWORD, MAIL_*
```

**4. Acesso à imagem.** A imagem em `ghcr.io/leandrolabella/partecerta` nasce privada. Se o servidor já fez
`docker login ghcr.io` para o daterboxd com um token `read:packages`, o mesmo login serve para o Parte Certa.

**5. Subir e conferir.**

```bash
docker compose -f docker-compose.prod.yml pull
docker compose -f docker-compose.prod.yml up -d
curl https://partecerta.com.br/actuator/health     # {"status":"UP"}
```

As tabelas são criadas pelo Flyway na primeira subida. O banco fica no volume `partecerta-prod_partecerta_pgdata`.

**Atualizar** para a última versão publicada pela CI: o mesmo `pull` e `up -d`. **Voltar** para uma versão
anterior: `APP_IMAGE=ghcr.io/leandrolabella/partecerta:<hash do commit>` no `.env` e o mesmo comando.

**Memória.** Medido: app ~300 MB (teto de 768 MB) e Postgres ~60 MB. Junto com o daterboxd, 2 GB de RAM com
swap funciona mas fica justo nos picos; 4 GB dá folga.

### Variáveis de ambiente

| Variável | Para quê |
|---|---|
| `DOMAIN` | Domínio público: `partecerta.com.br` (vira o `APP_URL` dos links nos e-mails) |
| `DB_PASSWORD` | Senha do Postgres do Parte Certa |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | SMTP para os códigos de verificação e o "esqueci minha senha" (porta padrão 587, com STARTTLS obrigatório) |
| `MAIL_FROM` | Remetente, ex.: `Parte Certa <nao-responda@partecerta.com.br>` |
| `APP_IMAGE` | Opcional: fixa uma versão da imagem |
| `JAVA_MAX_HEAP`, `APP_MEM_LIMIT` | Opcionais: teto de memória do Java (padrão 384m) e do container (padrão 768m) |

Rodando a imagem fora do Compose, o app lê direto `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `MAIL_*`, `APP_URL`
e `PORT` (padrão 8080).

- O cookie de sessão é `Secure`: o app só funciona atrás de HTTPS (o Caddy cuida disso). Os cabeçalhos
  `X-Forwarded-*` do proxy são respeitados.
- `/actuator/health` responde `{"status":"UP"}` para health checks (`/actuator/health/liveness` e
  `/actuator/health/readiness` também existem). Nada além disso do Actuator fica exposto.

## Segurança

- **Login:** sessão em cookie `HttpOnly`, `Secure` e `SameSite=Lax`, guardada no Postgres. O id da sessão muda a
  cada login, e trocar ou redefinir a senha derruba as outras sessões.
- **Senhas:** guardadas com BCrypt. A verificação em duas etapas manda um código de 6 dígitos por e-mail, que
  vale 10 minutos e aceita até 5 tentativas.
- **CSRF:** toda escrita exige o header `X-XSRF-TOKEN` com o valor do cookie `XSRF-TOKEN`.
- **Limite de tentativas:** 10 por minuto, por IP, em cada rota de login, cadastro, código e senha. Acima disso,
  a resposta é 429 com `Retry-After`. A rota é comparada já decodificada, então `%6Cogin` conta como `login`.
- **Dados de outros usuários:** toda consulta filtra pelo dono, e o id de outro usuário dá 404.
- **Comprovantes:** o tipo é conferido pelos primeiros bytes do arquivo (só JPG, PNG, WebP ou PDF, até 5 MB) e
  devolvido com `nosniff`.
- **Cabeçalhos:**
  - CSP que só aceita arquivos do próprio domínio;
  - `X-Frame-Options: DENY`;
  - `Referrer-Policy`;
  - `Permissions-Policy`;
  - HSTS.
- **Visitantes sem login:** acessar a API sem login não cria sessão no banco.
- **Dependências:** o Dependabot abre um PR por semana com as atualizações de Maven, npm, Docker e GitHub Actions.
  O CI roda nesses PRs.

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
- Numa compra dividida entre pessoas, cada uma fica com uma parte igual; a sobra vai um centavo para cada,
  começando pelo dono do cartão e seguindo em rodízio de uma parcela para a outra.
