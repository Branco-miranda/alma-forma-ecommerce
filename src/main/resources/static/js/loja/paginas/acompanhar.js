/**
 * Acompanhamento da encomenda pelo token (GET /api/encomendas/{token}), com aprovar ou recusar o
 * orçamento e pagar o sinal (Pix ou cartão no Mercado Pago). A página tem "referrer: no-referrer", para o token não vazar para outros sites.
 */
import {api} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, carregando, aviso, reais, data, dataHora, parametro, definirMetadados} from '../dom.js';
import {STATUS_ENCOMENDA} from '../componentes.js';
import {secaoPagamento, pagamentoDaVolta, conferirNaVolta} from '../pagamento.js';

let area;

function caminhoPagamento(token) {
    return `/api/encomendas/${encodeURIComponent(token)}/pagamento`;
}

async function iniciar() {
    const nomeLoja = await montarLayout('acompanhar');
    definirMetadados('Acompanhar encomenda', null, nomeLoja);
    area = document.querySelector('#conteudo .conteiner');
    const token = parametro('token');
    if (token) {
        await carregar(token);
    } else {
        pedirToken();
    }
}

/** Aceita o link inteiro ou só o código. */
function extrairToken(texto) {
    const limpo = texto.trim();
    try {
        return new URL(limpo).searchParams.get('token') || limpo;
    } catch {
        return limpo;
    }
}

function pedirToken(mensagem = null) {
    const entrada = el('input', {id: 'token', name: 'token', type: 'text', required: true, autocomplete: 'off'});
    const form = el('form', {class: 'formulario cartao'},
        el('label', {class: 'rotulo', for: 'token', texto: 'Link ou código da encomenda'}),
        entrada,
        el('p', {class: 'dica suave', texto: 'Você recebeu o link ao enviar o pedido de encomenda.'}),
        el('button', {class: 'botao botao-escuro', type: 'submit', texto: 'Acompanhar'}));
    form.addEventListener('submit', evento => {
        evento.preventDefault();
        const token = extrairToken(entrada.value);
        if (token) {
            history.replaceState(null, '', `/acompanhar.html?token=${encodeURIComponent(token)}`);
            carregar(token);
        }
    });
    substituir(area, el('h1', {texto: 'Acompanhar encomenda'}), mensagem, form);
}

async function carregar(token) {
    substituir(area, el('h1', {texto: 'Acompanhar encomenda'}), carregando());
    try {
        // Voltando do Mercado Pago: confere o pagamento do sinal antes de mostrar (o status vem da API dele).
        const volta = pagamentoDaVolta();
        const conferida = volta.voltou ? await conferirNaVolta(caminhoPagamento(token), volta.pagamentoId) : null;
        desenhar(token, conferida || await api.get(`/api/encomendas/${encodeURIComponent(token)}`));
    } catch (erro) {
        pedirToken(aviso(erro.status === 404 ? 'Não encontramos uma encomenda com esse link. Confira se copiou o link inteiro.'
            : erro.message, 'erro'));
    }
}

function desenhar(token, e) {
    const [titulo, explicacao] = STATUS_ENCOMENDA[e.status] || [e.status, ''];
    const status = el('p', {role: 'status', 'aria-live': 'polite'});

    const responder = async (acao, confirmacao) => {
        if (!window.confirm(confirmacao)) {
            return;
        }
        status.textContent = 'Enviando…';
        try {
            desenhar(token, await api.post(`/api/encomendas/${encodeURIComponent(token)}/${acao}`));
        } catch (erro) {
            status.textContent = erro.message;
        }
    };

    const o = e.orcamento;
    substituir(area,
        el('h1', {texto: 'Sua encomenda'}),
        el('section', {class: 'cartao', 'aria-labelledby': 'titulo-status'},
            el('p', {class: 'suave', texto: 'Situação atual'}),
            el('h2', {id: 'titulo-status', texto: titulo}),
            el('p', {texto: explicacao})),
        e.podePagarSinal && o ? secaoPagamento({caminho: caminhoPagamento(token), titulo: 'Pagar o sinal',
            valor: o.valorSinal, pagamento: e.pagamento, aoConferir: atualizada => desenhar(token, atualizada)}) : null,
        o ? el('section', {class: 'cartao', 'aria-labelledby': 'titulo-orcamento'},
            el('h2', {id: 'titulo-orcamento', texto: 'Orçamento'}),
            el('dl', {class: 'dados'},
                el('div', {}, el('dt', {texto: 'Valor total'}), el('dd', {texto: reais(o.valorTotal)})),
                el('div', {}, el('dt', {texto: `Sinal (${String(o.percentualSinal).replace('.', ',')}%)`}), el('dd', {texto: reais(o.valorSinal)})),
                el('div', {}, el('dt', {texto: 'Prazo de produção'}), el('dd', {texto: `${o.prazoDias} dia${o.prazoDias > 1 ? 's' : ''}`})),
                el('div', {}, el('dt', {texto: 'Válido até'}), el('dd', {texto: data(o.validoAte) + (o.vencido ? ' (vencido)' : '')}))),
            o.observacao ? el('p', {class: 'descricao secao', texto: o.observacao}) : null,
            e.podeResponder ? el('div', {class: 'acoes'},
                el('button', {class: 'botao botao-escuro', type: 'button', texto: 'Aprovar orçamento',
                    onclick: () => responder('aprovar', `Aprovar o orçamento de ${reais(o.valorTotal)}?`)}),
                el('button', {class: 'botao', type: 'button', texto: 'Recusar',
                    onclick: () => responder('recusar', 'Recusar este orçamento? Não será possível desfazer.')})) : null,
            o.vencido && e.status === 'ORCADA' ? aviso('Este orçamento venceu. Fale conosco para receber um novo.') : null,
            status) : null,
        el('section', {class: 'cartao', 'aria-labelledby': 'titulo-pedido'},
            el('h2', {id: 'titulo-pedido', texto: 'O que você pediu'}),
            e.produtoBase ? el('p', {}, el('strong', {texto: 'Baseada em: '}), e.produtoBase) : null,
            el('p', {class: 'descricao', texto: e.descricao}),
            e.personalizacao ? el('p', {}, el('strong', {texto: 'Personalização: '}), e.personalizacao) : null,
            e.corDesejada ? el('p', {}, el('strong', {texto: 'Cor: '}), e.corDesejada) : null,
            e.medidasAproximadas ? el('p', {}, el('strong', {texto: 'Medidas: '}), e.medidasAproximadas) : null),
        el('section', {class: 'cartao', 'aria-labelledby': 'titulo-historico'},
            el('h2', {id: 'titulo-historico', texto: 'Histórico'}),
            el('ol', {class: 'etapas'}, [...e.historico].reverse().map(h => el('li', {},
                el('span', {texto: (STATUS_ENCOMENDA[h.status] || [h.status])[0]}),
                el('span', {class: 'suave', texto: dataHora(h.data)}))))));
}

iniciar();
