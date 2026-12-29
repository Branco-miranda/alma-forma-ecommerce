# Alma Forma — loja de produtos impressos em 3D

Loja virtual da **Alma Forma**, com vitrine, checkout e painel administrativo, para produtos
impressos em 3D numa Bambu Lab A1 mini (sem AMS: uma cor por peça; produtos coloridos são montados
com peças encaixadas).

**Tecnologias:** Java 21, Spring Boot 4, Spring Security, Spring Data JPA, PostgreSQL, Flyway,
HTML/CSS/JavaScript puro, Testcontainers e Docker.

## O que o projeto faz

- **Vitrine:** catálogo com busca, variantes de cor, carrinho, checkout como convidado e
  acompanhamento do pedido por link.
- **Pedidos:** reserva de estoque, histórico de status e encomendas personalizadas com orçamento,
  aprovação do cliente e sinal.
- **Frete e pagamento:** cotação pelo Melhor Envio, com tabela de reserva se o serviço falhar, e Pix
  ou cartão pelo Mercado Pago (Checkout Pro). A loja nunca recebe dados de cartão.
- **Painel administrativo:** produtos, filamentos, fila de produção, pedidos, e custo e preço
  sugerido calculados por variante.
- **Marketplaces:** margem real por canal (site, Mercado Livre e Shopee) e exportação CSV para o
  Bling, ainda sem integração por API.
