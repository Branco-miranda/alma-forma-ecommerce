#!/usr/bin/env bash
# Restaura um backup feito por backup-banco.sh.
#
# Uso:  scripts/restaurar-banco.sh backups/loja-AAAAMMDD-HHMMSS.dump [banco_destino]
#       scripts/restaurar-banco.sh backups/loja-AAAAMMDD-HHMMSS.dump --substituir
#
# Por segurança, o padrão é restaurar num banco NOVO (padrão: loja_restaurada), sem tocar no banco da loja:
# confira os dados lá e só depois decida. "--substituir" apaga e recria o banco da loja (PGDATABASE) a partir
# do backup: pare a aplicação antes e digite SUBSTITUIR para confirmar.
#
# Conexão como no backup (PGHOST, PGPORT, PGUSER, PGPASSWORD; sem elas, o .env do docker compose). O usuário
# precisa poder criar bancos (o do docker compose pode).
set -euo pipefail
cd "$(dirname "$0")/.."
source scripts/conexao-banco.sh

ARQUIVO="${1:-}"
if [ -z "$ARQUIVO" ] || [ ! -f "$ARQUIVO" ]; then
    echo "Uso: $0 backups/loja-AAAAMMDD-HHMMSS.dump [banco_destino | --substituir]" >&2
    exit 1
fi

BANCO_DA_LOJA="$PGDATABASE"
if [ "${2:-}" = "--substituir" ]; then
    DESTINO="$BANCO_DA_LOJA"
    echo "ATENÇÃO: isto APAGA o banco '$DESTINO' em $PGHOST:$PGPORT e o recria a partir de $ARQUIVO."
    echo "Pare a aplicação antes. Para continuar, digite SUBSTITUIR:"
    read -r CONFIRMACAO
    if [ "$CONFIRMACAO" != "SUBSTITUIR" ]; then
        echo "Cancelado. Nada foi alterado."
        exit 1
    fi
else
    DESTINO="${2:-loja_restaurada}"
fi

if [[ ! "$DESTINO" =~ ^[a-z_][a-z0-9_]*$ ]]; then
    echo "ERRO: nome de banco inválido: $DESTINO (use letras minúsculas, números e _)." >&2
    exit 1
fi

# Confere o arquivo antes de apagar qualquer coisa.
postgres_cmd pg_restore --list < "$ARQUIVO" > /dev/null

# Conecta no banco "postgres" para poder apagar e criar o destino.
PGDATABASE=postgres postgres_cmd psql -v ON_ERROR_STOP=1 -q \
    -c "SET client_min_messages TO warning;" \
    -c "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = '$DESTINO' AND pid <> pg_backend_pid();" \
    -c "DROP DATABASE IF EXISTS $DESTINO;" \
    -c "CREATE DATABASE $DESTINO;" > /dev/null

echo "Restaurando $ARQUIVO em '$DESTINO'..."
PGDATABASE="$DESTINO" postgres_cmd pg_restore --no-owner --no-privileges --exit-on-error --dbname="$DESTINO" < "$ARQUIVO"

echo "Restaurado. Conferência:"
PGDATABASE="$DESTINO" postgres_cmd psql -q -A -F ' = ' -t -c "
    SELECT 'versão das migrações', max(version::int)::text FROM flyway_schema_history WHERE success
    UNION ALL SELECT 'produtos', count(*)::text FROM produtos
    UNION ALL SELECT 'pedidos', count(*)::text FROM pedidos
    UNION ALL SELECT 'encomendas', count(*)::text FROM encomendas
    UNION ALL SELECT 'imagens de produtos', count(*)::text FROM imagens_produto;"
if [ "$DESTINO" != "$BANCO_DA_LOJA" ]; then
    echo "O banco da loja ('$BANCO_DA_LOJA') não foi alterado. Para apagar a cópia de conferência:"
    echo "  PGDATABASE=postgres psql -c 'DROP DATABASE $DESTINO;'"
fi
