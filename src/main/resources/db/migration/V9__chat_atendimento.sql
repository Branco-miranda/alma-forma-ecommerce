-- Chat de atendimento da vitrine. O navegador fala só com a loja; a loja repassa cada pergunta ao agente
-- de IA (outro projeto) e guarda aqui o histórico, que é reenviado ao agente porque o modelo não lembra.
-- Conversas sem mensagem nova há 90 dias são apagadas por uma rotina (o texto pode ter dados pessoais).

-- ===== Conversas =====

-- Uma conversa é anônima (a loja não tem login de cliente): quem tem o token, vê o histórico.
CREATE TABLE chat_conversas (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Token aleatório (256 bits) guardado no navegador do cliente.
    token         VARCHAR(64)              NOT NULL,
    criado_em     TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    -- Última mensagem: é a partir daqui que contam os dias para apagar a conversa.
    atualizado_em TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_chat_conversas_token UNIQUE (token)
);

CREATE INDEX ix_chat_conversas_atualizado ON chat_conversas (atualizado_em);

-- ===== Mensagens =====

-- Cada linha é uma pergunta do cliente e, quando chega, a resposta do agente.
CREATE TABLE chat_mensagens (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    conversa_id   BIGINT                   NOT NULL REFERENCES chat_conversas (id) ON DELETE CASCADE,
    -- Código aleatório usado pelo navegador para consultar a resposta (GET /api/chat/{codigo}).
    codigo        VARCHAR(64)              NOT NULL,
    pergunta      VARCHAR(2000)            NOT NULL,
    resposta      VARCHAR(4000),
    status        VARCHAR(20)              NOT NULL DEFAULT 'ENVIANDO',
    -- Quem respondeu, segundo o agente: respostas prontas (FAQ), o Claude ou a mensagem fixa de indisponível.
    origem        VARCHAR(20),
    -- Por que não houve resposta (só em FALHOU).
    motivo        VARCHAR(30),
    -- ID da pergunta no agente (os resultados expiram lá em 30 minutos).
    agente_id     VARCHAR(64),
    tempo_ms      INTEGER,
    criado_em     TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    -- Quando o agente aceitou a pergunta: a ordem da fila dele, usada para estimar a posição.
    enviada_em    TIMESTAMP WITH TIME ZONE,
    respondida_em TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uk_chat_mensagens_codigo UNIQUE (codigo),
    CONSTRAINT ck_chat_mensagens_status CHECK (status IN ('ENVIANDO', 'NA_FILA', 'PROCESSANDO', 'RESPONDIDA', 'FALHOU')),
    CONSTRAINT ck_chat_mensagens_origem CHECK (origem IS NULL OR origem IN ('FAQ', 'CLAUDE', 'INDISPONIVEL')),
    CONSTRAINT ck_chat_mensagens_motivo CHECK (
        (status = 'FALHOU') = (motivo IS NOT NULL)
        AND (motivo IS NULL OR motivo IN ('FILA_CHEIA', 'AGENTE_FORA_DO_AR', 'ERRO_NO_AGENTE', 'SEM_RESULTADO'))),
    CONSTRAINT ck_chat_mensagens_resposta CHECK ((status = 'RESPONDIDA') = (resposta IS NOT NULL)),
    CONSTRAINT ck_chat_mensagens_tempo CHECK (tempo_ms IS NULL OR tempo_ms >= 0)
);

CREATE INDEX ix_chat_mensagens_conversa ON chat_mensagens (conversa_id, id);
-- Perguntas ainda sem resposta, na ordem em que o agente as aceitou (estimativa da posição na fila).
CREATE INDEX ix_chat_mensagens_pendentes ON chat_mensagens (enviada_em) WHERE status IN ('NA_FILA', 'PROCESSANDO');
