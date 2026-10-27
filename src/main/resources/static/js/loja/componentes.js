/** Componentes reaproveitados entre páginas da vitrine. */
import {el, imagem, reais, textoDisponibilidade} from './dom.js';

/** Card de produto da grade: foto, nome, preço, disponibilidade e cores. */
export function cardProduto(p) {
    const href = `/produto.html?slug=${encodeURIComponent(p.slug)}`;
    return el('li', {},
        el('article', {class: 'card-produto'},
            el('a', {href},
                imagem(p.imagemPrincipal, p.nome, {tamanho: 400}),
                el('div', {class: 'card-corpo'},
                    el('h3', {class: 'card-nome', texto: p.nome}),
                    el('span', {class: 'card-preco', texto: reais(p.precoVenda)}),
                    el('span', {class: 'card-detalhe', texto: textoDisponibilidade(p.disponibilidade, p.prazoProducaoDias)}),
                    p.cores && p.cores.length
                        ? el('span', {class: 'card-detalhe', texto: `${p.cores.length} cor${p.cores.length > 1 ? 'es' : ''}: ${p.cores.join(', ')}`})
                        : null))));
}

/** O que cada status do pedido significa para o cliente. */
export const STATUS_PEDIDO = {
    AGUARDANDO_PAGAMENTO: ['Aguardando pagamento', 'Vamos enviar os dados para pagamento. Assim que for confirmado, seu pedido segue.'],
    PAGO: ['Pagamento confirmado', 'Recebemos seu pagamento. Obrigado!'],
    EM_PRODUCAO: ['Em produção', 'Suas peças estão sendo impressas e montadas.'],
    PRONTO_PARA_ENVIO: ['Pronto para envio', 'Seu pedido está embalado e vai ser postado.'],
    ENVIADO: ['Enviado', 'Seu pedido está a caminho.'],
    ENTREGUE: ['Entregue', 'Pedido entregue. Obrigado pela compra!'],
    CANCELADO: ['Cancelado', 'Este pedido foi cancelado.'],
};

/** O que cada status da encomenda significa para o cliente. */
export const STATUS_ENCOMENDA = {
    SOLICITADA: ['Recebida', 'Recebemos seu pedido e vamos analisar em breve.'],
    EM_ANALISE: ['Em análise', 'Estamos estudando sua ideia para preparar o orçamento.'],
    ORCADA: ['Orçamento pronto', 'Confira o valor e o prazo abaixo e responda.'],
    APROVADA_PELO_CLIENTE: ['Orçamento aprovado', 'Obrigado! Vamos enviar as instruções para o pagamento do sinal.'],
    AGUARDANDO_SINAL: ['Aguardando o sinal', 'Assim que o sinal for confirmado, sua peça entra na fila de produção.'],
    SINAL_PAGO: ['Sinal confirmado', 'Recebemos o sinal.'],
    NA_FILA: ['Na fila de produção', 'Sua peça está na fila da impressora.'],
    EM_PRODUCAO: ['Em produção', 'Sua peça está sendo impressa e montada.'],
    PRONTA: ['Pronta', 'Sua peça ficou pronta.'],
    ENVIADA: ['Enviada', 'Sua peça está a caminho.'],
    CONCLUIDA: ['Concluída', 'Encomenda entregue. Obrigado!'],
    RECUSADA: ['Recusada', 'Esta encomenda não seguiu adiante.'],
    CANCELADA: ['Cancelada', 'Esta encomenda foi cancelada.'],
};
