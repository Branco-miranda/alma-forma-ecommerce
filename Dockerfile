# Imagem de produção da loja (perfil "prod").
#   docker build -t alma-forma .
#   docker run --env-file producao.env -p 8080:8080 alma-forma
# As variáveis de ambiente estão no README (seção "Deploy"). Nenhum segredo entra na imagem.

# ===== Estágio 1: compila o jar =====
FROM eclipse-temurin:21.0.12.1_1-jdk-alpine AS construcao
WORKDIR /fonte

# Primeiro só o que define as dependências: enquanto o pom.xml não mudar, o Docker reaproveita esta camada
# e não baixa tudo de novo a cada build.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline

COPY src/ src/
# Os testes precisam de Docker (Testcontainers) e rodam fora daqui: ./mvnw test antes de publicar.
RUN ./mvnw -q -B package -DskipTests && cp target/loja-*.jar /aplicacao.jar

# ===== Estágio 2: só o necessário para rodar (JRE, sem compilador nem Maven) =====
FROM eclipse-temurin:21.0.12.1_1-jre-alpine

# Usuário sem privilégios: se a aplicação for invadida, o invasor não é root no contêiner.
RUN addgroup -S loja && adduser -S -G loja -H -h /app loja \
    && mkdir -p /app/dados/imagens && chown -R loja:loja /app
WORKDIR /app
COPY --from=construcao --chown=loja:loja /aplicacao.jar /app/loja.jar
USER loja

ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080

# A plataforma (ou o docker) reinicia o contêiner se /api/saude parar de responder.
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
    CMD wget -q -O /dev/null http://127.0.0.1:8080/api/saude || exit 1

ENTRYPOINT ["java", "-jar", "/app/loja.jar"]
