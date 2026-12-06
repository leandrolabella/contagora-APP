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

## Produção

Uma imagem Docker só: o Spring Boot serve a API e o frontend no mesmo endereço, que é o que o cookie de sessão
e a proteção CSRF esperam. O [`Dockerfile`](Dockerfile) faz o build do frontend, coloca o resultado dentro do
jar e roda com um JRE, sem usuário root. A cada push na `main`, a CI testa e publica a imagem em
`ghcr.io/leandrolabella/contagora` (tags `latest` e o hash do commit).

### No servidor (o mesmo do daterboxd)

`contagora.com.br` roda no mesmo servidor do daterboxd, mas em projeto Compose próprio
([`docker-compose.prod.yml`](docker-compose.prod.yml)): app e Postgres só do Contagora, volume próprio, nada
publicado na internet. Como só um programa pode ocupar as portas 80/443, quem recebe o acesso é o **Caddy do
daterboxd**: ele cuida do HTTPS de `contagora.com.br` e repassa pela rede Docker `edge`, onde o Contagora
responde como `contagora-app:8080`. O bloco desse domínio fica no `deploy/Caddyfile` do daterboxd.

```
internet ──443──▶ Caddy (compose do daterboxd) ──┬── daterboxd.com.br ──▶ app do daterboxd
                                                 └── contagora.com.br ──(rede edge)──▶ contagora-app:8080 ──▶ Postgres do Contagora
```

**1. DNS.** Registro **A** de `contagora.com.br` apontando para o mesmo IP estático do servidor do daterboxd.

**2. Rede `edge` e Caddy.** Uma vez por servidor: `docker network create edge`. O Caddy do daterboxd precisa
estar com a versão do `deploy/Caddyfile` e do `docker-compose.prod.yml` que já conhece o Contagora; se o
daterboxd já estava no ar antes disso, copie os dois arquivos novos para `~/daterboxd/` e rode lá
`docker compose -f docker-compose.prod.yml up -d` (só o Caddy é recriado).

**3. Arquivos do Contagora.** O servidor não precisa do código, só do compose e do `.env`:

```bash
# no servidor
mkdir -p ~/contagora
# no seu computador, na pasta do projeto
scp -i LightsailDefaultKey.pem docker-compose.prod.yml .env.example ubuntu@SEU_IP:~/contagora/
# de volta ao servidor
cd ~/contagora && cp .env.example .env && nano .env && chmod 600 .env   # DB_PASSWORD, MAIL_*
```

**4. Acesso à imagem.** A imagem em `ghcr.io/leandrolabella/contagora` nasce privada. Se o servidor já fez
`docker login ghcr.io` para o daterboxd com um token `read:packages`, o mesmo login serve para o Contagora.

**5. Subir e conferir.**

```bash
docker compose -f docker-compose.prod.yml pull
docker compose -f docker-compose.prod.yml up -d
curl https://contagora.com.br/actuator/health     # {"status":"UP"}
```

As tabelas são criadas pelo Flyway na primeira subida. O banco fica no volume `contagora-prod_contagora_pgdata`.

**Atualizar** para a última versão publicada pela CI: o mesmo `pull` e `up -d`. **Voltar** para uma versão
anterior: `APP_IMAGE=ghcr.io/leandrolabella/contagora:<hash do commit>` no `.env` e o mesmo comando.

**Memória.** Medido: app ~300 MB (teto de 768 MB) e Postgres ~60 MB. Junto com o daterboxd, 2 GB de RAM com
swap funciona mas fica justo nos picos; 4 GB dá folga.

### Variáveis de ambiente

| Variável | Para quê |
|---|---|
| `DOMAIN` | Domínio público: `contagora.com.br` (vira o `APP_URL` dos links nos e-mails) |
| `DB_PASSWORD` | Senha do Postgres do Contagora |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | SMTP para os códigos de verificação e o "esqueci minha senha" (porta padrão 587, com STARTTLS obrigatório) |
| `MAIL_FROM` | Remetente, ex.: `Contagora <nao-responda@contagora.com.br>` |
| `APP_IMAGE` | Opcional: fixa uma versão da imagem |
| `JAVA_MAX_HEAP`, `APP_MEM_LIMIT` | Opcionais: teto de memória do Java (padrão 384m) e do container (padrão 768m) |

Rodando a imagem fora do Compose, o app lê direto `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `MAIL_*`, `APP_URL`
e `PORT` (padrão 8080).

- O cookie de sessão é `Secure`: o app só funciona atrás de HTTPS (o Caddy cuida disso). Os cabeçalhos
  `X-Forwarded-*` do proxy são respeitados.
- `/actuator/health` responde `{"status":"UP"}` para health checks (`/actuator/health/liveness` e
  `/actuator/health/readiness` também existem). Nada além disso do Actuator fica exposto.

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
