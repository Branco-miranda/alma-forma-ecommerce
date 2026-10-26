# Alma Forma — loja de produtos impressos em 3D
- Loja virtual de produtos impressos em 3D, feitos por mim numa Bambu Lab A1 mini, sem AMS Lite por enquanto: uma cor por peça; produtos coloridos são montados com peças encaixadas.
- Stack: Java 21, Spring Boot, PostgreSQL com Flyway, front-end em HTML/CSS/JS puro servido pelo Spring (static/). Sem framework de front-end.
- Responda, comente e escreva mensagens ao usuário em português do Brasil.

## Regras
- Antes de qualquer tarefa, leia o código existente e siga os padrões já adotados.
- Nunca edite uma migração Flyway já criada; crie uma nova.
- Dinheiro sempre em BigDecimal / NUMERIC(12,2).
- Nenhum segredo no código: variáveis de ambiente, .env no .gitignore, .env.example atualizado.
- Rotas /api/** negadas por padrão; liberar explicitamente.
- A API pública nunca expõe custo, margem, observações internas nem estoque de itens sob encomenda.
- Todo código novo vem com testes (Testcontainers com PostgreSQL). Ao final de cada tarefa, rode os testes e mostre o resultado.
- Não avance além do escopo pedido. Se uma decisão não estiver clara, pergunte antes.
- Registre decisões importantes no README.

## Negócio
- Produtos EM_ESTOQUE ou SOB_ENCOMENDA; variantes de cor; estoque por variante.
- Custo = energia + material por cor + hora-máquina + mão de obra + embalagem + componentes + falhas.
- Preço sugerido = custo / (1 - margem - %taxas).
- Frete via Melhor Envio; pagamento via gateway (Pix e cartão); nunca guardar dados de cartão.
