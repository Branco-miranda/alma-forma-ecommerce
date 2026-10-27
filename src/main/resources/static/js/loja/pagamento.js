/**
 * Pagamento online (Pix ou cartão) na página do pedido e na do acompanhamento da encomenda. O cliente
 * paga na página segura do Mercado Pago: nenhum dado de cartão é digitado na loja. Ao voltar de lá, a
 * página pede ao servidor para conferir o pagamento (o status vem da API do Mercado Pago, não da URL).
 */
import {api} from './api.js';
import {el, aviso, reais} from './dom.js';

const SITUACAO = {
    PENDENTE: metodo => `Você abriu o pagamento por ${metodo}. Se já pagou, a confirmação aparece aqui em instantes.`,
    EM_ANALISE: () => 'Seu pagamento está em análise no Mercado Pago. Assim que for aprovado, atualizamos aqui.',
    RECUSADA: () => 'O pagamento não foi aprovado. Tente de novo ou escolha outra forma de pagamento.',
    EXPIRADA: () => 'A tentativa anterior expirou. Gere um novo pagamento abaixo.',
    CANCELADA: () => 'A tentativa anterior foi cancelada. Gere um novo pagamento abaixo.',
};

const NOME_METODO = {PIX: 'Pix', CARTAO: 'cartão'};

/**
 * Parâmetros que o Mercado Pago acrescenta à URL de volta. O ID só diz QUAL pagamento conferir.
 * Depois de lidos, saem da barra de endereço (fica só o token).
 */
export function pagamentoDaVolta() {
    const busca = new URLSearchParams(location.search);
    const id = busca.get('payment_id') || busca.get('collection_id');
    if (!busca.has('payment_id') && !busca.has('collection_id') && !busca.has('preference_id')) {
        return {voltou: false, pagamentoId: null};
    }
    const token = busca.get('token');
    history.replaceState(null, '', `${location.pathname}?token=${encodeURIComponent(token || '')}`);
    return {voltou: true, pagamentoId: /^[0-9]{1,20}$/.test(id || '') ? id : null};
}

/**
 * Seção "Pagamento" com os botões de Pix e cartão.
 *
 * @param caminho   rota da API, ex.: /api/pedidos/{token}/pagamento
 * @param valor     quanto vai ser cobrado
 * @param pagamento última tentativa ({metodo, status}) ou null
 * @param aoConferir recebe a resposta atualizada de .../pagamento/conferir
 */
export function secaoPagamento({caminho, titulo, valor, pagamento, aoConferir}) {
    const status = el('p', {role: 'status', 'aria-live': 'polite'});
    const preferido = pagamento?.metodo || 'PIX';

    const pagar = async (metodo, botao) => {
        botao.disabled = true;
        status.textContent = 'Abrindo a página segura do Mercado Pago…';
        try {
            const r = await api.post(caminho, {metodo});
            if (!/^https:\/\//.test(r.url)) {
                throw new Error('Endereço de pagamento inválido.');
            }
            location.href = r.url;
        } catch (erro) {
            status.textContent = erro.message;
            botao.disabled = false;
        }
    };

    const botao = (metodo, texto) => {
        const b = el('button', {class: metodo === preferido ? 'botao botao-comprar' : 'botao', type: 'button', texto});
        b.addEventListener('click', () => pagar(metodo, b));
        return b;
    };

    const conferir = el('button', {class: 'botao', type: 'button', texto: 'Já paguei: atualizar'});
    conferir.addEventListener('click', async () => {
        conferir.disabled = true;
        status.textContent = 'Conferindo com o Mercado Pago…';
        try {
            aoConferir(await api.post(`${caminho}/conferir`, {}));
        } catch (erro) {
            status.textContent = erro.message;
            conferir.disabled = false;
        }
    });

    const botoes = [botao('PIX', 'Pagar com Pix'), botao('CARTAO', 'Pagar com cartão')];
    if (preferido === 'CARTAO') {
        botoes.reverse();
    }
    return el('section', {class: 'cartao', 'aria-labelledby': 'titulo-pagamento'},
        el('h2', {id: 'titulo-pagamento', texto: titulo}),
        el('p', {}, 'Valor: ', el('strong', {texto: reais(valor)})),
        pagamento ? aviso((SITUACAO[pagamento.status] || SITUACAO.PENDENTE)(NOME_METODO[pagamento.metodo] || 'Pix'),
            pagamento.status === 'RECUSADA' ? 'erro' : '') : null,
        el('div', {class: 'acoes'}, botoes, pagamento ? conferir : null),
        el('p', {class: 'dica suave', texto: 'Você paga na página segura do Mercado Pago (Pix ou cartão de crédito/débito). '
            + 'Os dados do cartão são digitados lá, nunca aqui.'}),
        status);
}

/** Na volta do Mercado Pago, pede ao servidor para conferir o pagamento; falhas não impedem mostrar a página. */
export async function conferirNaVolta(caminho, pagamentoId) {
    try {
        return await api.post(`${caminho}/conferir`, pagamentoId ? {pagamentoId} : {});
    } catch {
        return null;
    }
}