- **Atendimento:** chat na vitrine ligado a um
  [agente de IA](https://github.com/Branco-miranda/home-server-support-agent), outro projeto meu, que
  responde pela FAQ e, se precisar, pelo Claude.

## Destaques técnicos

- Rotas `/api/**` negadas por padrão; cada rota pública é liberada explicitamente.
- Dinheiro sempre em `BigDecimal` / `NUMERIC(12,2)`.
- Webhook de pagamento com assinatura HMAC-SHA256 conferida e processamento idempotente; o status é
  sempre consultado na API do gateway.
- Esquema do banco versionado com migrações Flyway.
- Testes de integração com PostgreSQL real (Testcontainers) e serviços externos simulados.
- Preparo para produção: bloqueio de tentativas de login, cabeçalhos de segurança, anonimização de
  dados (LGPD), Dockerfile e backup do banco.

**Situação:** em preparação para o lançamento; veja o
[checklist de pré-lançamento](#checklist-de-pré-lançamento).

## Histórico de etapas

- **Etapa 1:** projeto Spring Boot, PostgreSQL com Flyway, login do administrador.
- **Etapa 2:** produtos, imagens, rotas do admin e rotas públicas da vitrine.
- **Etapa 3:** peças, variantes de cor, filamentos, custo calculado, produção, fila e configurações.
- **Etapa 2B:** encomendas personalizadas (pedidos fora do catálogo ou com personalização que muda
  o preço), com orçamento, aprovação pelo cliente e acompanhamento por link.
- **Etapa 3A:** painel administrativo em HTML/CSS/JS puro (`/admin/`).
- **Etapa 3B:** vitrine pública em HTML/CSS/JS puro (raiz do site): inicial, produtos, produto,
  carrinho, encomenda personalizada e acompanhamento.
- **Etapa 4:** checkout como convidado, pedidos com reserva de estoque, status com histórico,
  acompanhamento por link, tela de pedidos no painel e funil de compra.
- **Etapa 5:** frete pelo Melhor Envio (começando no sandbox), com cache curto, tabela de reserva por
  região quando o serviço falha, frete grátis opcional e recálculo do frete ao criar o pedido.
  Etiquetas são emitidas à mão no painel do Melhor Envio; o pedido guarda o serviço, a caixa e o rastreio.
- **Etapa 6:** pagamento com Pix e cartão pelo Mercado Pago (Checkout Pro, começando em modo de
  testes), para pedidos e para o sinal das encomendas. Webhook com assinatura conferida e
  idempotente, status sempre consultado na API do Mercado Pago, valor divergente recusado,
  alertas no painel e reembolso registrado à mão. A loja nunca vê dados de cartão.
- **Etapa 7:** chat de atendimento na vitrine com o agente de IA (outro projeto, FAQ e depois Claude). O
  navegador fala só com a loja, que guarda o histórico, limita por conversa e por IP, repassa a pergunta ao
  agente com a chave e consulta a resposta. Posição estimada na fila e mensagens amigáveis para limite,
  fila cheia, agente fora do ar e erro.
- **Etapa 8:** preparo para produção:
  - segurança: bloqueio do login por e-mail e IP, troca de senha, cabeçalhos, CORS e limite de tamanho;
  - imagens em serviço compatível com S3, com script de migração;
  - Dockerfile com perfil `prod`, backup e restauração do banco;
  - páginas legais em rascunho e dados da empresa no rodapé;
  - anonimização dos dados de um cliente a pedido (LGPD);
  - revisão de segurança e checklist de pré-lançamento.
- **Etapa 9:** preparo para marketplaces, ainda **sem integrar as APIs** deles:
  - canais de venda (site, Mercado Livre, Shopee), cada um com comissão (%) e taxa fixa por unidade;
  - preço por canal digitado por produto e **margem real** de cada variante em cada canal;
  - exportação CSV no layout de importação de produtos do Bling e CSV de preços por canal;
  - estoque por SKU no painel (`GET /api/admin/estoque`), para conferir os canais.

## Pré-requisitos

- **JDK 21** (ex.: Eclipse Temurin). O Maven **não** precisa estar instalado: o projeto traz o
  Maven Wrapper (`mvnw` / `mvnw.cmd`), que baixa a versão certa do Maven na primeira execução.
- **Docker** (Docker Desktop no Windows/macOS), **aberto e rodando**. É usado para o PostgreSQL
  local **e para rodar os testes**. No Windows, o Docker Desktop precisa do WSL2.

## 1. Configurar as variáveis de ambiente

Linux/macOS/Git Bash:

```bash
cp .env.example .env
```

Windows (PowerShell):

```bash
Copy-Item .env.example .env
```

Edite o `.env` e troque as senhas. Esse arquivo é lido tanto pelo `docker compose` quanto pelo
Spring Boot, e está no `.gitignore` (nunca deve ser versionado).

| Variável                 | Para quê                                                          |
|--------------------------|-------------------------------------------------------------------|
| `LOJA_NOME`              | Nome da loja exibido na vitrine (padrão `Alma Forma`)             |
| `DB_NOME`                | Nome do banco criado pelo Docker                                  |
| `DB_USUARIO`             | Usuário do banco                                                  |
| `DB_SENHA`               | Senha do banco                                                    |
| `DB_URL`                 | URL JDBC usada pela aplicação                                     |
| `ADMIN_NOME`             | Nome do administrador inicial                                     |
| `ADMIN_EMAIL`            | E-mail (login) do administrador inicial                           |
| `ADMIN_SENHA`            | Senha do administrador inicial (mínimo 8 caracteres)              |
| `IMAGENS_DIRETORIO`      | Pasta onde as fotos dos produtos são gravadas (padrão `./dados/imagens`) |
| `IMAGENS_TAMANHO_MAXIMO` | Tamanho máximo de cada foto (padrão `5MB`)                        |
| `COOKIE_SEGURO`          | `true` em produção (HTTPS): cookie de sessão só trafega com HTTPS |
| `MELHOR_ENVIO_TOKEN`     | Token do Melhor Envio com a permissão `shipping-calculate` (ver *Frete* abaixo) |
| `MELHOR_ENVIO_SANDBOX`   | `true` (padrão) = ambiente de testes do Melhor Envio; `false` = produção |
| `MELHOR_ENVIO_CEP_ORIGEM`| CEP de onde as encomendas saem (8 números)                        |
| `MELHOR_ENVIO_CONTATO`   | E-mail técnico que o Melhor Envio exige no cabeçalho `User-Agent` |
| `MELHOR_ENVIO_SERVICOS`  | Opcional: IDs dos serviços aceitos, ex.: `1,2` (Correios PAC e SEDEX). Vazio = todos |
| `MERCADO_PAGO_ACCESS_TOKEN` | Access Token da aplicação no Mercado Pago (credenciais de teste para começar). Vazio = sem pagamento online |
| `MERCADO_PAGO_WEBHOOK_SECRET` | Assinatura secreta dos webhooks (*Suas integrações > Webhooks*). Vazio = toda notificação é recusada |
| `MERCADO_PAGO_TESTE`     | `true` (padrão) = credenciais de teste (página de testes do Checkout Pro); `false` = produção |
| `LOJA_URL_PUBLICA`       | Endereço público da loja (ex.: `https://almaforma.com.br`). Vira a URL de volta do cliente e, se for HTTPS, a URL do webhook (padrão `http://localhost:8080`) |
| `AGENTE_URL`             | Endereço do agente de atendimento, sem barra no fim (o túnel até ele, ex.: `https://agente.seudominio.com`). Vazio = o chat responde que o atendimento está indisponível |
| `AGENTE_KEY`             | A mesma `AGENTE_KEY` do `/etc/agente-ia.env` do servidor do agente (vai no cabeçalho `X-API-Key`) |
| `IMAGENS_ARMAZENAMENTO`  | `local` (pasta `IMAGENS_DIRETORIO`, padrão em desenvolvimento) ou `s3` (padrão no perfil `prod`) |
| `S3_ENDPOINT`            | API S3 do provedor (R2: `https://<conta>.r2.cloudflarestorage.com`; B2: `https://s3.<região>.backblazeb2.com`; AWS: vazio) |
| `S3_REGIAO`              | Região (`auto` no R2) |
| `S3_BUCKET_PUBLICO`      | Bucket das fotos de produtos (leitura pública liberada no provedor) |
| `S3_BUCKET_PRIVADO`      | Bucket das imagens enviadas por clientes (nunca público) |
| `S3_ACCESS_KEY` / `S3_SECRET_KEY` | Chave com permissão só nesses dois buckets |
| `S3_URL_PUBLICA`         | Endereço público do bucket das fotos (domínio próprio ou do provedor); entra na CSP |
| `S3_CAMINHO_NO_ENDERECO` | `true` para MinIO e compatíveis que exigem `endpoint/bucket/chave` (padrão `false`) |
| `SPRING_PROFILES_ACTIVE` | `prod` em produção (o Dockerfile já liga); vazio ou `dev` no computador |
| `FORWARDED_HEADERS`      | `framework` **só** atrás de proxy que sobrescreve o `X-Forwarded-For`; senão `none` (padrão) |

Em produção, não use `.env`: defina essas mesmas variáveis no servidor. Variáveis reais do
sistema têm prioridade sobre o `.env`.

## 2. Subir o banco

```bash
docker compose up -d
```

Para parar: `docker compose down` (os dados ficam no volume `dados-postgres`).
Para apagar tudo e recomeçar do zero: `docker compose down -v`.

## 3. Rodar o projeto

Linux/macOS/Git Bash:

```bash
./mvnw spring-boot:run
```

Windows (PowerShell, o terminal padrão do Windows):

```bash
.\mvnw.cmd spring-boot:run
```

> No PowerShell, programas da pasta atual precisam de `.\` na frente: só `mvnw.cmd` dá o erro
> *"O termo 'mvnw.cmd' não é reconhecido"*. E argumentos `-D...` vão **entre aspas**, senão o
> PowerShell os quebra no ponto.

A aplicação sobe em http://localhost:8080. Na primeira subida o Flyway cria as tabelas e, se a
tabela de administradores estiver vazia, o administrador inicial é criado com os dados do `.env`.
Teste rápido: http://localhost:8080/api/saude deve responder `{"status":"ok"}`.

### Dados de exemplo (perfil `dev`)

Para subir com 8 filamentos e 10 produtos de exemplo (em `RASCUNHO`, valores **fictícios**):

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Windows (PowerShell):

```bash
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

- Em estoque: suporte para celular/carregador, porta-cápsulas de café, medidor de ração com pata,
  bandeja organizadora vazada, organizador de mesa, vaso canelado pequeno.
- Sob encomenda: plaquinha/chaveiro de pet com nome, abajur canelado, pote de petiscos em osso,
  comedouro personalizado.

O seed (`DadosDeDesenvolvimento`) só roda se ainda não houver nenhum produto, então nunca duplica
nem sobrescreve dados. Ele usa os mesmos services da API (passa pelas mesmas validações) e
registra produção dos itens em estoque, o que também desconta filamento. **Nunca ative o perfil
`dev` em produção.**

## 4. Rodar os testes

**O Docker precisa estar rodando.** Os testes usam o [Testcontainers](https://testcontainers.com/),
que sobe automaticamente um PostgreSQL 17 descartável num contêiner (a mesma versão do
`docker-compose.yml`) e o apaga ao final. Assim os testes rodam no mesmo banco da produção,
com as mesmas migrações. Não é preciso rodar o `docker compose up` antes: o contêiner de teste
é separado do banco de desenvolvimento, e nenhum dado seu é tocado.

```bash
./mvnw test
```

(no Windows/PowerShell: `.\mvnw.cmd test`). A primeira execução demora mais, porque baixa a imagem do PostgreSQL.
Sem Docker, os testes de integração falham com `Could not find a valid Docker environment`.
Antes de cada teste, o banco é limpo e as configurações voltam aos valores da migração.

## Painel administrativo

Com a aplicação rodando, abra **http://localhost:8080/admin/** e entre com `ADMIN_EMAIL` e
`ADMIN_SENHA` do `.env`.

A raiz do site (**http://localhost:8080**) é a vitrine; o painel fica sempre em `/admin/`.

| Tela | O que faz |
|------|-----------|
| **Início** | Pagamentos que pedem atenção (pago com o pedido cancelado, em duplicidade, valor divergente ou contestação), pedidos aguardando pagamento, filamentos abaixo do mínimo, itens na fila e tempo total, encomendas novas e encomendas aguardando o cliente (aprovação ou sinal). |
| **Pedidos** | Funil de compra dos últimos 30 dias e lista com filtro por status, busca (nome ou e-mail do cliente) e paginação. O detalhe mostra itens (com o que está reservado), endereço com botão *Copiar endereço*, frete escolhido (serviço, origem e caixa com peso e medidas, para emitir a etiqueta), **pagamentos** (cada tentativa no Mercado Pago com status, ID do pagamento, alerta e *Registrar reembolso*), ajuste do frete (só antes do pagamento), botões de status (só os permitidos), cliente com link do WhatsApp, rastreio e histórico. |
| **Produtos** | Lista com busca (nome, slug ou SKU), filtro por status e paginação, e os botões **CSV para o Bling** e **Preços por canal** (ver *Marketplaces e Bling*). O formulário tem as abas **Dados**, **Peças**, **Variantes**, **Custo**, **Canais**, **Imagens** e **Origem do modelo**. Em Dados e em Custo, o custo de cada variante e a **margem do preço digitado** mudam enquanto você digita. Em Canais ficam o preço no Mercado Livre e na Shopee e a **margem real** de cada variante em cada canal. |
| **Filamentos** | Cadastro, estoque em gramas e **estoque mínimo** (padrão 250 g). |
| **Produção** | Registrar peças prontas (mostra o filamento gasto ou o que falta) e a fila, com ordem ajustada pelos botões ↑ ↓. |
| **Encomendas** | Lista com filtro por status. O detalhe mostra imagens, estimativa de custo, orçamento com link para o cliente, pagamentos do sinal (como nos pedidos), mudanças de status (só as permitidas), histórico e notas internas. |
| **Configurações** | Parâmetros do custo, volume da impressora, % de sinal, preparo da pronta entrega, prazo para pagar, parcelas máximas no cartão, frete grátis, tabela de frete de reserva por região, **canais de venda** (comissão e taxa fixa de cada canal e estoque enviado aos canais para itens sob encomenda) e nome da loja (só leitura, vem de `LOJA_NOME`). |

**Como foi feito:**

- **Base visual:** [Tabler](https://tabler.io) **1.6.1**, licença **MIT**. Os arquivos estão
  copiados em `static/admin/vendor/tabler-1.6.1/` (com o `LICENSE.txt`), sem CDN. Escolhi a 1.6.1
  e não a 1.7.1, publicada três dias antes, para não colocar no projeto um pacote recém-publicado.
  A integridade foi conferida pelo hash do registro npm.
- **Organização:** inspirada em painéis de loja como o da Shopify (menu lateral claro, busca no
  topo, listas e cartões), com visual, ícones e código próprios.
- **JavaScript puro em módulos** (`static/admin/js/`):
  - `api.js`: chamadas com cookie e token CSRF;
  - `dom.js`: monta a interface;
  - `formulario.js`: validação e erros por campo;
  - `layout.js`: menu e topo;
  - `paginas/`: uma por tela.
- **Nunca `innerHTML`:** todo texto da API entra como `textContent`, e links passam por
  `urlSegura` (só `http(s)` ou caminhos do próprio site).
- **Content-Security-Policy:** o servidor só deixa rodar scripts e estilos do próprio site. Por
  isso não há scripts nem estilos inline nos HTML.
- **Sessão:** qualquer 401 leva ao login e, depois de entrar, de volta à mesma página. Um 403 num
  POST/PUT/DELETE (token CSRF velho) busca um token novo e tenta uma vez.
- **Validação nos dois lados:** atributos HTML (`required`, `min`, `maxlength`…) com mensagens
  do navegador em português, e os erros por campo do back-end aparecem embaixo de cada campo.

## Roteiro manual de verificação do painel

Use o perfil `dev` para ter dados de exemplo (`.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"`).
Faça no computador e repita os passos 2, 5 e 11 com o navegador em modo celular (F12 → ícone de
celular, ou o próprio celular na mesma rede).

1. **Login:** abra `/admin/`. Deve ir para o login. Uma senha errada mostra *"E-mail ou senha
   inválidos."*. A senha certa leva ao Início.
2. **Início:** os 4 números aparecem. O *PLA Rosa* aparece abaixo do mínimo (o seed o deixa com
   pouco estoque de propósito).
3. **Busca:** digite `vaso` na busca do topo e aperte Enter. A lista de Produtos mostra só o vaso.
   Busque também por um SKU, ex.: `CAPS-PT`.
4. **Produto, aba Dados:** abra um produto e mude o preço para um valor baixo (ex.: 5). A margem
   fica **vermelha e negativa** na hora. Volte o preço e clique em *Salvar dados*.
5. **Abas:** passe por Peças, Variantes, Custo, Imagens e Origem. Adicione uma peça com largura
   **200 mm**. Deve aparecer o aviso de peça maior que a impressora, sem bloquear.
6. **Validação:** em *Adicionar peça*, clique em salvar com o formulário vazio. Os campos ficam
   vermelhos com a mensagem embaixo.
7. **Imagens:** envie um JPG ou PNG (vira a principal); tente um arquivo `.gif` (recusado).
   Use *Principal*, ◀ ▶ e *Remover*.
8. **Publicar:** num produto sem variantes, *Publicar* mostra o erro *"Cadastre ao menos uma
   variante…"*. Num produto com variante, publica.
9. **Filamentos:** edite o mínimo de um filamento para mais do que o estoque. Aparece a etiqueta
   *abaixo do mínimo*, e o filamento entra na lista do Início.
10. **Produção:** registre 50 unidades de *Plaquinha – Rosa e branco*. Deve aparecer *"Filamento
    insuficiente. Nada foi alterado."*. Registre 1 de outra variante: aparece o consumo de filamento.
11. **Fila:** adicione dois itens e use ↑ ↓. A ordem fica salva ao recarregar a página.
12. **Encomenda:** crie uma pelo formulário público (ou pela API) e abra-a em Encomendas:
    1. *Calcular e salvar estimativa* mostra custo e preço sugerido;
    2. *Enviar orçamento* passa para **Orçada**;
    3. copie o link do cliente;
    4. *Registrar aprovação do cliente* → *Aguardar sinal* → *Marcar sinal como pago*: passa para
       **Na fila** e aparece em Produção;
    5. adicione uma nota interna.
13. **Configurações:** ponha margem 90%. O texto do divisor mostra *"inválido"*, e salvar mostra o
    erro no campo. Volte o valor e salve.
14. **Sessão expirada:** com uma tela aberta, clique em *Sair* em outra aba e tente salvar algo na
    primeira. Ela vai para o login e, depois de entrar, volta para a mesma página.
15. **Segurança:** em qualquer tela, F12 → Console. Não deve haver erros de CSP nem de script
    (os 401 da primeira visita ao login são esperados).

## Vitrine (loja pública)

Com a aplicação rodando, abra **http://localhost:8080**. Para ter produtos aparecendo, publique-os
no painel (os do perfil `dev` começam em rascunho).

| Página | O que faz |
|--------|-----------|
| `/` (inicial) | Faixa de avisos, banner com chamadas ("Ver catálogo", "Personalize sua peça") e selos de confiança, novidades e chamada para encomenda |
| `/produtos.html` | Catálogo com **busca por nome** e paginação. Cada card mostra foto, nome, preço, disponibilidade e cores |
| `/produto.html?slug=…` | Galeria, **escolha da cor** (cores esgotadas ficam desabilitadas), preço, disponibilidade (**"Pronta entrega"** ou **"Sob encomenda · produzido em até N dias"**), quantidade e botão **Comprar**. Tem também o aviso sobre as linhas da impressão 3D e o link "Pedir encomenda personalizada" |
| `/carrinho.html` | Itens com preço e disponibilidade **conferidos pelo servidor**, + e −, remover, total e botão **Finalizar compra** (desabilitado se algum item estiver indisponível) |
| `/checkout.html` | Compra como convidado: nome, e-mail, WhatsApp e endereço. O **CEP preenche cidade e estado** (e rua e bairro, se vazios) pela consulta do servidor e **traz as opções de frete** (serviço, preço e data de chegada; a mais barata já vem marcada). Os campos são validados enquanto você digita. O resumo mostra frete, total e a **data estimada de entrega** (produção + frete, em dias úteis). O cliente escolhe **Pix ou cartão** |
| `/pedido.html?token=…` | Acompanhamento do pedido: situação, prazo para pagar, botões **Pagar com Pix** / **Pagar com cartão** (levam à página do Mercado Pago) e *Já paguei: atualizar*, código de rastreio, itens, valores, cidade de destino e histórico. Ao voltar do Mercado Pago, confere o pagamento sozinha. Sem token, pede o link ou o código |
| `/encomenda.html` | Formulário de encomenda personalizada, com até 3 imagens e campo isca. Vindo de um produto (`?produto=slug`), já leva o produto como base |
| `/acompanhar.html?token=…` | Situação, orçamento, botões **Aprovar** e **Recusar**, **pagar o sinal** (Pix ou cartão) depois de aprovar, e histórico. Sem token, pede o link ou o código |

**Como foi feito:**

- **Visual:** limpo, tons neutros e terrosos (areia, marrom e terracota) e fonte do sistema (sem
  baixar fontes). Uma **única cor de destaque** (terracota escura `#9a3f22`) aparece **só no botão
  Comprar**, com texto branco: contraste de **6,8:1** (o mínimo exigido é 4,5:1). Todos os outros
  botões são neutros. O CSS é próprio (`static/css/loja.css`), sem framework, e começa pelo celular.
- **Carrinho:** fica no navegador (`localStorage`) e guarda **só o SKU e a quantidade**. Preço,
  nome, disponibilidade e total vêm sempre de `POST /api/carrinho/conferir`, então alterar o
  carrinho no navegador não muda nada. O estoque exato nunca aparece: acima do que existe pronto,
  o aviso é só *"Não temos essa quantidade a pronta entrega"*. Se o navegador bloquear o
  `localStorage` (janela anônima, por exemplo), o carrinho funciona enquanto a página está aberta.
- **Imagens:** sem foto, aparece o placeholder `static/img/placeholder-produto.svg`. As imagens
  usam carregamento lento (`loading="lazy"`), menos a primeira de cada página, e têm largura e
  altura definidas, para a página não "pular" enquanto carregam.
- **Acessibilidade básica:**
  - link "Pular para o conteúdo";
  - HTML semântico (`header`, `nav`, `main`, `footer`, `article`, `fieldset`/`legend` nas cores);
  - um `h1` por página;
  - rótulos em todos os campos e `alt` em todas as imagens;
  - foco visível;
  - avisos de "adicionado" e de erro anunciados a leitores de tela;
  - o foco do teclado volta ao mesmo botão quando o carrinho é atualizado;
  - áreas de toque de 44 px.
- **Metadados:** cada página tem `title` e `meta description`. O nome da loja vem de
  `GET /api/loja`, e a página do produto troca título e descrição pelos do produto.
  Carrinho, checkout e as páginas de acompanhamento estão marcados como `noindex`.
- **Token do acompanhamento:** as páginas de acompanhamento (encomenda e pedido) usam
  `referrer: no-referrer`, para o token da URL não ser enviado a outros sites.
- **Botão de destaque:** a cor terracota vale para os botões principais de compra (**Comprar**,
  **Finalizar compra** e **Finalizar pedido**).
- **Segurança:** a mesma CSP do painel vale aqui (só scripts e estilos do próprio site), sem
  `innerHTML` em nenhum lugar, e os links passam por `urlSegura`.

> ⚠️ **Textos provisórios para você revisar antes de abrir a loja:** faixa de avisos, banner,
> selos, perguntas frequentes e "Envio e cuidados" (em `static/js/loja/layout.js` e
> `paginas/inicio.js`). Evitei promessas que o sistema ainda não cumpre: não há "frete para todo o
> Brasil" nem "biodegradável", nem links de redes sociais (falta o endereço delas).

## Roteiro manual de verificação da vitrine

Publique alguns produtos no painel antes (pelo menos um em estoque com peças prontas, um com uma
cor esgotada e um sob encomenda). Faça no celular (ou com F12 → modo celular) e no computador.

1. **Inicial:** banner, selos e novidades aparecem. Sem produtos publicados, aparece *"Os
   primeiros produtos chegam em breve"*.
2. **Busca:** digite parte do nome de um produto na busca do topo. Só os publicados aparecem.
3. **Produto em estoque:** a cor esgotada aparece riscada e não pode ser escolhida. Escolha outra,
   quantidade 2, **Comprar**. Aparece *"Adicionado ao carrinho"*, e o contador do topo muda.
4. **Produto sob encomenda:** aparece *"Sob encomenda · produzido em até N dias"*, e todas as cores
   podem ser escolhidas.
5. **Carrinho:** os preços batem com os do painel. Aumente a quantidade de um item em estoque além
   do que há pronto: aparece o aviso, e o item sai do total. Teste + e − só com o teclado (Tab e
   Enter): o foco continua no botão.
6. **Preço adulterado:** F12 → Application → Local Storage → mude a quantidade ou coloque um
   `precoUnitario` qualquer em `almaforma.carrinho.v1` e recarregue. O preço continua o do servidor.
7. **Encomenda:** abra "Pedir encomenda personalizada" num produto. A página mostra o produto como
   base. Envie vazio (os campos ficam marcados), depois preencha e envie. Guarde o link.
8. **Acompanhamento:** abra o link e veja *"Recebida"*. No painel, orce a encomenda. Recarregue:
   aparecem o orçamento e os botões. Aprove e confira que a situação muda.
9. **Teclado e celular:** navegue só com Tab. O primeiro Tab mostra *"Pular para o conteúdo"*.
   Nenhuma página deve rolar para os lados no celular.
10. **Console (F12):** sem erros de script nem de CSP.

## Roteiro manual de verificação dos pedidos

Publique pelo menos um produto **em estoque** com peças prontas e um **sob encomenda**.

1. **Checkout:** coloque os dois no carrinho e clique em *Finalizar compra*. Digite um e-mail
   incompleto (ex.: `maria@`) e passe para o próximo campo: o erro aparece na hora.
2. **CEP:** digite `01001000`. O campo vira `01001-000` e cidade, estado, rua e bairro são
   preenchidos. Sem internet, aparece o aviso para preencher à mão, e o pedido continua possível.
3. **Prazo:** o resumo mostra frete, total e *"Entrega estimada até …"*, com a conta em dias úteis
   (o maior prazo de produção dos itens + o prazo do frete).
4. **Pedido:** finalize. O carrinho esvazia e abre a página do pedido com *"Aguardando pagamento"*,
   o horário-limite da reserva e os botões de pagar. Guarde o link (o pagamento está no roteiro
   seguinte).
5. **Painel → Pedidos:** o pedido aparece; o funil mostra as etapas contadas. No Início, o cartão
   *Pedidos aguardando pagamento* mostra o pedido.
6. **Detalhe:** o item em estoque aparece com *"1 reservada(s)"*. Ajuste o frete: total e data
   mudam. *Marcar como pago* (pagamento recebido fora do Mercado Pago): o item sob encomenda entra
   na fila (em Produção, com *ver pedido*).
7. **Rastreio:** informe um código. Recarregue a página do cliente: o código aparece lá.
8. **Cancelar:** faça outro pedido de um item em estoque, veja o estoque baixar no produto e
   cancele o pedido no painel: o estoque volta.
9. **Expiração:** em Configurações, ponha *Prazo para pagar* em 5 minutos, faça um pedido e espere
   ~6 minutos: ele vira *Cancelado* sozinho e a reserva volta ao estoque.
10. **Sem estoque:** com duas abas, tente comprar a última unidade nas duas. A segunda recebe
    *"Não temos peças prontas suficientes…"* e o resumo é atualizado.
11. **Celular e console:** checkout e pedido sem rolagem para os lados; sem erros de CSP.

## Roteiro manual de verificação do frete

Configure o token do **sandbox** no `.env` (ver *Frete*) e preencha peso e medidas da embalagem dos
produtos publicados (o perfil `dev` já cria valores fictícios).

1. **Cotação:** no checkout, digite um CEP. Aparecem as opções (Correios/Jadlog do sandbox) com
   preço e data; a mais barata vem marcada. Troque a opção: frete, total e data mudam no resumo.
2. **Pedido:** finalize. No painel, o pedido mostra o serviço escolhido, *cotado no Melhor Envio* e
   a caixa (peso e medidas). Use esses dados para emitir a etiqueta no painel do Melhor Envio e
   informe o rastreio.
3. **Reserva:** ponha um token inválido em `MELHOR_ENVIO_TOKEN` e reinicie. O checkout mostra
   *"Entrega padrão"* com o valor da região e o aviso; o pedido sai com *tabela de reserva*.
4. **Frete grátis:** em Configurações, ligue com um valor baixo. A opção mais barata aparece como
   *Grátis*; as outras continuam com preço.
5. **Sem peso:** apague o peso de um produto. No checkout aparece *"Não conseguimos calcular o
   frete de …"* e o produto mostra o aviso no painel.

## Frete (Melhor Envio)

**Configurar (comece no sandbox):**

1. Crie uma conta em https://sandbox.melhorenvio.com.br (cadastro simplificado, saldo fictício).
2. No painel do sandbox, vá em **Gerenciar → Tokens**, crie um token com a permissão
   `shipping-calculate` e coloque-o em `MELHOR_ENVIO_TOKEN` no `.env`.
3. Preencha `MELHOR_ENVIO_CEP_ORIGEM` e `MELHOR_ENVIO_CONTATO` e reinicie. O log mostra
   *"Frete: Melhor Envio no ambiente SANDBOX."*.
4. Para produção: gere um token na conta real (o do sandbox **não** vale lá) e use
   `MELHOR_ENVIO_SANDBOX=false`. No sandbox só aparecem Correios e Jadlog simulados.

Sem token ou sem CEP de origem, o checkout funciona só com a tabela de reserva (o log avisa).

**Cadastro do produto:** na aba *Dados*, preencha **peso (g) e medidas (cm) do produto já
embalado**. Sem esses dados, a cotação e o pedido desse produto são recusados com a mensagem
*"Não conseguimos calcular o frete de …"* (um frete chutado poderia sair muito abaixo do real), e o
produto mostra um aviso no painel.

**Como a cotação funciona** (`POST /api/frete/cotar`):

1. Peso, medidas e preço saem do banco (o navegador manda só CEP, SKU e quantidade).
2. **Regra da caixa** (vários itens): cada embalagem é deitada sobre a maior face (a menor medida
   vira a altura) e as unidades são **empilhadas**. Peso = soma dos pesos; comprimento = o maior;
   largura = a maior; altura = soma das alturas. No fim a maior medida vira o comprimento. É
   conservadora: a caixa real costuma ser menor.
3. O valor dos produtos vai como **valor declarado** (seguro), como você escolheu.
4. Vai uma única caixa ao Melhor Envio. Serviços que não atendem o trecho são descartados. Vale o
   `custom_price` / `custom_delivery_time`, que já incluem taxas e dias extras da sua conta.
5. **Prazo mostrado** = maior prazo de produção dos itens (sob encomenda: prazo do produto; pronta
   entrega: o *preparo da pronta entrega*) + prazo do frete, em dias úteis.
6. **Cache** de 10 minutos por CEP + pacote (peso, medidas e valor, que mudam o preço). Só respostas
   de sucesso entram no cache.
7. **Falhou?** Tempo limite de 2 s para conectar e 4 s para responder. Se o Melhor Envio cair,
   demorar, recusar o token ou não atender o CEP, aparece **"Entrega padrão"** com o valor e o prazo
   da **tabela de reserva** da região do CEP, e o aviso *"Não conseguimos consultar as
   transportadoras agora…"*. A região sai das faixas de CEP dos Correios, sem consultar nada.
8. **Frete grátis** (desligado por padrão, em Configurações): a partir do valor de produtos
   configurado, **só a opção mais barata** sai por R$ 0,00; as mais rápidas continuam com preço.

**No pedido:** o checkout manda só o **código** da opção (`freteOpcao`, ex.: `me-1`). O servidor
cota de novo (normalmente sai do cache) e usa o valor e o prazo que ele calcula. Se a opção não
existir mais (ex.: o Melhor Envio caiu entre a cotação e o pedido, e a cotação não está no cache),
a resposta é 409: o checkout cota de novo e o cliente escolhe outra, que pode ser a de reserva.

**Etiqueta:** emitida à mão no painel do Melhor Envio. O detalhe do pedido no painel mostra o
serviço escolhido e a caixa usada no cálculo (peso e medidas); depois, informe o rastreio.

## Pagamento (Mercado Pago)

**Fluxo escolhido: Checkout Pro** (página de pagamento hospedada pelo Mercado Pago). O cliente
escolhe Pix ou cartão na loja, clica em *Pagar* e paga na página do Mercado Pago, que já vem só com
o método escolhido. **Nenhum dado de cartão passa pela loja**, a loja não pede CPF e a CSP do site
não muda. A loja guarda só os IDs do Mercado Pago, o status e o valor de cada cobrança.

**Configurar (comece em modo de testes):**

1. Em https://www.mercadopago.com.br/developers, crie uma aplicação (*Suas integrações → Criar
   aplicação*, produto *Checkout Pro*).
2. Em *Credenciais de teste*, copie o **Access Token** para `MERCADO_PAGO_ACCESS_TOKEN` e deixe
   `MERCADO_PAGO_TESTE=true`.
3. Em *Webhooks → Configurar notificações*, informe `https://SEU-ENDERECO/api/pagamentos/webhook`,
   marque o evento **Pagamentos** e salve. Copie a **assinatura secreta** para
   `MERCADO_PAGO_WEBHOOK_SECRET`.
4. Defina `LOJA_URL_PUBLICA` (o endereço público da loja) e reinicie. O log mostra
   *"Pagamento: Mercado Pago em modo TESTE."*.
5. Para produção: use as **credenciais de produção** e `MERCADO_PAGO_TESTE=false`.

Sem Access Token, o checkout continua funcionando: o pedido é criado e o pagamento é combinado à
mão (como na etapa 4). O log avisa.

> **Testando no computador (localhost):** o Mercado Pago não manda notificações para `localhost` e
> só aceita URL de notificação em HTTPS. Mesmo assim o pagamento é confirmado: quando o cliente volta
> do Mercado Pago (ou clica em *Já paguei: atualizar*), a loja **consulta o pagamento na API do
> Mercado Pago**. Para testar o webhook de verdade, use um túnel HTTPS (ex.: ngrok) e configure a URL
> dele no painel do Mercado Pago. Pela documentação, pagamentos feitos com credenciais de teste
> **não mandam** a notificação configurada na preferência, só a do painel.

**Como funciona:**

1. **Criar o pedido** grava o pedido e a reserva e, logo depois (fora da transação), abre a página
   de pagamento no Mercado Pago (`POST /checkout/preferences`). Se o Mercado Pago falhar, o pedido
   continua criado e o cliente tenta de novo pelo botão da página do pedido.
2. **Página de pagamento:** um item com o total do pedido, nossa `external_reference` (aleatória, não
   revela o ID do pedido), e-mail do cliente pré-preenchido, URL de volta para a página do pedido e,
   se a URL pública for HTTPS, URL de notificação e volta automática.
   - **Pix:** cartões, boleto e lotérica ficam de fora.
   - **Cartão:** Pix, boleto e lotérica ficam de fora; parcelas até o máximo das Configurações
     (padrão 1, à vista).
   - **Validade:** a página vence junto com a reserva do pedido. O código Pix vale pelo menos 31
     minutos, porque o Pix exige no mínimo 30.
   - **Repetição:** clicar de novo reaproveita a mesma página. Trocar de método cancela a página
     anterior e a encerra no Mercado Pago, para só uma poder ser paga.
3. **Webhook** (`POST /api/pagamentos/webhook`, sem login e sem CSRF):
   - **Assinatura:** confere o cabeçalho `x-signature`, um HMAC-SHA256 de
     `id:[data.id];request-id:[x-request-id];ts:[ts];` com a assinatura secreta. Inválida → **401**,
     sem consultar nada.
   - **Consulta:** válida → consulta `GET /v1/payments/{id}` na API do Mercado Pago e **só confia
     nessa resposta**. O aviso só diz qual pagamento olhar.
   - **Falha da API:** se a API não responder → **503**, e o Mercado Pago reenvia mais tarde.
4. **Idempotente:** cobrança e pedido são travados no banco. O mesmo status aplicado de novo não muda
   nada. Os efeitos (pedido **PAGO**, item sob encomenda na fila, funil) só acontecem na primeira vez
   que a cobrança vira aprovada. Um aviso atrasado (ex.: cartão recusado antes da aprovação) não
   desfaz a aprovação.
5. **Valor conferido:** aprovado com valor (ou moeda) diferente do cobrado, ou do total atual do
   pedido, vira **DIVERGENTE**. Nada é liberado e o painel alerta.
6. **Recusado ou expirado:** o pedido continua *Aguardando pagamento*, o cliente pode tentar de novo
   e a reserva expira normalmente no prazo das Configurações.
7. **Pago depois do cancelamento** (ex.: Pix pago após o prazo): a cobrança fica aprovada, o pedido
   continua cancelado e o painel alerta para reembolsar. O mesmo vale para pagamento em duplicidade.
8. **Volta do cliente:** a página do pedido lê o `payment_id` que o Mercado Pago põe na URL e pede ao
   servidor para conferir (`POST /api/pedidos/{token}/pagamento/conferir`). O servidor consulta a API
   e só aplica se o pagamento for de uma cobrança daquele pedido. Os parâmetros saem da barra de
   endereço.
9. **Sinal das encomendas:** mesmo mecanismo. Ao aprovar o orçamento, a encomenda passa sozinha para
   *Aguardando sinal* e o link do cliente mostra os botões de pagar o valor do sinal (página válida
   por 24 h). Pago → `SINAL_PAGO` → fila de produção.
10. **Reembolso:** feito no painel do Mercado Pago; no painel da loja, *Registrar reembolso* na
    cobrança guarda valor, motivo, quem e quando. Não muda o status do pedido: cancele à parte, se
    for o caso.
11. **Logs:** só IDs (cobrança, pedido, pagamento) e status. Nunca nome, e-mail ou o corpo das
    respostas do Mercado Pago, que trazem dados do pagador.

**Status da cobrança:** `PENDENTE`, `EM_ANALISE`, `APROVADA`, `RECUSADA`, `EXPIRADA`, `CANCELADA`,
`DIVERGENTE`, `REEMBOLSADA` e `CONTESTADA` (chargeback ou mediação).

## Roteiro manual de verificação do pagamento

Com as credenciais **de teste** configuradas (ver acima) e um produto publicado:

1. **Pix:** finalize um pedido escolhendo Pix e clique em *Pagar com Pix*. A página do Mercado Pago
   mostra só Pix (sem boleto nem cartão). Volte para a loja: a página do pedido mostra *"Você abriu o
   pagamento por Pix…"*.
2. **Cartão aprovado:** no mesmo pedido, clique em *Pagar com cartão*. Pague com um
   [cartão de teste](https://www.mercadopago.com.br/developers/pt/docs/checkout-pro/additional-content/test-cards)
   com o titular **APRO** (CPF 12345678909), numa janela anônima. Ao voltar, o pedido aparece
   *Pagamento confirmado*. No painel, a cobrança fica *Aprovada* e o item sob encomenda vai para a fila.
3. **Cartão recusado:** em outro pedido, use o titular **OTHE**. O pedido continua *Aguardando
   pagamento*, com *"O pagamento não foi aprovado…"* e os botões para tentar de novo.
4. **Parcelas:** em Configurações, ponha 3 parcelas. A página do cartão oferece até 3x.
5. **Sinal:** orce uma encomenda, aprove pelo link do cliente e pague o sinal com o cartão APRO. A
   encomenda vai para *Na fila*.
6. **Webhook (opcional, com túnel HTTPS):** configure a URL do túnel no painel do Mercado Pago e use
   *Simular notificação* no painel. O log mostra a cobrança mudando de status; uma assinatura errada
   recebe 401.
7. **Pago depois do prazo:** com *Prazo para pagar* em 5 minutos, gere um Pix e deixe o pedido
   expirar. Se o pagamento for aprovado depois, o Início do painel mostra o alerta. Reembolse no
   Mercado Pago e registre o reembolso na cobrança: o alerta some.
8. **Console (F12):** sem erros de script nem de CSP nas páginas de pedido e de acompanhamento.

## Chat de atendimento (agente de IA)

O agente é **outro projeto** (FastAPI no servidor `agente-ai`, em `/home/teste/atendimento`): responde pela
FAQ quando tem certeza, senão pelo Claude Haiku, e devolve uma mensagem fixa com o contato humano se o
Claude falhar ou o limite dele acabar. Ele escuta só em `127.0.0.1:8000`, então a loja na nuvem chega nele
pelo **túnel da Cloudflare** (tarefa separada, ainda não feita).

**Configurar:** em `.env`, `AGENTE_URL` (o endereço do túnel) e `AGENTE_KEY` (a mesma do agente). Reinicie:
o log mostra *"Chat: agente de atendimento em …"*. Sem as duas, o log avisa e o chat responde que o
atendimento está fora do ar.

**Contrato conferido no código do agente** (`api.py` e `fila.py`, em 29/10/2026):

| Rota | Entrada | Saída |
|------|---------|-------|
| `POST /perguntas` (com `X-API-Key`) | `{texto (até 2000), usuario_id (1 a 100), historico: [{pergunta, resposta}] (até 10 pares)}` | 202 `{id}`; **429** fila cheia (com `Retry-After: 5`); 401 chave errada; 422 entrada inválida |
| `GET /perguntas/{id}` (com `X-API-Key`) | — | `{status, resposta, origem, tempo_ms}`; **404** desconhecida ou expirada (30 min, ou o agente reiniciou: a fila é em memória) |
| `GET /saude` | — | 200 `{"status":"ok"}`, sem chave |

- `status`: `na_fila`, `processando`, `concluido` ou `erro` (exceção no worker; `resposta` vem nula).
- `origem`: `faq`, `claude` ou `indisponivel`. **Limite diário e orçamento do agente não são erro:** chegam
  como `concluido` com `origem: indisponivel` e a mensagem fixa, que o chat mostra como resposta.
- Respostas da **FAQ já saem `concluido`** no envio, sem passar pela fila.
- O agente usa só os **2 últimos pares** do histórico e troca e-mail, CPF e telefone por marcadores antes de
  mandar ao Claude.

**Diferenças em relação ao contrato previsto:** o histórico é uma lista de pares `{pergunta, resposta}` (não
de mensagens soltas); o agente **não informa a posição na fila** (a loja estima, ver abaixo); o limite do
agente vem como resposta, não como erro.

**Como funciona** (`POST /api/chat` e `GET /api/chat/{id}`):

1. **Envio:** confere o limite por IP (30 por hora, em memória) e o da conversa (20 por hora, no banco;
   perguntas que o agente recusou não contam). Grava a pergunta, monta o histórico (as 2 últimas trocas
   respondidas pela FAQ ou pelo Claude, cortadas em 2000 caracteres) e manda ao agente com `X-API-Key`.
   Logo depois consulta uma vez: resposta da FAQ já volta pronta.
2. **Consulta:** a página pergunta a cada 2 s. Se a mensagem ainda está pendente, a loja consulta o agente e
   grava o que mudou (com a linha travada, para duas abas não aplicarem duas vezes). Respondida ou com falha,
   sai direto do banco. Se o agente não responder na consulta, a pergunta continua na fila e a página tenta
   de novo.
3. **Tempos limite:** 5 s para conectar e 30 s para responder (o agente leva até ~30 s no Claude).
4. **Falhas:**
   - fila cheia → 503 *"O atendimento está recebendo muitas perguntas agora…"*;
   - fora do ar, demorou, chave recusada ou não configurado → 503 *"Nosso atendimento automático está fora do
     ar no momento…"*;
   - `erro` no agente → *"Não conseguimos responder a esta pergunta…"*;
   - 404 do agente, ou mais de 30 min sem resposta → *"A resposta desta pergunta se perdeu…"*.

   A pergunta fica gravada como `FALHOU` com o motivo, e o 503 devolve o token da conversa, para a nova
   tentativa continuar nela.
5. **Posição na fila (estimada):** a fila do agente tem 1 worker e segue a ordem de chegada. A loja conta as
   perguntas dela ainda pendentes aceitas antes desta, menos as que vieram antes da última que se sabe ter
   começado ou terminado pela fila. Aparece como *"há cerca de N perguntas antes dela"*. Pode errar **para
   mais** (pergunta abandonada que já terminou, ou de outra origem), nunca para menos, e nunca passa do
   tamanho da fila do agente (5).
6. **Conversa:** anônima, com token aleatório de 256 bits guardado no `localStorage`. É o "usuário" do
   agente: vai como `usuario_id = site-{id da conversa}` (o token não sai da loja, porque dá acesso ao
   histórico). `GET /api/chat/conversas/{token}` devolve as 20 últimas mensagens, para a janela reabrir em
   outra página.
7. **Retenção:** uma rotina (a cada 6 h) apaga as conversas sem pergunta nova há **90 dias**.
8. **Logs:** só IDs, status e motivos. Nunca o texto da pergunta ou da resposta, nem o corpo dos erros do
   agente (o 422 do FastAPI repete a entrada, que pode ter e-mail, telefone ou CPF). Há teste para isso.

**Janela de chat** (`static/js/loja/chat.js`, montada por `layout.js` em todas as páginas da vitrine): botão
*"Dúvidas? Fale conosco"* no canto (neutro: a cor de destaque continua só nos botões de compra). No celular a
janela ocupa a parte de baixo da tela; no computador, um painel no canto. Uma pergunta por vez (o botão
mostra *Aguarde…*), Enter envia e Shift+Enter quebra a linha, Esc fecha. Mostra *Na fila* com a posição,
*Escrevendo a resposta…*, a resposta, ou o aviso com **Tentar de novo**. Depois de ~5 minutos sem resposta,
desiste com *"A resposta está demorando mais que o normal."* e o botão. A janela continua aberta ao trocar de
página e avisa para não enviar CPF, senhas nem dados de cartão.

## Roteiro manual de verificação do chat

Com o túnel até o agente funcionando e `AGENTE_URL`/`AGENTE_KEY` no `.env`:

1. **FAQ:** abra a vitrine, clique em *Dúvidas? Fale conosco* e pergunte algo que está no `faq.yaml`. A
   resposta aparece quase na hora.
2. **Claude:** pergunte algo fora da FAQ. Aparece *Na fila…* ou *Escrevendo a resposta…* e, em seguida, a
   resposta (até ~30 s).
3. **Histórico:** troque de página. A janela continua aberta, com as mensagens. Faça uma pergunta que dependa
   da anterior (ex.: *"e em azul?"*): a resposta deve levar em conta a conversa.
4. **Fora do ar:** no servidor, `sudo systemctl stop atendimento.service` e pergunte de novo: aparece o aviso
   de fora do ar com *Tentar de novo*. Religue com `start` e clique no botão.
5. **Limite:** mande 21 perguntas seguidas na mesma conversa: a 21ª mostra *"Você enviou muitas perguntas em
   pouco tempo…"*, sem botão de tentar.
6. **Logs:** pergunte *"meu e-mail é teste@exemplo.com"* e confira que o e-mail não aparece no log da loja
   nem no `journalctl -u atendimento.service`.
7. **Celular e console:** a janela não cobre os botões de compra e não rola para os lados; F12 → Console sem
   erros de CSP.

## Produção

### Segurança

- **Login com bloqueio:** 5 senhas erradas seguidas para o mesmo e-mail, ou 20 do mesmo IP, em 15 minutos
  bloqueiam aquele e-mail (ou IP) por 15 minutos, mesmo com a senha certa (429 *"Muitas tentativas de
  login…"*). Conta também e-mails que não existem, com a mesma resposta. O bloqueio é conferido antes do
  BCrypt. Configurável em `loja.seguranca.*`; em memória, como os outros limites.
- **Troca de senha:** painel → *Minha conta* (`PUT /api/admin/eu/senha`). Exige a senha atual. Errar a atual
  conta como tentativa de login errada. Nova senha: 8 a 72 bytes (o BCrypt ignora o que passa de 72),
  diferente da atual e do e-mail. Troca também o ID da sessão.
- **Cabeçalhos:**
  - `Content-Security-Policy` (só scripts e estilos do próprio site; imagens também do bucket público);
  - `X-Frame-Options: DENY` e `X-Content-Type-Options: nosniff`;
  - `Referrer-Policy: strict-origin-when-cross-origin` e `Permissions-Policy` (sem câmera, microfone,
    localização nem pagamento pelo navegador);
  - `Strict-Transport-Security` de 1 ano nos acessos por HTTPS.
- **Cookie:** `HttpOnly`, `SameSite=Lax`, e `Secure` sempre no perfil `prod`.
- **CORS:** só `LOJA_URL_PUBLICA` pode chamar a API de outro endereço pelo navegador; outro site recebe 403.
- **Tamanho:** corpo JSON de até 1 MB (acima, 413 sem ler); uploads seguem os limites de imagem (5 MB cada,
  20 MB por envio); cabeçalhos de até 16 KB.

### Imagens em serviço S3

Use `IMAGENS_ARMAZENAMENTO=s3` (padrão no perfil `prod`). Funciona com qualquer serviço compatível com S3.

**Dois buckets.** Vários provedores (ex.: Cloudflare R2) só tornam público o bucket inteiro, não uma pasta:

- **público:** fotos de produtos (`produtos/…`), que o navegador baixa direto pelo `S3_URL_PUBLICA`, com
  cache de 1 ano;
- **privado:** imagens enviadas por clientes nas encomendas (`encomendas/…`), que só o admin vê, pela loja.

**Exemplo com Cloudflare R2:**

1. Crie os buckets `almaforma-fotos` e `almaforma-privado`.
2. No `almaforma-fotos`, ative o acesso público (domínio `r2.dev` ou, melhor, um domínio seu, ex.:
   `fotos.almaforma.com.br`) e use esse endereço em `S3_URL_PUBLICA`.
3. Em *Manage API tokens*, crie um token **Object Read & Write** só para esses dois buckets.
4. Preencha `S3_ENDPOINT=https://<ID-DA-CONTA>.r2.cloudflarestorage.com`, `S3_REGIAO=auto` e as chaves.

O log mostra *"Imagens no S3: bucket público … e bucket privado …"*. Sem alguma variável, a aplicação não
sobe e diz qual falta.

**Migrar as imagens que já estão no disco** (uma vez, ao trocar):

```bash
scripts/migrar-imagens.sh
```

O script lê do banco as chaves de todas as imagens, copia da pasta `IMAGENS_DIRETORIO` para os buckets
(pula o que já existe), mostra quantas copiou, quantas já estavam lá e quantas faltavam no disco, e encerra.
Pode rodar de novo sem problema. O banco não muda (as chaves são as mesmas), e a pasta não é apagada:
apague-a você depois de conferir a vitrine.

### Deploy (Docker)

O `Dockerfile` tem dois estágios:

1. compila com o JDK;
2. roda só com o JRE, como usuário sem privilégios (`loja`).

O perfil `prod` já vem ligado, e um **healthcheck** consulta `/api/saude` a cada 30 s.

```bash
docker build -t alma-forma .
```

```bash
docker run -d --name alma-forma --env-file producao.env -p 8080:8080 alma-forma
```

O `producao.env` (nunca versionado) leva as variáveis da tabela do início, com `DB_URL` do banco de
produção, `LOJA_URL_PUBLICA` em HTTPS e as `S3_*`. Na maioria das hospedagens (Render, Railway, Fly.io,
Cloud Run), elas são cadastradas no painel do serviço, que constrói a imagem pelo `Dockerfile`.

**O perfil `prod`:**

- não sobe sem `LOJA_URL_PUBLICA` em HTTPS e sem cookie seguro;
- avisa no log se faltar Mercado Pago, agente ou armazenamento externo;
- esconde detalhes dos erros;
- desliga graciosamente (termina as requisições em andamento).

Atrás do proxy da hospedagem, configure `FORWARDED_HEADERS=framework` **só** se ele sobrescrever o
`X-Forwarded-For` (senão o limite por IP valeria para todos juntos, ou o cliente forjaria o IP).

Testado em 29/10/2026: a imagem subiu em `prod` contra o banco local, ficou *healthy*, rodou como `loja`
(uid 100), mandou os cabeçalhos de segurança e o cookie com `Secure`.

### Backup e restauração do banco

```bash
scripts/backup-banco.sh
```

O backup:

- usa `pg_dump` em formato *custom* (comprimido) e grava em `backups/loja-AAAAMMDD-HHMMSS.dump`;
- confere se o arquivo é legível e guarda os 14 mais recentes (`BACKUP_MANTER`);
- só ganha o nome final depois de completo.

A conexão vem de `PGHOST`, `PGPORT`, `PGUSER`, `PGPASSWORD` e `PGDATABASE`; sem elas, do `.env` (banco do
docker compose). Sem `pg_dump` instalado, o script usa o do PostgreSQL 17 num contêiner temporário.

```bash
scripts/restaurar-banco.sh backups/loja-20261029-013954.dump
```

Restaura num banco **novo** (`loja_restaurada`), sem tocar no da loja, e mostra a contagem de produtos,
pedidos, encomendas, imagens e a versão das migrações, para comparar. Para substituir o banco da loja de
verdade (pare a aplicação antes; pede para digitar `SUBSTITUIR`):

```bash
scripts/restaurar-banco.sh backups/loja-20261029-013954.dump --substituir
```

**Testado em 29/10/2026**, no banco do docker compose:

1. o backup gerou o arquivo (84 KB, 24 tabelas com dados);
2. a restauração em `loja_restaurada` deu as mesmas contagens do banco original;
3. `--substituir`, apontado para a cópia: cancelou com outra resposta e restaurou com `SUBSTITUIR`.

**Em produção:**

- rode o backup todo dia (cron da hospedagem ou do servidor) e copie o arquivo para fora do servidor
  (outro provedor, ou um bucket privado só para backups);
- teste uma restauração por mês;
- se o banco for gerenciado (Render, Neon, Supabase…), ative também o backup do provedor.

O arquivo tem todos os dados dos clientes: acesso restrito, nunca no git (`backups/` está no `.gitignore`).

### Privacidade (LGPD)

**Dados coletados (o mínimo para cada finalidade):**

| Onde | O quê | Por quê |
|------|-------|---------|
| Pedido | nome, e-mail, WhatsApp, endereço | contato e entrega (o telefone vai na etiqueta) |
| Encomenda | nome, e-mail, WhatsApp, descrição, imagens | orçamento e produção |
| Chat | texto das perguntas e respostas | continuar a conversa (apagado em 90 dias) |

A loja **não guarda**:

- CPF ou dados de cartão (o pagamento é na página do Mercado Pago);
- IP no banco (só em memória, por uma hora, para os limites);
- cookies de rastreamento.

O funil só conta etapas, sem identificar ninguém, e os logs não têm e-mail, telefone nem CPF.

**Pedido do cliente para apagar os dados:** painel → *Privacidade*. Busque pelo e-mail: aparecem os pedidos,
as encomendas, as imagens e as conversas do chat com aquele e-mail escrito. Com nada em andamento,
*Anonimizar*:

- **pedidos e encomendas ficam**, sem nome, e-mail, WhatsApp, endereço (ficam cidade e UF), rastreio,
  descrição, personalização e observações (valores, itens, datas e pagamentos continuam para a contabilidade);
- **notas internas e imagens de referência são apagadas** (as imagens também do disco ou do bucket);
- **conversas do chat** com o e-mail escrito são apagadas (as outras não têm como ser ligadas ao cliente e
  somem em 90 dias);
- o **token muda**: o link de acompanhamento antigo para de funcionar;
- fica um **registro do atendimento** (quando, quem, quantos de cada), sem o e-mail.

Com pedido ou encomenda em andamento, a anonimização é recusada (409): conclua ou cancele antes, porque a
entrega precisa do nome e do endereço.

### Páginas legais (rascunho)

| Página | Conteúdo |
|--------|----------|
| `/privacidade.html` | Política de privacidade: dados, finalidades, bases legais, compartilhamento (Mercado Pago, Melhor Envio, ViaCEP, Anthropic, hospedagem), prazos, direitos do titular |
| `/termos.html` | Termos de uso: compras, preços, pagamento, entrega, chat automático |
| `/trocas.html` | Arrependimento em 7 dias, defeitos, o que não é defeito, trocas |
| `/encomendas-e-prazos.html` | Prazos de produção, orçamento, sinal, cancelamento de personalizados, cuidados com o PLA |

**São rascunhos para revisar com advogado ou contador.** Cada página:

- mostra um aviso visível de *"Rascunho em revisão"*;
- tem trechos entre `[colchetes]` para decidir ou preencher.

O texto fica no próprio HTML, para editar sem mexer em código. Os dados da empresa entram sozinhos, vindos
de *Configurações → Dados da empresa* (razão social, CNPJ, e-mail, WhatsApp e endereço), como no rodapé de
todas as páginas. O CNPJ é validado, inclusive no formato alfanumérico novo da Receita. O checkout e o
formulário de encomenda têm links para as páginas.

### Revisão de segurança (29/10/2026)

**Conferido e sem problema:**

- **Injeção de SQL:** as consultas usam parâmetros (JPQL e `JdbcTemplate` com `?`); as buscas com LIKE
  escapam `%` e `_`; nenhum SQL é montado com texto do usuário.
- **XSS:**
  - nenhum `innerHTML`, `insertAdjacentHTML`, `eval` ou `document.write` na vitrine e no painel;
  - todo texto da API entra como `textContent`, e links passam por `urlSegura`;
  - a CSP bloqueia scripts e estilos de fora e inline.
- **CSRF:** token exigido em todo POST/PUT/DELETE, mais cookie `SameSite=Lax`. A única exceção é o webhook,
  que confere a assinatura em tempo constante e só diz qual pagamento consultar na API do Mercado Pago.
- **Acesso a pedidos de outros clientes:** o acompanhamento público só existe por tokens aleatórios de 256
  bits (pedido, encomenda, conversa do chat, mensagem do chat) e não mostra e-mail, telefone nem endereço
  completo. `/api/admin/**` exige o papel de admin. A rota de imagem confere se a imagem é daquela encomenda.
  Toda rota nova de `/api/**` é negada por padrão.
- **Outros:**
  - sem redirecionamento aberto (o login só volta para `/admin/`);
  - sem *path traversal* nas chaves de imagem (disco e S3);
  - uploads conferidos pelos primeiros bytes (sem SVG);
  - login sem revelar quais e-mails existem;
  - erros sem detalhes internos;
  - nenhum segredo no código.

**Corrigido nesta etapa:**

- força bruta no login;
- cabeçalhos de segurança explícitos;
- CORS;
- limite de tamanho;
- cookie seguro em produção.

**Encontrado e ainda aberto:**

| Gravidade | O quê | Sugestão |
|-----------|-------|----------|
| Média | Fotos são guardadas com os **metadados EXIF**, que podem ter a **localização GPS** de onde foram tiradas (fotos de produtos são públicas; as dos clientes, privadas) | Remover os metadados no upload, ou tirar as fotos com a localização desligada |
| Média | **Trocar a senha não encerra as outras sessões** abertas (continuam até 30 min sem uso) | Registro de sessões do Spring Session, ou data da troca conferida a cada requisição |
| Média | **Sem limite por IP** em `/api/cep` e `/api/frete/cotar`: um robô pode gastar a cota do ViaCEP e do Melhor Envio (o cache só ajuda com o mesmo CEP) | Limite por IP como o das encomendas |
| Baixa | Cada visitante que pede o token CSRF ganha uma **sessão em memória**; um robô pode criar muitas | Limite de requisições no proxy/CDN, ou token CSRF em cookie |
| Baixa | **Admin sem segundo fator** (2FA) | TOTP (app autenticador) no login do painel |
| Baixa | Limites e bloqueios **em memória**: zeram ao reiniciar e não valem entre várias instâncias | Ok com 1 instância; com mais, levar para o banco ou Redis |
| Info | Sem **varredura automática de dependências** vulneráveis | Dependabot (GitHub) ou OWASP Dependency-Check |
| Info | Webhook sem tolerância de horário (repetição de aviso antigo) | Sem impacto: o status vem sempre da API (já documentado na etapa 6) |

## Checklist de pré-lançamento

**Empresa e textos**

- [ ] Revisar com advogado/contador as 4 páginas legais, preencher os `[colchetes]` e tirar o aviso de
  rascunho (`div.legal-rascunho`).
- [ ] Definir o prazo de guarda dos pedidos com o contador e escrevê-lo na política de privacidade.
- [ ] Preencher *Configurações → Dados da empresa* (razão social, CNPJ, e-mail, WhatsApp, endereço).
- [ ] Revisar os textos provisórios da vitrine (faixa, banner, selos, perguntas frequentes).
- [ ] Definir o encarregado de dados (ou confirmar a dispensa para pequeno porte).

**Infraestrutura**

- [ ] Hospedagem com HTTPS e domínio próprio; `LOJA_URL_PUBLICA` com `https://`.
- [ ] Banco PostgreSQL gerenciado (ou com backup do provedor) e `DB_URL`/`DB_USUARIO`/`DB_SENHA` fortes.
- [ ] Buckets S3 (público e privado), `S3_*` preenchidos e `scripts/migrar-imagens.sh` rodado, se já houver fotos.
- [ ] `FORWARDED_HEADERS` conforme o proxy da hospedagem (conferir que o limite por IP vê o IP real).
- [ ] Backup diário agendado, cópia fora do servidor e **uma restauração de teste** feita.
- [ ] Healthcheck da hospedagem apontando para `/api/saude`.

**Contas e chaves**

- [ ] Mercado Pago em produção (`MERCADO_PAGO_TESTE=false`), webhook com a URL HTTPS e a assinatura.
- [ ] Compra de teste completa com Pix e cartão (ver *O que assumi* da etapa 6).
- [ ] Melhor Envio com token de produção (`MELHOR_ENVIO_SANDBOX=false`) e CEP de origem.
- [ ] Túnel até o agente, `AGENTE_URL`/`AGENTE_KEY`, e `NOME_LOJA`/`CONTATO_HUMANO`/`faq.yaml` no agente.
- [ ] Senha do admin forte e trocada no painel (não usar a do `.env` de desenvolvimento); `ADMIN_SENHA`
  removida das variáveis depois da primeira subida.
- [ ] Nunca ativar o perfil `dev` em produção.

**Catálogo e testes finais**

- [ ] Peso e medidas da embalagem em todos os produtos; licenças dos modelos conferidas.
- [ ] `./mvnw test` passando.
- [ ] Rodar os roteiros manuais do painel, da vitrine, dos pedidos, do frete, do pagamento e do chat no
  endereço de produção.
- [ ] Console do navegador sem erros de CSP; teste no celular.
- [ ] Decidir os itens abertos da revisão de segurança (principalmente EXIF e limite no CEP/frete).

## Endpoints

### Públicos (sem login)

| Método | Rota                                | Descrição |
|--------|-------------------------------------|-----------|
| GET    | `/api/saude`                        | 200 `{"status":"ok"}` |
| GET    | `/api/loja`                         | `{"nome", "razaoSocial", "cnpj", "email", "whatsapp", "endereco"}`: nome de `LOJA_NOME` e dados da empresa das Configurações (vazios são omitidos; CNPJ formatado) |
| GET    | `/api/produtos?busca=&pagina=0&tamanho=20` | Só `PUBLICADO`, mais recentes primeiro; `busca` procura no nome (e no slug/SKU); tamanho máximo 100 |
| POST   | `/api/carrinho/conferir`            | `{"itens": [{"sku", "quantidade"}]}` → preço, disponibilidade e total do banco (exige CSRF) |
| GET    | `/api/produtos/{slug}`              | Detalhe com variantes; rascunho ou inexistente → 404 |
| GET    | `/api/auth/csrf`                    | `{cabecalho, token}` do token CSRF |
| POST   | `/api/auth/login`                   | Corpo `{"email","senha"}`; 200 ou 401 (exige CSRF) |
| POST   | `/api/encomendas`                   | Pede uma encomenda personalizada (formulário multipart, exige CSRF); devolve o `token` |
| GET    | `/api/encomendas/{token}`           | Acompanhamento: status, orçamento e prazo |
| POST   | `/api/encomendas/{token}/aprovar`   | Cliente aprova o orçamento (exige CSRF) |
| POST   | `/api/encomendas/{token}/recusar`   | Cliente recusa o orçamento (exige CSRF) |
| POST   | `/api/encomendas/{token}/pagamento` | `{"metodo": "PIX" \| "CARTAO"}` → `{url, metodo, valor, pagarAte}` da página do Mercado Pago para o sinal (exige CSRF). 409 se não há sinal aguardando |
| POST   | `/api/encomendas/{token}/pagamento/conferir` | `{"pagamentoId"}` opcional → consulta o pagamento na API do Mercado Pago e devolve a encomenda (exige CSRF; 30 por IP por hora) |
| GET    | `/api/cep/{cep}`                    | Rua, bairro, cidade e UF do CEP (consulta no ViaCEP feita pelo servidor); 400 se não tiver 8 números, 404 se não existir, 503 se o serviço estiver fora |
| POST   | `/api/checkout/resumo`              | `{"itens": [...]}` → itens conferidos, valor dos produtos, prazo de produção e, se ligado, a partir de quanto o frete é grátis (exige CSRF) |
| POST   | `/api/frete/cotar`                  | `{"cep", "itens": [{"sku", "quantidade"}]}` → `origem`, `aviso`, `opcoes` com `codigo`, `servico`, `preco`, `gratis`, prazos, data estimada e total (exige CSRF). 400 se um produto não tem peso/medidas |
| POST   | `/api/pedidos`                      | Cria o pedido e reserva o estoque (exige CSRF); 201 com `token`, total, prazo para pagar, data estimada e `urlPagamento` (ou `avisoPagamento`, se o Mercado Pago não abriu). 409 sem estoque ou com opção de frete que não existe mais, 429 acima do limite |
| GET    | `/api/pedidos/{token}`              | Acompanhamento: status, itens, valores, data estimada, rastreio, cidade/UF, histórico, `podePagar` e a última tentativa de pagamento (`pagamento`: método e status) |
| POST   | `/api/pedidos/{token}/pagamento`    | `{"metodo": "PIX" \| "CARTAO"}` → `{url, metodo, valor, pagarAte}` da página do Mercado Pago (reaproveita a aberta). 409 se o pedido já foi pago, cancelado ou o prazo acabou; 503 se o Mercado Pago não respondeu |
| POST   | `/api/pedidos/{token}/pagamento/conferir` | `{"pagamentoId"}` opcional (o `payment_id` da URL de volta) → consulta na API do Mercado Pago e devolve o pedido atualizado (exige CSRF; 30 por IP por hora) |
| POST   | `/api/pagamentos/webhook`           | Notificação do Mercado Pago (sem CSRF). 200 depois de aplicar, 401 com assinatura inválida, 503 se a API do Mercado Pago não respondeu |
| POST   | `/api/funil`                        | `{"etapa": "PRODUTO_VISTO" \| "CARRINHO_ADICIONADO" \| "CHECKOUT_INICIADO"}` → 204 (exige CSRF) |
| POST   | `/api/chat`                         | `{"conversa": "token ou vazio", "texto": "até 2000"}` → 202 `{id, conversa, pergunta, status, resposta?, origem?, aFrente?}` (exige CSRF). 429 acima do limite; 503 `{erro, motivo, conversa, id}` se o agente não aceitou |
| GET    | `/api/chat/{id}`                    | Situação da pergunta: `status` (`NA_FILA`, `PROCESSANDO`, `RESPONDIDA` ou `FALHOU`), `resposta`, `origem` (`FAQ`, `CLAUDE` ou `INDISPONIVEL`), `aFrente` (estimativa, só na fila) e `aviso` (só em falha) |
| GET    | `/api/chat/conversas/{token}`       | As 20 últimas mensagens da conversa, da mais antiga para a mais recente; 404 se não existe (ou já foi apagada) |

Corpo de `POST /api/pedidos`:

```json
{
  "itens": [{"sku": "VASO-CAN-TC", "quantidade": 1}],
  "cliente": {"nome": "Maria Silva", "email": "maria@exemplo.com", "whatsapp": "(11) 91234-5678"},
  "endereco": {"cep": "01001000", "logradouro": "Praça da Sé", "numero": "100", "complemento": "",
               "bairro": "Sé", "cidade": "São Paulo", "uf": "SP"},
  "freteOpcao": "me-1",
  "metodoPagamento": "PIX",
  "website": ""
}
```

Só SKU, quantidade e o código do frete vão no pedido: **preço, disponibilidade, frete e prazos são
sempre calculados no servidor**, e qualquer `precoUnitario` ou `freteValor` enviado é ignorado. O acompanhamento público do pedido
não mostra e-mail, WhatsApp, rua, número, SKU nem o que está reservado.

**A API pública nunca mostra** custo, margem, observações de preparo, origem/licença do modelo,
peças, filamentos ou componentes. Do estoque:

- `EM_ESTOQUE`: cada variante mostra só `"disponivel": true/false` (tem ou não peça pronta),
  **sem a quantidade**;
- `SOB_ENCOMENDA`: nada de estoque; aparece `prazoProducaoDias`.

### Admin (exigem login; POST/PUT/DELETE exigem também o cabeçalho CSRF)

**Sessão:** `POST /api/auth/logout` (204), `GET /api/admin/eu` (admin logado) e `PUT /api/admin/eu/senha`
(`{"senhaAtual", "novaSenha"}` → 204; 400 com o campo; 429 depois de 5 senhas atuais erradas).

**Empresa e privacidade**

| Método | Rota | Descrição |
|--------|------|-----------|
| PUT    | `/api/admin/configuracoes/empresa` | `{"razaoSocial", "cnpj", "email", "whatsapp", "endereco"}` (todos opcionais; vazio apaga) → dados públicos da loja. CNPJ numérico ou alfanumérico, conferido pelos dígitos |
| GET    | `/api/admin/privacidade?email=` | Pedidos, encomendas (com `emAndamento`), imagens e conversas ligados ao e-mail; `podeAnonimizar` |
| POST   | `/api/admin/privacidade/anonimizar` | `{"email"}` → `{pedidos, encomendas, imagens, conversas}` alterados; 409 se houver algo em andamento |

**Produtos**

| Método | Rota                                            | Descrição |
|--------|-------------------------------------------------|-----------|
| POST   | `/api/admin/produtos`                           | Cria (nasce `RASCUNHO`); 201 |
| GET    | `/api/admin/produtos?status=&pagina=0&tamanho=20` | Lista todos; `status` filtra |
| GET    | `/api/admin/produtos/{id}`                      | Detalhe com peças, variantes (custo, margem, estoque) e avisos |
| PUT    | `/api/admin/produtos/{id}`                      | Edita (mesmo corpo da criação) |
| DELETE | `/api/admin/produtos/{id}`                      | Exclui produto, peças, variantes, imagens e itens da fila; 204 |
| POST   | `/api/admin/produtos/{id}/publicar`             | Exige ao menos 1 variante |
| POST   | `/api/admin/produtos/{id}/despublicar`          | Volta para `RASCUNHO` |

Corpo de criação/edição (só `nome` e `precoVenda` são obrigatórios):

```json
{
  "nome": "Abajur canelado",
  "slug": "",
  "descricao": "Texto livre",
  "precoVenda": 159.90,
  "disponibilidade": "SOB_ENCOMENDA",
  "prazoProducaoDias": 5,
  "observacoesPreparo": "Testar a parte elétrica antes de embalar.",
  "tempoMontagemMin": 25,
  "custoEmbalagem": 8.00,
  "origemModelo": "LICENCA_LIVRE",
  "tipoLicenca": "CC BY 4.0",
  "linkModelo": "https://exemplo.com/modelo",
  "creditoAutor": "Nome do autor"
}
```

- `disponibilidade`: `EM_ESTOQUE` (padrão) ou `SOB_ENCOMENDA`. Sob encomenda **exige**
  `prazoProducaoDias` (1 a 365), senão 400 com `campos.prazoProducaoDias`.
- `origemModelo`: `PROPRIO` (padrão), `LICENCA_LIVRE` ou `COMPRADO`. Tudo de origem é interno.

**Peças, componentes e variantes** (todos devolvem o produto atualizado)

| Método | Rota                                                     | Descrição |
|--------|----------------------------------------------------------|-----------|
| POST/PUT/DELETE | `/api/admin/produtos/{id}/pecas[/{pecaId}]`     | Peça: `nome`, `quantidade` (por produto), `tempoImpressaoMin`, `gramas`, `larguraMm`, `profundidadeMm`, `alturaMm` (valores de 1 unidade da peça) |
| POST/PUT/DELETE | `/api/admin/produtos/{id}/componentes[/{componenteId}]` | Componente comprado: `nome`, `quantidade`, `custoUnitario` |
| POST/PUT/DELETE | `/api/admin/produtos/{id}/variantes[/{varianteId}]` | Variante: `nome`, `sku`, `filamentos: [{"pecaId", "filamentoId"}]` |

- Peça com alguma dimensão maior que o volume de impressão gera **aviso**, sem bloquear.
- Variantes: **1 a 3** por produto; SKU único na loja; o nome não repete dentro do produto;
  ao criar/editar, **cada peça precisa de exatamente um filamento**. Peça adicionada depois
  deixa o custo das variantes incompleto (com aviso) até o filamento ser definido.
- Não é possível excluir a única variante de um produto publicado.

**Filamentos, produção, fila e configurações**

| Método | Rota                                  | Descrição |
|--------|---------------------------------------|-----------|
| GET/POST | `/api/admin/filamentos`             | Lista / cria: `nome`, `material`, `cor`, `precoKg`, `estoqueGramas` |
| GET/PUT/DELETE | `/api/admin/filamentos/{id}`  | O `estoqueGramas` do PUT substitui o atual (rolo novo, pesagem). Excluir filamento em uso → 409 |
| POST   | `/api/admin/producao`                 | `{"varianteId", "quantidade"}`: soma o estoque da variante e desconta o filamento; 409 com `faltas` se não houver filamento suficiente |
| GET/POST | `/api/admin/fila`                   | Fila com tempo estimado / adiciona `{"varianteId", "quantidade", "origem"}` (`ESTOQUE`, `ENCOMENDA` ou `PEDIDO`) no fim |
| PUT    | `/api/admin/fila/ordem`               | `{"itemIds": [3, 1, 2]}` com todos os itens na nova ordem |
| DELETE | `/api/admin/fila/{itemId}`            | Remove o item |
| GET/PUT | `/api/admin/configuracoes`           | Parâmetros de custo, volume de impressão, % de sinal padrão, prazos dos pedidos, `parcelasMaximas` (1 a 12), `freteGratisAtivo`, `freteGratisAcima` e `freteReserva` (as 5 regiões: `{"regiao", "valor", "prazoDias"}`). A antiga `percentualTaxa` virou a comissão do canal Site (etapa 9) |

**Canais de venda, estoque e exportação (etapa 9)**

| Método | Rota | Descrição |
|--------|------|-----------|
| GET/PUT | `/api/admin/canais` | `{"canais": [{"canal": "SITE" \| "MERCADO_LIVRE" \| "SHOPEE", "comissaoPercentual", "taxaFixa"}], "estoqueSobEncomenda"}`. Os 3 canais, sem repetir; margem alvo + imposto + comissão de cada canal abaixo de 100% (400 com `canais[i].comissaoPercentual`) |
| PUT | `/api/admin/produtos/{id}/precos-canal` | `{"precos": [{"canal": "MERCADO_LIVRE", "preco": 59.90}]}` → produto atualizado. Substitui todos: canal fora da lista ou com `preco` nulo volta ao sugerido. `SITE` → 400 (o preço do site é o `precoVenda`) |
| GET | `/api/admin/estoque?status=&busca=` | Lista por SKU (em ordem de SKU): produto, variante, status, disponibilidade, `estoque` (livre), `reservado` (em pedidos do site ainda não enviados), `fisico` (estoque + reservado), `estoqueCanais` (o que vai para o Bling) e `diasPreparo` |
| GET | `/api/admin/exportacao/bling/produtos.csv` | Produtos publicados no layout de importação de produtos do Bling (download) |
| GET | `/api/admin/exportacao/bling/precos-por-canal.csv` | Preço de cada SKU no site, no Mercado Livre e na Shopee, com `digitado` ou `sugerido` (download) |

No detalhe do produto (`GET /api/admin/produtos/{id}`):

- `precosCanal`: um item por canal com `preco`, `digitado`, `comissaoPercentual` e `taxaFixa`;
- `variantes[].canais`: a margem real de cada variante em cada canal com preço, com `preco`, `precoDigitado`,
  `comissao`, `taxaFixa`, `imposto`, `recebido`, `margem` (`valor` e `percentual`) e `precoSugerido`.

Nada disso aparece na API pública.

**Encomendas personalizadas (admin)**

| Método | Rota                                              | Descrição |
|--------|---------------------------------------------------|-----------|
| GET    | `/api/admin/encomendas?status=&pagina=0&tamanho=20` | Lista, mais recentes primeiro; `status` filtra |
| GET    | `/api/admin/encomendas/{id}`                      | Tudo: cliente, imagens, estimativa com custo, orçamento, histórico, notas, próximos status permitidos |
| PUT    | `/api/admin/encomendas/{id}/estimativa`           | Estimativa interna (não muda o status); devolve custo e preço sugerido |
| PUT    | `/api/admin/encomendas/{id}/orcamento`            | Envia/refaz o orçamento → `ORCADA` |
| POST   | `/api/admin/encomendas/{id}/status`               | `{"status": "...", "observacao": "..."}` |
| POST   | `/api/admin/encomendas/{id}/notas`                | `{"texto": "..."}` nota interna |
| GET    | `/api/admin/encomendas/{id}/imagens/{imagemId}`   | Imagem de referência (só com login) |

**Pedidos e funil (admin)**

| Método | Rota                                              | Descrição |
|--------|---------------------------------------------------|-----------|
| GET    | `/api/admin/pedidos?status=&busca=&pagina=0&tamanho=20` | Lista, mais recentes primeiro; `status` filtra, `busca` procura no nome e no e-mail do cliente |
| GET    | `/api/admin/pedidos/{id}`                         | Tudo: cliente, endereço, itens (SKU e reserva), valores, rastreio, histórico e próximos status permitidos |
| POST   | `/api/admin/pedidos/{id}/status`                  | `{"status": "...", "observacao": "..."}`; cancelar é `{"status": "CANCELADO"}` |
| PUT    | `/api/admin/pedidos/{id}/rastreio`                | `{"codigo": "BR123456789BR"}` (não vale para pedido cancelado) |
| PUT    | `/api/admin/pedidos/{id}/frete`                   | `{"valor": 18.50, "prazoDias": 5}`: só enquanto aguarda pagamento; recalcula total e data e cancela a página de pagamento aberta (o valor mudou) |
| GET    | `/api/admin/cobrancas/alertas`                    | Cobranças que pedem ação: pago com pedido/encomenda cancelado, em duplicidade, valor divergente ou contestação |
| POST   | `/api/admin/cobrancas/{id}/reembolso`             | `{"valor": 94.80, "observacao": "..."}` → 204. Registra o reembolso feito no painel do Mercado Pago (só cobrança paga, uma vez, até o valor pago). Não muda o pedido |
| GET    | `/api/admin/funil?dias=30`                        | Contagem de cada etapa do funil no período e % em relação a "produto visto" |

## Encomendas personalizadas

Para pedidos **fora do catálogo** ou com **personalização que muda o preço**. Produtos
`SOB_ENCOMENDA` com preço fixo seguirão o fluxo normal de pedidos (etapa futura).

**Formulário público** (`POST /api/encomendas`, `multipart/form-data`): `nome`, `email`,
`whatsapp`, `descricao` (obrigatórios); `produtoBaseId` ou `produtoBaseSlug` (produto **publicado**), `personalizacao`,
`corDesejada`, `medidasAproximadas` (opcionais); até **3 imagens** no campo `imagens` (JPEG, PNG ou
WEBP conferidos pelo conteúdo, até 5 MB cada); e o campo isca `website`, que deve ficar **escondido
e vazio** no HTML. A resposta traz o `token` do link de acompanhamento.

```js
const dados = new FormData(formulario); // inclui o input escondido "website"
await fetch('/api/encomendas', { method: 'POST', headers: { [cabecalho]: token }, body: dados });
```

**Proteções do formulário:**

- **Limite:** 5 encomendas por hora por IP e 3 por e-mail em 24 h (configurável em
  `loja.encomendas.*`); acima disso, 429.
- **Campo isca:** se vier preenchido, a resposta finge sucesso, mas nada é gravado (para o robô não
  aprender a contornar).
- **Token:** tem 256 bits aleatórios (43 caracteres) e é impossível de adivinhar. Quem tem o link
  acompanha a encomenda.

**Fluxo de status** (transições fora dele respondem 409; todo passo fica no histórico com data e
autor: e-mail do admin, `cliente` ou `sistema`):

```
SOLICITADA → EM_ANALISE → ORCADA → APROVADA_PELO_CLIENTE → AGUARDANDO_SINAL → SINAL_PAGO
  → NA_FILA → EM_PRODUCAO → PRONTA → ENVIADA → CONCLUIDA      (PRONTA → CONCLUIDA: retirada em mãos)

SOLICITADA → ORCADA (orçar direto)   ORCADA → ORCADA (novo orçamento)   ORCADA → EM_ANALISE (rever)
RECUSADA: até o orçamento ser aprovado (pelo admin ou pelo cliente)
CANCELADA: de qualquer status até EM_PRODUCAO
CONCLUIDA, RECUSADA e CANCELADA são finais
```

- `ORCADA` só pelo endpoint de orçamento, porque ele exige valor, sinal, prazo e validade.
- Aprovar exige orçamento **dentro da validade** (pelo link ou pelo admin, quando o cliente
  aprova pelo WhatsApp).
- **`APROVADA_PELO_CLIENTE` passa sozinha para `AGUARDANDO_SINAL`** (etapa 6): o link do cliente já
  mostra os botões para pagar o sinal no Mercado Pago (ver *Pagamento*).
- **`SINAL_PAGO`** (pelo Mercado Pago, ou marcado pelo admin quando o sinal foi pago por fora): cria
  o item na fila de produção com origem `ENCOMENDA` e a encomenda passa **sozinha** para `NA_FILA`.
- `PRONTA` ou `CANCELADA` tiram a encomenda da fila.

**Orçamento:** `valorTotal`, `percentualSinal` (vazio = sinal padrão das configurações, 50%),
`prazoDias`, `validadeDias` (vale até hoje + N dias, no fuso de São Paulo) e `observacaoCliente`.

**Estimativa de custo (interna):** tempo de impressão e de montagem, filamentos e gramas, embalagem
e componentes **da encomenda inteira**. O custo e o preço sugerido saem da mesma fórmula dos produtos.
Se a encomenda tiver produto base, o admin vê também o custo de cada variante dele. Os tempos da
estimativa alimentam o tempo da fila de produção.

**O cliente nunca vê** custo, estimativa, preço sugerido, notas internas, quem mudou cada status,
nem os próprios e-mail e WhatsApp (o link pode ser repassado a outra pessoa).

**Avisos:** a interface `Notificador` tem hoje só a implementação `NotificadorLog`, que registra no
log o que seria enviado (com o e-mail mascarado e sem o token). O e-mail real será outra implementação.
Os avisos só saem depois que a transação foi gravada.

### Imagens dos produtos

`POST /api/admin/produtos/{id}/imagens` (multipart, campo `arquivo`), `DELETE .../imagens/{imagemId}`,
`PUT .../imagens/{imagemId}/principal` e `PUT .../imagens/ordem` (`{"imagemIds": [...]}`).

- Aceita só **JPEG, PNG e WEBP**, até 5 MB cada (configurável) e no máximo 10 por produto.
  O formato é conferido pelos **primeiros bytes do arquivo**. Formato inválido → 415; grande demais → 413.
- A primeira imagem vira a principal; removendo a principal, a próxima da ordem assume.

> ⚠️ **Em produção, use o armazenamento S3** (`IMAGENS_ARMAZENAMENTO=s3`, padrão no perfil `prod`; ver
> *Imagens em serviço S3*). O disco local (`ArmazenamentoLocalImagens`) serve para desenvolvimento: em boa
> parte das hospedagens (contêineres, PaaS como Render, Railway, Heroku, Fly.io) **o disco é apagado a cada
> deploy ou reinício**, e as fotos sumiriam.

### Como o futuro front-end fará o login (JavaScript puro)

```js
const { cabecalho, token } = await (await fetch('/api/auth/csrf')).json();
const resp = await fetch('/api/auth/login', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json', [cabecalho]: token },
  body: JSON.stringify({ email, senha }),
});
// A partir daqui o navegador envia o cookie LOJA_SESSAO automaticamente.
// Em todo POST/PUT/DELETE, envie também o cabeçalho CSRF.
```

## Cálculo de custo

Calculado **por variante** (cada uma usa filamentos de preços diferentes), na hora, nunca gravado:

```
horas de impressão = Σ (tempo da peça × quantidade da peça) / 60
energia      = horas de impressão × potência (kW) × preço do kWh
material     = Σ gramas × quantidade × preço do kg do filamento da peça / 1000
hora-máquina = horas de impressão × valor da hora-máquina
mão de obra  = (tempo de montagem / 60) × valor da hora de mão de obra
embalagem    = custo de embalagem do produto
componentes  = Σ quantidade × custo unitário
falhas       = (energia + material + hora-máquina) × % de falhas
custo total  = soma de tudo

preço sugerido = (custo total + taxa fixa do site) / (1 − (margem alvo + % imposto + % comissão do site) / 100)
margem         = preço de venda − custo total (em R$ e em % do preço de venda)
```

A "% de taxa" das Configurações virou, na etapa 9, a **comissão do canal Site** (taxa do Mercado Pago). Para
a margem real em cada canal e o preço sugerido nos marketplaces, ver *Marketplaces e Bling*.

Exemplo (o mesmo dos testes): 2 h de impressão, 20 min de montagem, 40 g de PLA, embalagem
R$ 3,00 e 4 ímãs de R$ 0,50, com hora-máquina R$ 2,00, mão de obra R$ 30,00/h, falhas 10%,
imposto 6%, comissão do site 4% e margem 30% → custo **R$ 24,39** e preço sugerido **R$ 40,65**.

Configurações iniciais (migração V3): **80 W**, **kWh R$ 0,90**, volume **180 × 180 × 180 mm**
(A1 mini). Os demais — hora-máquina R$ 1,50, mão de obra R$ 20,00/h, falhas 10%, imposto 6%,
margem 30% — são **valores de exemplo**: ajuste em `PUT /api/admin/configuracoes`. A comissão do site
(5%, herdada da antiga taxa) fica em `PUT /api/admin/canais`.

## Marketplaces e Bling

**Ainda não há integração com as APIs** do Mercado Livre, da Shopee nem do Bling: a loja calcula preços e
margens e gera planilhas para importar no Bling, que é quem fala com os marketplaces.

**Canais** (Configurações → *Canais de venda*): cada canal tem **comissão** (% sobre o preço) e **taxa fixa**
(R$ por unidade vendida). Valores iniciais:

| Canal | Comissão | Taxa fixa | De onde veio |
|-------|----------|-----------|--------------|
| Site | 5% | R$ 0,00 | a antiga "% de taxa" das Configurações (Mercado Pago) |
| Mercado Livre | 14% | R$ 6,50 | **exemplo**: anúncio clássico, abaixo de R$ 79 |
| Shopee | 20% | R$ 4,00 | **exemplo** |

> ⚠️ As tarifas dos marketplaces mudam por categoria, tipo de anúncio e faixa de preço (o Mercado Livre, por
> exemplo, só cobra a taxa fixa abaixo de R$ 79, e ela varia por faixa). Confira as tarifas atuais nos
> simuladores oficiais e ajuste no painel antes de definir os preços.

**Preço por canal** (aba *Canais* do produto): o do site é o preço de venda; Mercado Livre e Shopee têm um
preço digitado por produto. Sem preço digitado, vale o **preço sugerido do canal**, o **maior entre as
variantes** (o preço é um só por produto, e assim nenhuma cor fica abaixo da margem alvo).

```
preço sugerido do canal = (custo + taxa fixa) / (1 − (margem alvo + % imposto + % comissão) / 100)
comissão = preço × % comissão        imposto = preço × % imposto
recebido = preço − comissão − taxa fixa − imposto
margem real = recebido − custo (em R$ e em % do preço)
```

Exemplo (o mesmo dos testes): custo R$ 24,39, imposto 6%, margem alvo 30%. No Mercado Livre por R$ 60,00:
comissão R$ 8,40, taxa R$ 6,50 e imposto R$ 3,60 → recebido R$ 41,50 e margem real **R$ 17,11 (28,52%)**; o
sugerido seria R$ 61,78. Margem real negativa em qualquer canal gera aviso no produto.

**CSV para o Bling** (botão em *Produtos*): só produtos **publicados** com variantes.

- **Layout:** o de *Importar e atualizar produtos*, com as 59 colunas na ordem do layout padrão (A = ID até
  BG = Informações Adicionais). O Bling não aceita colunas apagadas nem fora de lugar.
- **Formato:** separador `;`, todos os campos entre aspas, decimais com vírgula, UTF-8. No máximo 1.000
  produtos por arquivo.
- **Produto pai:**
  - **Código** `AF-<id do produto>` (o produto não tem SKU próprio, e o ID nunca muda);
  - **Descrição** = nome; **Descrição Curta** = descrição;
  - **Marca** = `LOJA_NOME`; **URL Imagens Externas** com a principal primeiro, separadas por `|`.
  - Se uma variante tiver como SKU um código igual ao de algum pai, a exportação é recusada (409).
- **Variações:**
  - **Código** = SKU; **Código Pai** = código do pai;
  - **Descrição** `Cor:<nome da variante>` (`:` e `;` do nome viram `-` e `,`, porque o Bling os usa como
    separadores).
- **Pai e variações:**
  - **Preço** = preço do site (o de cada marketplace vai pela planilha multiloja, abaixo);
  - **Estoque** = peças prontas livres; sob encomenda, o número fixo das Configurações (padrão 10);
  - **Cross-Docking** (dias de preparo) = prazo de produção, ou o preparo da pronta entrega;
  - **Peso bruto (kg)** e **largura, altura e profundidade (cm)**: os da embalagem;
  - **Unidade** `UN`, **Origem** `0` (nacional) e **Situação** `Ativo`.
- **Fica em branco:** NCM (obrigatório para nota fiscal; depende do produto, consulte o contador), GTIN,
  peso líquido e **preço de custo** (interno).
- O estoque só entra se você ligar *Atualizar estoque* na importação.

**Preços por canal** (botão em *Produtos*): uma linha por SKU, com código do pai, preço no site, no Mercado
Livre e na Shopee, e se cada um é `digitado` ou `sugerido`. O preço de cada loja no Bling vai pela planilha de
**vínculo multiloja**, que o próprio Bling exporta (*Cadastros → Produtos → Exportar planilha de produtos
selecionados para vínculo multiloja*). Ela usa o ID interno do produto no Bling, que a loja não conhece. Por
isso este arquivo serve para preencher as colunas de preço daquela planilha, uma loja por vez.

**Estoque por SKU** (`GET /api/admin/estoque`): para conferir o site com o Bling. `estoqueCanais` é o que
deve estar nos canais; `fisico` é o que deve estar na prateleira (inclui as peças reservadas em pedidos do
site ainda não enviados).

## Roteiro manual de verificação dos marketplaces

1. **Canais:** em Configurações → *Canais de venda*, ponha a comissão do Mercado Livre em 70%. Salvar mostra o
   erro no campo (com margem 30% e imposto 6%, a soma passa de 100%). Volte para 14% e salve.
2. **Margem real:** abra um produto com variantes, aba *Canais*. Aparece uma tabela por variante, com preço,
   comissão, taxa, imposto, recebido, custo e margem real nos 3 canais; Mercado Livre e Shopee com *sugerido*.
3. **Preço digitado:** digite um preço baixo no Mercado Livre e salve. A margem real fica vermelha e aparece o
   aviso no topo. Apague o preço e salve: volta o sugerido.
4. **CSV para o Bling:** em *Produtos*, clique em *CSV para o Bling*. Abra no Bling (*Importar e atualizar
   produtos*, operação *Cadastrar novos*), clique em *Validar* e confira se não há erro de coluna. Confira um
   produto com variações e as fotos.
5. **Preços por canal:** baixe o CSV e confira os preços digitados e sugeridos de cada SKU.
6. **Estoque:** faça um pedido no site e consulte `/api/admin/estoque?busca=<SKU>`: o `estoque` baixa, o
   `reservado` sobe e o `fisico` continua igual.

## Estrutura

```
src/main/java/br/com/loja/
├── controller/        # HTTP: recebe requisições, devolve JSON, traduz erros (TratadorDeErros)
├── dto/               # Formatos de entrada e saída da API (separados das entidades)
├── service/           # Regras de negócio; CalculadoraDeCusto; excecao/ = erros de negócio
├── repository/        # Acesso ao banco (Spring Data JPA)
├── model/             # Entidades e valores calculados (Margem, CustoProducao)
├── armazenamento/     # Interface de armazenamento de imagens: disco local, S3 e a migração entre eles
├── cep/               # Consulta de CEP (ViaCEP)
├── frete/             # Cotação de frete (Melhor Envio), regra da caixa e cache das cotações
├── pagamento/         # Interface GatewayPagamento + Mercado Pago (Checkout Pro) e assinatura do webhook
├── chat/              # Interface AgenteAtendimento + cliente HTTP do agente de IA
└── config/            # Segurança, imagens, admin inicial, seed do perfil dev e verificação de produção
src/main/resources/
├── application.properties
├── application-prod.properties  # Perfil de produção (cookie seguro, S3, erros sem detalhes)
├── db/migration/      # Migrações Flyway (V1, V2, V3...) — nunca edite uma já aplicada
└── static/            # Vitrine: páginas HTML (inclusive as legais), css/loja.css, img/ e js/loja/ (módulos)
    └── admin/         # Painel administrativo (HTML, CSS, JS em módulos, Tabler em vendor/)
scripts/               # Backup e restauração do banco, migração das imagens para o S3
Dockerfile             # Imagem de produção (dois estágios, usuário sem privilégios, healthcheck)
```

## Decisões importantes

### Etapa 1

- **Spring Boot 4.1 / Java 21**: versão atual do Spring Boot, com suporte ativo.
- **Flyway como dono do esquema**: o Hibernate está em `ddl-auto=validate` (nunca altera tabelas).
  Toda mudança de esquema é uma nova migração `V<n>__descricao.sql`.
- **Sessão por cookie em vez de JWT**: o front-end é servido pelo mesmo servidor, então o cookie
  `HttpOnly` é mais simples e seguro, e o logout invalida a sessão de verdade.
- **CSRF ativado**, **troca do ID de sessão no login**, **respostas 401/403 em JSON**,
  **mensagem de erro genérica no login**, **BCrypt** para as senhas.
- **Negar por padrão**: qualquer rota nova em `/api/**` fica bloqueada até ser liberada em `SecurityConfig`.
- **Admin inicial só quando a tabela está vazia**; sem as variáveis, a aplicação não sobe.

### Etapa 2

- **Testcontainers (PostgreSQL real) em vez de H2**: o H2 só imita o PostgreSQL.
- **Dinheiro em `BigDecimal` / `NUMERIC(12,2)`**; valores com mais de 2 casas são rejeitados.
- **Regras repetidas no banco** (`CHECK`/`UNIQUE`) como última linha de defesa.
- **DTOs separados para admin e público**: impossível vazar dados internos por descuido.
- **Rascunho responde 404 na vitrine**; **slug estável** ao editar o nome.
- **Arquivos de imagem x transação**: removidos do disco só depois do commit.

### Etapa 3 (Alma Forma)

- **Campos de dropshipping removidos** (custo digitado, fornecedor, link e SKU do fornecedor),
  pela migração V3. O custo passou a ser calculado por variante.
- **Embalagem é um campo por produto** (uma caixa de abajur custa diferente de um saquinho).
- **% de falhas só sobre a impressão** (energia + material + hora-máquina): é o que se perde
  quando uma impressão falha. Mão de obra, embalagem e componentes não entram.
- **Preço sugerido usa margem + imposto + taxa** no divisor; a soma precisa ficar abaixo de 100%
  (validado na API e por `CHECK` no banco).
- **Cada item do custo é arredondado para centavos** e o total é a soma dos itens arredondados,
  para o detalhamento sempre fechar com o total.
- **Preço de venda continua por produto**; custo, margem, preço sugerido e estoque são por variante.
- **Cadastro de filamentos** (preço/kg e estoque em gramas, com 2 casas): necessário para o
  custo do material e para descontar o filamento na produção.
- **Produção trava as linhas dos filamentos** (`SELECT ... FOR UPDATE`) e faz tudo numa transação:
  duas produções simultâneas não gastam o mesmo filamento duas vezes, e se faltar qualquer
  filamento nada é alterado. Um `CHECK` no banco impede estoque negativo.
- **Publicar exige ao menos 1 variante**; o limite de 3 é cobrado ao criar a variante.
- **Variante exige o filamento de todas as peças** ao ser criada/editada, para o custo e a
  produção nunca usarem dados incompletos sem aviso.
- **Volume de impressão nas configurações** (não em variável de ambiente), para poder trocar de
  impressora pelo painel. A conferência é eixo a eixo, na orientação cadastrada.
- **Tempo da fila é a soma simples** (tempo de impressão + montagem × quantidade): estimativa
  conservadora, já que várias peças pequenas podem dividir a mesma mesa.
- **Estoque público só como disponível/esgotado** em `EM_ESTOQUE`; em `SOB_ENCOMENDA`, nada.
- **Configurações numa tabela de linha única** (`id = 1`, garantido por `CHECK`).
- **Seed só no perfil `dev`** e só com o banco sem produtos.

### Etapa 2B (encomendas personalizadas)

- **Custo por estimativa no orçamento**: encomendas fora do catálogo não têm peças cadastradas,
  então o admin informa tempos, filamentos e custos estimados; a fórmula é a mesma dos produtos.
- **`SINAL_PAGO` passa sozinho para `NA_FILA`** ao criar o item na fila.
- **Sinal padrão de 50%** (configurável), porque peças personalizadas não podem ser revendidas.
- **Item da fila aponta para uma variante OU para uma encomenda** (um `CHECK` garante exatamente
  um dos dois; um índice único impede a mesma encomenda duas vezes na fila).
- **Imagens de referência não são públicas**: podem ser fotos pessoais do cliente. Ficam em
  `encomendas/` no armazenamento, e só a subpasta `produtos/` é servida em `/imagens/`. O admin
  as vê por rota com login.
- **IP não é gravado no banco** (dado pessoal, LGPD): o limite por IP é contado em memória. Ele
  zera ao reiniciar e não é compartilhado entre instâncias, o que é aceitável para um único servidor.
  O limite por e-mail usa o banco.
- **Campo isca finge sucesso** em vez de responder erro.
- **Notificações depois do commit**, para nunca avisar algo que não foi gravado.
- **Datas de validade no fuso de São Paulo**, e não no do servidor (que pode estar em UTC).

### Etapa 3A (painel administrativo)

- **Estoque mínimo por filamento** (migração V5, padrão 250 g), porque cores muito usadas
  precisam de mais folga.
- **"Pedidos aguardando" no Início = encomendas aguardando o cliente** (ORÇADA, APROVADA, AGUARDANDO
  SINAL), até os pedidos existirem (etapa 4).
- **Back-end ganhou o necessário para o painel:**
  - `?busca=` em `/api/admin/produtos` (nome, slug e SKU; `%` e `_` são procurados literalmente);
  - vários `?status=` em `/api/admin/encomendas`;
  - `estoqueMinimoGramas` e `abaixoDoMinimo` nos filamentos;
  - cabeçalho **Content-Security-Policy** em todas as respostas;
  - `/admin` e `/admin/` levam ao painel.
- **Telas separadas (uma página HTML por tela)** em vez de aplicação de página única: mais simples
  sem framework, e o botão "voltar" do navegador funciona naturalmente. Menu e topo são montados
  por `layout.js`, para não repetir HTML.
- **Reordenar a fila por botões ↑ ↓** em vez de arrastar e soltar: funciona igual no celular.
- **Confirmações com `window.confirm`** antes de excluir, cancelar, recusar e marcar sinal pago.
- **Produção lista até 100 produtos** nos seletores de variante. Basta para o catálogo atual;
  se crescer, troque por busca.

### Etapa 3B (vitrine)

- **Visual neutro e terroso**, escolhido por você quando perguntei sobre o conflito com a direção
  anterior (preto e roxo). As referências continuam em `referencias/`.
- **Da estrutura de referência, só o que não precisa de back-end novo:** faixa de avisos, selos,
  aviso sobre as linhas da impressão, rodapé com perguntas frequentes e cuidados com calor.
  Categorias por nicho, tamanhos, foto por cor e avaliações ficam para depois.
- **Conferência do carrinho no servidor** (`POST /api/carrinho/conferir`): não grava nada; só lê o
  banco. Mesma resposta para SKU inexistente e produto em rascunho, para não revelar o que não
  está à venda.
- **Produto em estoque com estoque zero não pode ser comprado** (cor desabilitada e item
  indisponível no carrinho). Sob encomenda pode sempre, com o prazo informado.
- **Cards mostram as cores** (só os nomes das variantes, sem estoque), como pedia a referência.
- **A encomenda aceita o produto base pelo slug**, porque a vitrine não conhece IDs.
- **O link de acompanhamento** que o painel mostra agora aponta para `/acompanhar.html?token=…`.
- **Saiu o redirecionamento provisório** da raiz para o painel: a raiz agora é a vitrine.
- **CSS próprio, sem framework** (o Tabler fica só no painel), para a vitrine ficar leve.

### Etapa 4 (checkout e pedidos)

- **Status do pedido:** `AGUARDANDO_PAGAMENTO → PAGO → EM_PRODUCAO → PRONTO_PARA_ENVIO → ENVIADO →
  ENTREGUE`. De `PAGO` dá para ir direto a `PRONTO_PARA_ENVIO` (pedido só com pronta entrega).
  `CANCELADO` vale de qualquer status antes de `ENVIADO`. Toda mudança fica no histórico, com
  autor (`cliente`, `sistema` ou o e-mail do admin) e observação opcional.
- **Frete fixo nas Configurações** (padrão R$ 25,00 e 7 dias úteis), como você escolheu, até o
  Melhor Envio entrar. O admin pode ajustar valor e prazo de um pedido enquanto ele aguarda
  pagamento; total e data são recalculados.
- **Data estimada em dias úteis** (segunda a sexta), contados a partir da criação do pedido: o
  maior prazo entre os itens (sob encomenda usa o prazo do produto; pronta entrega usa o *preparo
  da pronta entrega*, padrão 1 dia) + o prazo do frete. **Feriados não são descontados.**
- **Reserva de estoque na mesma transação do pedido**, com um `UPDATE … WHERE estoque >= quantidade`
  atômico: em duas compras simultâneas da última peça, só uma consegue (há teste para isso). Se
  algum item falhar, nada é gravado.
- **Pedido não pago é cancelado sozinho** depois do *prazo para pagar* (padrão 30 minutos,
  configurável de 5 minutos a 7 dias), e a reserva volta ao estoque. Uma tarefa agendada confere
  a cada minuto; cada pedido é cancelado na sua própria transação, com a linha travada, para não
  brigar com o admin marcando o mesmo pedido como pago. (Etapa 6: com o pagamento online, o padrão
  de 30 minutos volta a fazer sentido; sem Access Token, use um prazo maior, como 1440 minutos.)
- **Mudanças de status travam a linha do pedido** (`SELECT … FOR UPDATE`), então dois cliques ao
  mesmo tempo não aplicam a mesma mudança duas vezes.
- **Sob encomenda não reserva nada:** ao virar `PAGO`, cada item entra no fim da fila com origem
  `PEDIDO`. Cancelar tira esses itens da fila; `PRONTO_PARA_ENVIO` também.
- **O pedido guarda uma cópia** do nome do produto, da cor, do SKU, do preço e do prazo de cada
  item. Mudar ou excluir o produto depois não altera pedidos antigos.
- **CEP pelo back-end (ViaCEP)**, com 3 s de limite. Cidade e UF oficiais substituem as digitadas.
  CEP inexistente é recusado; se o serviço estiver fora, o pedido aceita o que foi digitado, para
  a loja não parar de vender.
- **Proteção contra abuso** (você pediu): no máximo 5 pedidos por IP por hora e 3 por e-mail por
  dia (configuráveis em `application.properties`), além do campo isca invisível, que finge sucesso
  para robôs.
- **Funil sem dados pessoais:** só uma contagem por dia e etapa (produto visto, adicionou ao
  carrinho, iniciou o checkout, pedido criado, pedido pago). Sem IP, cookie ou identificador. As
  duas últimas etapas só o servidor conta; o checkout é contado uma vez por sessão do navegador.
- **Textos provisórios:** a mensagem *"Vamos enviar os dados para pagamento…"* valeu até o
  pagamento real (etapa 6). Hoje ela só aparece quando o Mercado Pago não está configurado.

### Etapa 5 (frete com Melhor Envio)

- **Token, CEP de origem e ambiente em variáveis de ambiente**; começa no **sandbox**
  (`MELHOR_ENVIO_SANDBOX=true` é o padrão). O Melhor Envio exige o nome da aplicação e um e-mail
  técnico no `User-Agent`, por isso existe `MELHOR_ENVIO_CONTATO`.
- **Peso e medidas do produto embalado** são campos do produto (migração V7), opcionais no cadastro,
  mas **obrigatórios para vender**: sem eles, cotação e pedido são recusados.
- **Uma caixa só, pela regra de empilhar** (ver *Frete*), mandada como um único "produto" ao Melhor
  Envio. Deixar o Melhor Envio montar os volumes daria caixas que você não usa.
- **Valor dos produtos declarado como seguro** (você escolheu): frete um pouco mais caro, mas
  extravio e avaria são cobertos pelo valor real.
- **Prazo = maior prazo de produção + frete**, mantendo o preparo da pronta entrega (você escolheu).
- **Tabela de reserva por região** (você escolheu), editável no painel; nasce com o antigo frete fixo
  (R$ 25,00 / 7 dias) em todas as regiões, que **saiu das Configurações**. A região vem das faixas de
  CEP dos Correios, para a reserva funcionar mesmo com ViaCEP e Melhor Envio fora do ar.
- **Reserva também quando o Melhor Envio responde, mas nenhuma transportadora atende** o CEP, ou o
  token é recusado (o log avisa para trocar o token): o checkout nunca trava.
- **Frete grátis só na opção mais barata** (você escolheu), desligado por padrão, valor configurável
  no painel (padrão R$ 200,00 quando ligado). Vale também para a reserva.
- **Cache em memória** (como o limite por IP): 10 minutos, até 2000 cotações, zera ao reiniciar.
  Sem biblioteca nova.
- **Recálculo no pedido pelo código da opção**: o servidor cota de novo antes de reservar o estoque
  (nenhuma linha fica travada durante a chamada HTTP). Opção sumida = 409, e o checkout cota de novo.
- **Itens identificados pelo SKU** em `/api/frete/cotar`, como no carrinho e no pedido (a vitrine não
  conhece IDs de variante).
- **O pedido guarda serviço, código, origem do frete (Melhor Envio, reserva ou ajuste manual), se foi
  grátis e a caixa usada**, para emitir a etiqueta à mão com os mesmos dados. Pedidos antigos ficam
  como *"Frete fixo"*, sem caixa. Ajustar o frete no painel marca a origem como manual.
- **Simulador do Melhor Envio nos testes**: um servidor HTTP do próprio JDK numa porta local
  (`MelhorEnvioSimulado`). O cliente real é usado de ponta a ponta (cabeçalhos, JSON, tempo limite).

### Etapa 6 (pagamento com Pix e cartão)

- **Mercado Pago com Checkout Pro** (você escolheu), atrás da interface `GatewayPagamento`. Trocar de
  gateway = nova implementação e nova rota de webhook, se o formato for outro; o resto não muda. A
  implementação começa em **modo de testes** (`MERCADO_PAGO_TESTE=true`).
- **Sem SDK do Mercado Pago:** a API é chamada com o cliente HTTP do Spring, como o Melhor Envio, e a
  assinatura do webhook é conferida com HMAC do próprio Java. Nenhuma dependência nova.
- **Cobrança separada do pedido** (tabela `cobrancas`, migração V8): um pedido pode ter várias
  tentativas (trocou de Pix para cartão, recusou e tentou de novo). Cada uma guarda só o ID da
  página, o ID do pagamento, o status, o motivo dado pelo gateway e o valor. Um `CHECK` liga cada
  cobrança a um pedido **ou** a uma encomenda, e um índice único impede o mesmo pagamento em duas.
- **Nunca confiar no aviso:** webhook e volta do cliente só dizem qual pagamento consultar; status,
  valor e referência vêm de `GET /v1/payments/{id}`. Por isso a notificação não precisa de CSRF e
  a conferência na volta é segura.
- **Ordem das travas igual em toda a aplicação:** pedido (ou encomenda) e depois a cobrança. As
  chamadas ao gateway ficam fora das transações.
- **Valor divergente não libera** e vira alerta. O valor é comparado com o cobrado **e** com o total
  atual do pedido: se o admin ajustar o frete, a página antiga é cancelada e, se for paga mesmo assim,
  cai como divergente.
- **Pago depois do cancelamento: registrar e alertar** (você escolheu). O pedido continua cancelado
  (o estoque pode já ter sido vendido) e o Início do painel mostra o alerta até o reembolso ser
  registrado. Para diminuir o risco, a página de pagamento vence junto com a reserva.
- **Sinal logo após aprovar** (você escolheu): `APROVADA_PELO_CLIENTE → AGUARDANDO_SINAL` é
  automático, pelo `sistema`. O admin ainda pode marcar o sinal (ou o pedido) como pago à mão, para
  pagamentos feitos por fora; isso cancela as páginas em aberto.
- **Parcelas configuráveis no painel** (você escolheu), padrão 1 (à vista). Quem paga os juros é
  definido na conta do Mercado Pago.
- **O checkout leva à página do pedido, e não direto ao Mercado Pago:** o cliente vê e guarda o link
  do pedido antes de sair da loja (ainda não mandamos e-mail). A página do Mercado Pago já fica
  criada, então o botão *Pagar* abre na hora.
- **Referência aleatória** (`external_reference`), e não o ID do pedido: o Mercado Pago não fica
  sabendo quantos pedidos a loja tem. O token do pedido vai na URL de volta (é para lá que o cliente
  volta), como já acontecia no link de acompanhamento.
- **Simulador do Mercado Pago nos testes** (`MercadoPagoSimulado`), no mesmo modelo do Melhor Envio.

**O que assumi sem conseguir confirmar na documentação** (confira na primeira compra de teste):

1. **Pix é o tipo `bank_transfer`** e boleto/lotérica são `ticket`/`atm` em
   `payment_methods.excluded_payment_types`. A página de exclusão de meios só cita `ticket` como
   exemplo e manda consultar `/v1/payment_methods`.
2. **Em modo de testes, o cliente vai para `sandbox_init_point`** (e para `init_point` em
   produção). A documentação atual fala em contas e credenciais de teste, mas não deixa claro qual
   dos dois links usar. Se o `sandbox_init_point` não vier, o código usa o `init_point`.
3. **`date_of_expiration` na preferência vale para o Pix**, e o mínimo de 30 minutos do Pix vale
   também no Checkout Pro (a regra dos 30 minutos está na página do Pix pela API de pagamentos).
4. **`auto_return` só é aceito com URL HTTPS** (como a `notification_url`). Por isso, em `localhost`
   o cliente volta clicando no botão da página do Mercado Pago.
5. **Lista de status do pagamento** (`approved`, `pending`, `authorized`, `in_process`,
   `in_mediation`, `rejected`, `cancelled`, `refunded`, `charged_back`) e `cancelled` com
   `status_detail = expired` para o Pix vencido. A referência da API não lista os status nas páginas
   que consegui ler; veio da página de status do Checkout API.
6. **Montagem da assinatura do webhook** (`id:…;request-id:…;ts:…;`, HMAC-SHA256 em hexadecimal,
   partes ausentes omitidas, `data.id` em minúsculas). A página em português só mostra o uso pelos
   SDKs; o formato veio das versões em outros idiomas e do comportamento conhecido do SDK.
7. **Sem tolerância de horário no `ts` da assinatura:** a documentação sugere, mas não diz se `ts` vem
   em segundos ou milissegundos, nem se muda nos reenvios. Repetir um aviso antigo não causa dano,
   porque o status vem sempre da API.
8. **`X-Idempotency-Key` na criação da preferência:** a documentação o exige na criação de
   pagamentos; aqui ele vai também na preferência, por segurança (deve ser ignorado se não for usado).
9. **`transaction_amount` é o valor cobrado do item** (sem juros do parcelamento). Se o Mercado Pago
   devolver o valor com juros quando o cliente parcelar, a cobrança vira DIVERGENTE e é preciso ajustar
   a regra (ex.: comparar `transaction_details` ou aceitar valor maior).

### Etapa 7 (chat de atendimento)

- **Contrato conferido no código do agente** (cópia de `/home/teste/atendimento` sem `venv`, `dados` e
  chaves), e não só no documento do projeto. As diferenças estão em *Chat de atendimento*.
- **Conversa anônima com token** (você escolheu), como os links de pedido e encomenda: o histórico continua
  entre páginas e dias. Abrir uma conversa nova não fura o limite, porque o do IP segura.
- **Limites de 20 perguntas por hora por conversa e 30 por IP** (você escolheu), configuráveis em
  `loja.chat.*`. O agente tem os dele (10 chamadas ao Claude por usuário por dia e US$ 5 por mês).
- **Posição na fila estimada no site** (você escolheu), sem mudar o agente: conta só para mais (ver
  *Chat de atendimento*). Se o agente passar a devolver a posição, basta trocar a estimativa.
- **Histórico apagado após 90 dias sem pergunta nova** (você escolheu): o texto pode ter dados pessoais.
- **A pergunta é gravada antes de ir ao agente**, e a chamada fica fora da transação. Se o agente recusar,
  ela fica como `FALHOU` com o motivo (dá para ver depois o que ficou sem resposta).
- **Só 2 trocas vão de histórico**, porque o agente usa só as 2 últimas; mandar mais seria só mais dado
  pessoal trafegando. A mensagem fixa de indisponível não entra no histórico.
- **Uma consulta logo depois do envio:** respostas da FAQ saem prontas no agente e voltam já no POST.
- **Falha na consulta não derruba a pergunta:** se o agente não responder num GET, a pergunta continua
  pendente e a página tenta de novo. Só 404 do agente, `erro` ou mais de 30 min (a validade dos resultados
  lá) viram falha.
- **Rota extra `GET /api/chat/conversas/{token}`**, para a janela reabrir com as mensagens em outra página.
  Não estava no pedido, mas sem ela a conversa sumiria da tela a cada troca de página.
- **Uma pergunta por vez na janela:** a fila do agente é pequena (5) e tem 1 worker.
- **Simulador do agente nos testes** (`AgenteSimulado`), no mesmo modelo do Melhor Envio: servidor HTTP do JDK
  com o contrato do agente real (chave, 202/429/401/404, resultados por ID, demora).

### Etapa 8 (preparo para produção)

- **SDK oficial da AWS para o S3** (você escolheu), e não assinatura própria: a assinatura SigV4 é fácil de
  errar, e o SDK é mantido pela AWS. Versão 2.55.16 (de 13/10/2026), sem os clientes HTTP Apache e Netty: usa
  o do JDK. Checksums só quando exigidos, porque os padrões novos do SDK não são aceitos por todos os
  compatíveis (R2, B2).
- **Fotos de produtos pela URL pública do bucket** (você escolheu): sem gastar banda do servidor. Por isso o
  endereço do bucket entra no `img-src` da CSP.
- **Dois buckets (público e privado)**, e não um com pastas, porque o R2 e outros só tornam público o
  bucket inteiro: as imagens dos clientes nunca podem ficar acessíveis.
- **Migração pela própria aplicação** (`scripts/migrar-imagens.sh`, que liga uma rotina e encerra), e não um
  script à parte: usa as mesmas chaves do banco e o mesmo cliente S3 da produção.
- **Testes do S3 com o Adobe S3Mock** em Docker. O plano era o MinIO, mas a imagem dele deixou de ser
  pública no Docker Hub.
- **Bloqueio do login em memória**, como os outros limites (uma instância só). Conta e-mail e IP
  separados: o e-mail protege uma conta contra muitos IPs, o IP protege contra um robô testando muitos e-mails.
- **Senha atual errada na troca conta como tentativa de login**, senão a troca viraria uma porta para
  adivinhar a senha.
- **Dados da empresa nas Configurações do painel** (você escolheu), e não em variáveis de ambiente:
  migração V10, rota própria (`PUT /api/admin/configuracoes/empresa`) para não mexer no formulário de custos.
- **CNPJ alfanumérico aceito** (formato da Receita a partir de julho de 2026), com o mesmo cálculo do dígito.
- **Anonimizar, e não apagar** (você escolheu): pedidos e encomendas ficam para a contabilidade, sem dados
  pessoais. É recusada com algo em andamento. O registro do atendimento não guarda o e-mail.
- **Páginas legais em HTML estático**, com os dados da empresa preenchidos pela API: o texto pode ser
  editado depois da revisão jurídica sem mexer em JavaScript. Ficam com o aviso de rascunho até a revisão.
- **Perfil `prod` que se recusa a subir** sem HTTPS na URL pública e sem cookie seguro: melhor falhar no
  deploy do que vender assim.
- **Testes fora do `docker build`** (`-DskipTests`): eles precisam de Docker (Testcontainers), que não
  existe dentro do build. Rode `./mvnw test` antes de publicar.
- **Backup com `pg_dump` em contêiner** quando não há `pg_dump` instalado (o caso do Windows): mesma versão
  do servidor (17). Restauração num banco novo por padrão, para nunca apagar a loja por engano.

### Etapa 9 (preparo para marketplaces)

- **Sem integração com as APIs dos marketplaces** (você pediu): só cálculo, planilhas e conferência.
- **Preço digitado por produto** (você escolheu), e não calculado sempre: um preço que mudasse sozinho a cada
  mudança de custo atrapalharia os anúncios. Sem preço digitado, vale o sugerido, e a tela mostra os dois.
- **Preço por produto, como no site**, e não por variante. Sem preço digitado, vale o **maior** sugerido entre
  as variantes, para nenhuma cor vender abaixo da margem alvo.
- **A "% de taxa" das Configurações virou o canal Site** (você escolheu): a migração V11 copiou o valor (5%) e
  apagou a coluna. O preço sugerido de produtos e encomendas usa a comissão e a taxa fixa do site. Um lugar só
  para editar.
- **Margem real inclui o imposto** (preço − comissão − taxa fixa − imposto − custo). A margem antiga (preço −
  custo) continua nas abas Dados e Custo, sem mudança.
- **Soma dos percentuais conferida pela aplicação**: margem alvo + imposto + comissão de cada canal abaixo de
  100%, ao salvar as Configurações e os canais. Um `CHECK` não enxerga duas tabelas; no banco ficou só
  margem + imposto < 100 e comissão < 100.
- **Sob encomenda com estoque fixo nos canais** (você escolheu), padrão 10, configurável. O prazo de produção
  vai como dias de preparo (*Cross-Docking*).
- **Layout reconstruído do Bling** (você escolheu): a *Tabela modelo* só sai de uma conta logada. Conferi na
  ajuda do Bling, em 29/10/2026, as colunas B (Código), AJ (Código Pai) e AR (URL Imagens Externas), o formato
  `Cor:Valor` das variações, o `|` entre imagens, o limite de 1.000 produtos e que as colunas não podem ser
  apagadas. As outras colunas seguem o layout padrão conhecido e batem com essas três posições.
- **Preços por canal num CSV à parte**: a planilha de produtos do Bling tem um preço só, e a de vínculo
  multiloja exige o ID interno do Bling.
- **Código do pai `AF-<id>`**: o produto não tem SKU próprio, e o ID nunca muda (o nome e o slug podem mudar).
- **Só produtos publicados** na exportação: rascunho não está à venda.
- **Estoque por SKU em JSON**, sem tela no painel por enquanto (você pediu o endpoint).

**O que assumi sem conseguir confirmar** (confira na primeira importação, com *Validar*):

1. Os nomes e a ordem das colunas além de B, AJ e AR. Se o Bling acusar coluna fora do lugar, exporte a
   *Tabela modelo* da sua conta, salve em `referencias/` e eu acerto o layout.
2. **UTF-8 sem BOM**, `;` e decimais com vírgula. Se os acentos aparecerem trocados no Bling, o arquivo
   precisa de outra codificação (ex.: ISO-8859-1).
3. Valores aceitos: `UN`, Origem `0`, Situação `Ativo`, e Marca livre (sem cadastro prévio).
4. Imagens: o Bling baixa pela URL, então em `localhost` elas não chegam. Use em produção, com o S3. Alguns
   marketplaces não aceitam WEBP.

### Dependências e por que cada uma existe

| Dependência                     | Motivo                                                       |
|---------------------------------|--------------------------------------------------------------|
| `spring-boot-starter-webmvc`    | API REST + servidor embutido + arquivos estáticos            |
| `spring-boot-starter-security`  | Login, sessão, BCrypt, CSRF, proteção de rotas               |
| `spring-boot-starter-data-jpa`  | Camadas `repository`/`model`                                 |
| `spring-boot-starter-validation`| Validação declarativa dos dados (`@NotBlank`, `@DecimalMin`...) |
| `spring-boot-starter-flyway`    | Migrações do banco                                           |
| `flyway-database-postgresql`    | Exigido pelo Flyway 10+ para suportar PostgreSQL             |
| `postgresql`                    | Driver JDBC                                                  |
| `spring-boot-starter-webmvc-test` (teste)   | JUnit 5, AssertJ, MockMvc                        |
| `spring-boot-starter-security-test` (teste) | Simular admin logado e token CSRF nos testes     |
| `spring-boot-testcontainers` (teste)        | Liga o contêiner do PostgreSQL ao Spring automaticamente |
| `testcontainers-postgresql` (teste)         | Sobe o PostgreSQL em Docker durante os testes    |
| `software.amazon.awssdk:s3` + `url-connection-client` | Imagens em serviço compatível com S3 (etapa 8), com o cliente HTTP do JDK |

As etapas 3, 2B, 4, 5, 6, 7 e 9 não adicionaram nenhuma dependência Java; a 8 adicionou só o SDK do S3. O painel (3A) usa o **Tabler 1.6.1
(MIT)**, copiado para `static/admin/vendor/` (CSS e JS já compilados, sem Node.js nem etapa de build).

## Pendências conhecidas

- Itens abertos da *Revisão de segurança* (EXIF das fotos, sessões depois da troca de senha, limite no CEP e
  no frete, sessões anônimas, 2FA, varredura de dependências) e o *Checklist de pré-lançamento*.
- Prazo automático para anonimizar pedidos antigos (hoje só a pedido do cliente), depois que o contador
  definir o prazo de guarda.
- Ajuste manual do estoque de peças prontas de uma variante (hoje a produção soma e os pedidos
  reservam/devolvem; não há ajuste avulso).
- Histórico de produções (hoje o registro só altera estoques, sem guardar quem/quando).
- Licenças livres: muitas (ex.: Creative Commons **NC**) **proíbem uso comercial**, e outras
  (ex.: **BY**) exigem crédito visível ao autor. Hoje origem e crédito são só internos; confira
  a licença antes de vender e decida se o crédito deve aparecer na vitrine.
- **Fazer uma compra de teste completa no Mercado Pago** (Pix e cartão APRO/OTHE) antes de trocar
  para produção, conferindo os itens de *O que assumi* da etapa 6.
- Reembolso pela API do Mercado Pago (hoje é feito no painel dele e só registrado na loja).
- Rotina que confere sozinha as cobranças pendentes no Mercado Pago (hoje dependem do webhook ou da
  volta do cliente; em `localhost`, sem túnel, só da volta).
- Prazo para pagar de 30 minutos x Pix: o código Pix vale no mínimo 30 minutos, então um Pix gerado
  perto do fim da reserva pode ser pago depois dela (vira o alerta de *pago depois do cancelamento*).
- **Preencher peso e medidas da embalagem de todos os produtos** antes de abrir a loja (os já
  cadastrados não têm; sem eles o produto não pode ser comprado).
- Limite por IP na cotação de frete (hoje só o cache protege a cota do Melhor Envio contra abuso).
- Medidas mínimas das transportadoras (ex.: Correios 16 × 11 × 2 cm): a caixa vai como cadastrada.
- Feriados no cálculo da data estimada de entrega.
- Avisar o cliente por e-mail ou WhatsApp quando o pedido muda de status (hoje ele acompanha pelo
  link).
- **Atrás de um proxy reverso** (Nginx, Cloudflare, plataforma de hospedagem), o IP que chega à
  aplicação é o do proxy, e o limite por IP valeria para todos os clientes juntos. Ao publicar,
  configure `server.forward-headers-strategy=native` (ou `framework`) **somente se** o proxy for
  confiável e sobrescrever o `X-Forwarded-For`. Sem proxy, não ative: o cliente poderia forjar o IP.
- E-mail real no lugar do `NotificadorLog`.
- **Túnel da Cloudflare até o agente** (sem ele, a loja na nuvem não alcança o `127.0.0.1:8000` do servidor
  de casa) e preencher `AGENTE_URL`/`AGENTE_KEY`.
- No agente: preencher `NOME_LOJA` e `CONTATO_HUMANO` (a mensagem fixa de indisponível mostra o contato) e
  o `faq.yaml`.
- Tela no painel para ver as conversas do chat e as perguntas que ficaram sem resposta (hoje só no banco).
- Posição exata na fila: exigiria o agente devolver a posição no `GET /perguntas/{id}`.
- **Conferir o CSV na primeira importação do Bling** (ver *O que assumi* da etapa 9) e as **tarifas reais** do
  Mercado Livre e da Shopee no painel.
- Integração direta com as APIs do Bling e dos marketplaces (pedidos e estoque sincronizados sozinhos). Hoje a
  conferência é manual, por `GET /api/admin/estoque`.
- Tela no painel para o estoque por SKU (hoje só o endpoint).
- Taxa fixa do Mercado Livre por faixa de preço (hoje é um valor só por canal).
- NCM por produto, para a nota fiscal no Bling.
- A fila do agente é em memória: se ele reiniciar, as perguntas pendentes se perdem (o chat mostra *"se
  perdeu"* e o botão de tentar de novo).
