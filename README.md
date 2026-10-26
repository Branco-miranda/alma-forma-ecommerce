# Alma Forma — back-end

Back-end da **Alma Forma**, loja virtual de produtos impressos em 3D numa Bambu Lab A1 mini (sem
AMS: uma cor por peça; produtos coloridos são montados com peças encaixadas).

- **Etapa 1:** projeto Spring Boot, PostgreSQL com Flyway, login do administrador.
- **Etapa 2:** produtos, imagens, rotas do admin e rotas públicas da vitrine.
- **Etapa 3:** peças, variantes de cor, filamentos, custo calculado, produção, fila e configurações.
- Painel administrativo e vitrine (telas) ainda não foram feitos.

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

## Endpoints

### Públicos (sem login)

| Método | Rota                                | Descrição |
|--------|-------------------------------------|-----------|
| GET    | `/api/saude`                        | 200 `{"status":"ok"}` |
| GET    | `/api/loja`                         | `{"nome": "Alma Forma"}` (vem de `LOJA_NOME`) |
| GET    | `/api/produtos?pagina=0&tamanho=20` | Só `PUBLICADO`, mais recentes primeiro; tamanho máximo 100 |
| GET    | `/api/produtos/{slug}`              | Detalhe com variantes; rascunho ou inexistente → 404 |
| GET    | `/api/auth/csrf`                    | `{cabecalho, token}` do token CSRF |
| POST   | `/api/auth/login`                   | Corpo `{"email","senha"}`; 200 ou 401 (exige CSRF) |

**A API pública nunca mostra** custo, margem, observações de preparo, origem/licença do modelo,
peças, filamentos ou componentes. Do estoque:

- `EM_ESTOQUE`: cada variante mostra só `"disponivel": true/false` (tem ou não peça pronta),
  **sem a quantidade**;
- `SOB_ENCOMENDA`: nada de estoque; aparece `prazoProducaoDias`.

### Admin (exigem login; POST/PUT/DELETE exigem também o cabeçalho CSRF)

**Sessão:** `POST /api/auth/logout` (204) e `GET /api/admin/eu` (admin logado).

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
| GET/PUT | `/api/admin/configuracoes`           | Parâmetros de custo e volume de impressão |

### Imagens dos produtos

`POST /api/admin/produtos/{id}/imagens` (multipart, campo `arquivo`), `DELETE .../imagens/{imagemId}`,
`PUT .../imagens/{imagemId}/principal` e `PUT .../imagens/ordem` (`{"imagemIds": [...]}`).

- Aceita só **JPEG, PNG e WEBP**, até 5 MB cada (configurável) e no máximo 10 por produto.
  O formato é conferido pelos **primeiros bytes do arquivo**. Formato inválido → 415; grande demais → 413.
- A primeira imagem vira a principal; removendo a principal, a próxima da ordem assume.

> ⚠️ **Em produção será preciso trocar o armazenamento de imagens.** A implementação atual
> (`ArmazenamentoLocalImagens`) grava as fotos no disco do servidor. Em boa parte das hospedagens
> (contêineres, PaaS como Render, Railway, Heroku, Fly.io) **o disco é apagado a cada deploy ou
> reinício**, e as fotos sumiriam. Crie outra implementação de `ArmazenamentoImagens` (ex.: Amazon
> S3, Cloudflare R2, Backblaze B2) antes de ir para produção. Nenhum service, controller ou tabela
> precisa mudar.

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

preço sugerido = custo total / (1 − (margem alvo + % imposto + % taxa) / 100)
margem         = preço de venda − custo total (em R$ e em % do preço de venda)
```

Exemplo (o mesmo dos testes): 2 h de impressão, 20 min de montagem, 40 g de PLA, embalagem
R$ 3,00 e 4 ímãs de R$ 0,50, com hora-máquina R$ 2,00, mão de obra R$ 30,00/h, falhas 10%,
imposto 6%, taxa 4% e margem 30% → custo **R$ 24,39** e preço sugerido **R$ 40,65**.

Configurações iniciais (migração V3): **80 W**, **kWh R$ 0,90**, volume **180 × 180 × 180 mm**
(A1 mini). Os demais — hora-máquina R$ 1,50, mão de obra R$ 20,00/h, falhas 10%, imposto 6%,
taxa 5%, margem 30% — são **valores de exemplo**: ajuste em `PUT /api/admin/configuracoes`.

## Estrutura

```
src/main/java/br/com/loja/
├── controller/        # HTTP: recebe requisições, devolve JSON, traduz erros (TratadorDeErros)
├── dto/               # Formatos de entrada e saída da API (separados das entidades)
├── service/           # Regras de negócio; CalculadoraDeCusto; excecao/ = erros de negócio
├── repository/        # Acesso ao banco (Spring Data JPA)
├── model/             # Entidades e valores calculados (Margem, CustoProducao)
├── armazenamento/     # Interface de armazenamento de imagens + implementação em disco local
└── config/            # Segurança, imagens, admin inicial e seed do perfil dev
src/main/resources/
├── application.properties
├── db/migration/      # Migrações Flyway (V1, V2, V3...) — nunca edite uma já aplicada
└── static/            # Front-end (HTML/CSS/JS) — ainda vazio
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

A etapa 3 não adicionou nenhuma dependência.

## Pendências conhecidas

- **Trocar o armazenamento de imagens por um externo antes de ir para produção.**
- Limitar tentativas de login (proteção contra força bruta) antes de ir para produção.
- Endpoint para o admin trocar a própria senha.
- Ajuste manual do estoque de peças prontas de uma variante (hoje só a produção soma; a baixa
  virá com os pedidos).
- Histórico de produções (hoje o registro só altera estoques, sem guardar quem/quando).
- Licenças livres: muitas (ex.: Creative Commons **NC**) **proíbem uso comercial**, e outras
  (ex.: **BY**) exigem crédito visível ao autor. Hoje origem e crédito são só internos; confira
  a licença antes de vender e decida se o crédito deve aparecer na vitrine.
- Frete (Melhor Envio) e pagamento (Pix e cartão via gateway) virão em etapas futuras.
