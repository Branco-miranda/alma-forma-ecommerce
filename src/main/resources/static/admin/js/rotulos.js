/** Nomes em português (e cores de etiqueta) para os códigos que vêm da API. */
import {badge} from './dom.js';

export const STATUS_ENCOMENDA = {
    SOLICITADA: ['Solicitada', 'blue'],
    EM_ANALISE: ['Em análise', 'azure'],
    ORCADA: ['Orçada', 'purple'],
    APROVADA_PELO_CLIENTE: ['Aprovada pelo cliente', 'teal'],
    AGUARDANDO_SINAL: ['Aguardando sinal', 'yellow'],
    SINAL_PAGO: ['Sinal pago', 'lime'],
    NA_FILA: ['Na fila', 'cyan'],
    EM_PRODUCAO: ['Em produção', 'orange'],
    PRONTA: ['Pronta', 'green'],
    ENVIADA: ['Enviada', 'indigo'],
    CONCLUIDA: ['Concluída', 'green'],
    RECUSADA: ['Recusada', 'red'],
    CANCELADA: ['Cancelada', 'secondary'],
};

/** Texto do botão que leva a encomenda para cada status. */
export const ACAO_STATUS_ENCOMENDA = {
    EM_ANALISE: 'Colocar em análise',
    APROVADA_PELO_CLIENTE: 'Registrar aprovação do cliente',
    AGUARDANDO_SINAL: 'Aguardar sinal',
    SINAL_PAGO: 'Marcar sinal como pago',
    NA_FILA: 'Colocar na fila',
    EM_PRODUCAO: 'Iniciar produção',
    PRONTA: 'Marcar como pronta',
    ENVIADA: 'Marcar como enviada',
    CONCLUIDA: 'Concluir',
    RECUSADA: 'Recusar',
    CANCELADA: 'Cancelar encomenda',
};

export const STATUS_PEDIDO = {
    AGUARDANDO_PAGAMENTO: ['Aguardando pagamento', 'yellow'],
    PAGO: ['Pago', 'lime'],
    EM_PRODUCAO: ['Em produção', 'orange'],
    PRONTO_PARA_ENVIO: ['Pronto para envio', 'cyan'],
    ENVIADO: ['Enviado', 'indigo'],
    ENTREGUE: ['Entregue', 'green'],
    CANCELADO: ['Cancelado', 'secondary'],
};

export const ACAO_STATUS_PEDIDO = {
    PAGO: 'Marcar como pago',
    EM_PRODUCAO: 'Iniciar produção',
    PRONTO_PARA_ENVIO: 'Pronto para envio',
    ENVIADO: 'Marcar como enviado',
    ENTREGUE: 'Marcar como entregue',
    CANCELADO: 'Cancelar pedido',
};

export const STATUS_COBRANCA = {
    PENDENTE: ['Pendente', 'yellow'],
    EM_ANALISE: ['Em análise', 'azure'],
    APROVADA: ['Aprovada', 'green'],
    RECUSADA: ['Recusada', 'red'],
    EXPIRADA: ['Expirada', 'secondary'],
    CANCELADA: ['Cancelada', 'secondary'],
    DIVERGENTE: ['Valor divergente', 'red'],
    REEMBOLSADA: ['Reembolsada', 'purple'],
    CONTESTADA: ['Contestada', 'orange'],
};

export const ETAPA_FUNIL = {
    PRODUTO_VISTO: 'Produto visto',
    CARRINHO_ADICIONADO: 'Adicionou ao carrinho',
    CHECKOUT_INICIADO: 'Iniciou o checkout',
    PEDIDO_CRIADO: 'Pedido criado',
    PEDIDO_PAGO: 'Pedido pago',
};

export const STATUS_PRODUTO = {
    RASCUNHO: ['Rascunho', 'secondary'],
    PUBLICADO: ['Publicado', 'green'],
};

export const DISPONIBILIDADE = {
    EM_ESTOQUE: 'Em estoque',
    SOB_ENCOMENDA: 'Sob encomenda',
};

export const ORIGEM_FILA = {
    ESTOQUE: ['Estoque', 'blue'],
    ENCOMENDA: ['Encomenda', 'purple'],
    PEDIDO: ['Pedido', 'orange'],
};

export const ORIGEM_MODELO = {
    PROPRIO: 'Próprio',
    LICENCA_LIVRE: 'Licença livre',
    COMPRADO: 'Comprado',
};

export function etiqueta(mapa, codigo) {
    const [texto, cor] = mapa[codigo] || [codigo, 'secondary'];
    return badge(texto, cor);
}
