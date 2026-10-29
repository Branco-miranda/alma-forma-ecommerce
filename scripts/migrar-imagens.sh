#!/usr/bin/env bash
# Copia as imagens do disco local para o S3, uma vez, ao trocar de armazenamento (ver README, "Imagens").
#
# Uso:  scripts/migrar-imagens.sh
#
# Precisa das variáveis S3_* (no .env ou no ambiente) e da pasta de imagens antiga (IMAGENS_DIRETORIO,
# padrão ./dados/imagens). Lê do banco as chaves de todas as imagens (produtos e encomendas), copia o que ainda
# não está nos buckets e encerra. Pode rodar de novo: o que já foi copiado é pulado. O banco não muda.
# Sem servidor web: não atrapalha a loja rodando na mesma máquina.
set -euo pipefail
cd "$(dirname "$0")/.."

./mvnw -q spring-boot:run -Dspring-boot.run.arguments="--loja.imagens.tipo=s3 --loja.imagens.migrar-do-disco=true \
--spring.main.web-application-type=none --loja.pedidos.expiracao-automatica=false --loja.chat.limpeza-automatica=false"
