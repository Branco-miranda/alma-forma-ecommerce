# Parte comum de backup-banco.sh e restaurar-banco.sh (não rode sozinho: é carregado por eles).
#
# Define PGHOST, PGPORT, PGUSER, PGPASSWORD e PGDATABASE (se ainda não vierem do ambiente, lê DB_USUARIO,
# DB_SENHA e DB_NOME do .env, para o banco local do docker compose) e a função postgres_cmd, que roda uma
# ferramenta do PostgreSQL (pg_dump, pg_restore, psql) instalada na máquina ou, sem ela, num contêiner.

ler_env() {
    # Só a linha da variável pedida: o .env não é executado (pode ter valores com espaços).
    grep -E "^$1=" .env 2>/dev/null | tail -n 1 | cut -d= -f2- | tr -d '\r' || true
}

export PGHOST="${PGHOST:-localhost}"
export PGPORT="${PGPORT:-5432}"
export PGUSER="${PGUSER:-$(ler_env DB_USUARIO)}"
export PGPASSWORD="${PGPASSWORD:-$(ler_env DB_SENHA)}"
export PGDATABASE="${PGDATABASE:-$(ler_env DB_NOME)}"
export PGDATABASE="${PGDATABASE:-loja}"

if [ -z "$PGUSER" ] || [ -z "$PGPASSWORD" ]; then
    echo "ERRO: defina PGUSER e PGPASSWORD (ou DB_USUARIO e DB_SENHA no .env)." >&2
    exit 1
fi

IMAGEM_POSTGRES="postgres:17-alpine"

# Roda "$@" (ex.: pg_dump --format=custom). Entrada e saída padrão passam direto (binário sem alteração).
postgres_cmd() {
    if command -v "$1" > /dev/null 2>&1 && [ -z "${USAR_DOCKER:-}" ]; then
        "$@"
        return
    fi
    # Dentro do contêiner, "localhost" é o próprio contêiner: o banco da máquina fica em host.docker.internal.
    local host="$PGHOST"
    if [ "$host" = "localhost" ] || [ "$host" = "127.0.0.1" ]; then
        host="host.docker.internal"
    fi
    MSYS_NO_PATHCONV=1 docker run --rm -i --add-host=host.docker.internal:host-gateway \
        -e PGHOST="$host" -e PGPORT -e PGUSER -e PGPASSWORD -e PGDATABASE \
        "$IMAGEM_POSTGRES" "$@"
}
