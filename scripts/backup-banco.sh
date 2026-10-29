#!/usr/bin/env bash
# Backup do PostgreSQL da loja: pg_dump em formato "custom" (comprimido, restaurável por tabela).
#
# Uso:  scripts/backup-banco.sh
#
# Conexão pelas variáveis padrão do PostgreSQL (PGHOST, PGPORT, PGUSER, PGPASSWORD, PGDATABASE). Sem elas,
# usa o banco local do docker compose, com DB_USUARIO, DB_SENHA e DB_NOME do .env.
#   BACKUP_PASTA   onde gravar (padrão: backups/, fora do git)
#   BACKUP_MANTER  quantos backups guardar; os mais antigos são apagados (padrão: 14)
#
# Usa o pg_dump instalado na máquina; sem ele, roda o do PostgreSQL 17 num contêiner Docker temporário.
# O arquivo tem todos os dados dos clientes: guarde-o em lugar seguro e com acesso restrito.
set -euo pipefail
cd "$(dirname "$0")/.."
source scripts/conexao-banco.sh

PASTA="${BACKUP_PASTA:-backups}"
MANTER="${BACKUP_MANTER:-14}"
mkdir -p "$PASTA"
chmod 700 "$PASTA" 2>/dev/null || true
ARQUIVO="$PASTA/loja-$(date +%Y%m%d-%H%M%S).dump"

echo "Backup de '$PGDATABASE' em $PGHOST:$PGPORT..."
# Grava num arquivo temporário e só renomeia no fim: um backup interrompido nunca parece completo.
postgres_cmd pg_dump --format=custom --no-owner --no-privileges > "$ARQUIVO.parcial"
mv "$ARQUIVO.parcial" "$ARQUIVO"

# Confere se o arquivo é um backup legível (lista o conteúdo sem restaurar nada).
TABELAS=$(postgres_cmd pg_restore --list < "$ARQUIVO" | grep -c " TABLE DATA " || true)
if [ "$TABELAS" -lt 1 ]; then
    echo "ERRO: o backup $ARQUIVO não tem dados de tabelas. Confira a conexão." >&2
    exit 1
fi
echo "Backup pronto: $ARQUIVO ($(du -h "$ARQUIVO" | cut -f1), $TABELAS tabelas com dados)."

# Rotação: mantém só os $MANTER mais recentes.
ls -1t "$PASTA"/loja-*.dump 2>/dev/null | tail -n +"$((MANTER + 1))" | while read -r antigo; do
    rm -f -- "$antigo"
    echo "Apagado backup antigo: $antigo"
done
