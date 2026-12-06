# syntax=docker/dockerfile:1
# Imagem de produção do Parte Certa: o Spring Boot serve a API e o frontend na mesma origem.
#   docker build -t partecerta .
# Variáveis de ambiente obrigatórias: ver README ("Produção").

# ---- 1. frontend: build do Vite ----
FROM node:24-alpine AS frontend
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# ---- 2. backend: jar com o frontend dentro (classpath:/static) ----
FROM eclipse-temurin:21-jdk-alpine AS backend
WORKDIR /app
COPY backend/mvnw backend/pom.xml ./
COPY backend/.mvn .mvn
# baixa as dependências numa camada própria: só refaz quando o pom.xml muda
RUN ./mvnw --batch-mode --no-transfer-progress dependency:go-offline
COPY backend/src src
COPY --from=frontend /app/dist src/main/resources/static
# os testes rodam no CI (precisam de Docker para o Testcontainers); aqui só empacota
RUN ./mvnw --batch-mode --no-transfer-progress package -DskipTests \
    && java -Djarmode=tools -jar target/partecerta-*.jar extract --layers --launcher --destination target/extracted

# ---- 3. runtime: só o JRE, usuário sem privilégios ----
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S partecerta && adduser -S -G partecerta partecerta
WORKDIR /app
# camadas do mais estável para o mais volátil: dependências mudam pouco, o código muda a cada deploy
COPY --from=backend /app/target/extracted/dependencies/ ./
COPY --from=backend /app/target/extracted/spring-boot-loader/ ./
COPY --from=backend /app/target/extracted/snapshot-dependencies/ ./
COPY --from=backend /app/target/extracted/application/ ./
USER partecerta
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError" \
    TZ=America/Sao_Paulo
HEALTHCHECK --interval=30s --timeout=3s --start-period=60s --retries=3 \
    CMD wget -qO- http://localhost:8080/actuator/health/liveness >/dev/null || exit 1
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
