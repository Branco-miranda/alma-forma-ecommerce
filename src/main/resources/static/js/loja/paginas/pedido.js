/**
 * Acompanhamento do pedido pelo token (GET /api/pedidos/{token}): situação, itens, valores,
 * entrega estimada, rastreio, pagamento (Pix ou cartão no Mercado Pago) e histórico. A página tem
 * "referrer: no-referrer".
 */
import {api} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, carregando, aviso, reais, data, dataHora, parametro, definirMetadados} from '../dom.js';
import {STATUS_PEDIDO} from '../componentes.js';
import {secaoPagamento, pagamentoDaVolta, conferirNaVolta} from '../pagamento.js';

let area;

async function iniciar() {
    const nomeLoja = await montarLayout(null);
    definirMetadados('Meu pedido', null, nomeLoja);
    area = document.querySelector('#conteudo .conteiner');
    const token = parametro('token');
    if (token) {
        await carregar(token, parametro('novo') === '1');
    } else {
        pedirToken();
    }
}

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
        el('label', {class: 'rotulo', for: 'token', texto: 'Link ou código do pedido'}),
        entrada,
        el('p', {class: 'dica suave', texto: 'Você recebeu o link ao finalizar a compra.'}),
        el('button', {class: 'botao botao-escuro', type: 'submit', texto: 'Acompanhar'}));
    form.addEventListener('submit', evento => {
        evento.preventDefault();
        const token = extrairToken(entrada.value);
        if (token) {
            history.replaceState(null, '', `/pedido.html?token=${encodeURIComponent(token)}`);
            carregar(token, false);
        }
    });
    substituir(area, el('h1', {texto: 'Acompanhar pedido'}), mensagem, form);
}

async function carregar(token, novo) {
    substituir(area, el('h1', {texto: 'Meu pedido'}), carregando());
    const caminho = `/api/pedidos/${encodeURIComponent(token)}/pagamento`;
    try {
        // Voltando do Mercado Pago: confere o pagamento antes de mostrar (o status vem da API dele).
        const volta = pagamentoDaVolta();
        const conferido = volta.voltou ? await conferirNaVolta(caminho, volta.pagamentoId) : null;
        desenhar(conferido || await api.get(`/api/pedidos/${encodeURIComponent(token)}`), novo, caminho);
    } catch (erro) {
        pedirToken(aviso(erro.status === 404 ? 'Não encontramos um pedido com esse link. Confira se copiou o link inteiro.'
            : erro.message, 'erro'));
    }
}

function desenhar(p, novo, caminho) {
    const [titulo, explicacao] = STATUS_PEDIDO[p.status] || [p.status, ''];
    const titulo1 = el('h1', {tabindex: '-1', texto: novo ? 'Pedido recebido!' : 'Meu pedido'});
    substituir(area,
        titulo1,
        novo ? el('div', {class: 'aviso aviso-sucesso'},
            el('p', {texto: 'Obrigado pela compra! Guarde este endereço da página: é por ele que você acompanha o pedido.'}),
            el('p', {class: 'suave', texto: location.href.replace(/&novo=1$/, '')})) : null,
        el('section', {class: 'cartao', 'aria-labelledby': 'titulo-status'},
            el('p', {class: 'suave', texto: 'Situação atual'}),
            el('h2', {id: 'titulo-status', texto: titulo}),
            el('p', {texto: explicacao}),
            p.status === 'AGUARDANDO_PAGAMENTO' && p.pagarAte
                ? el('p', {class: 'aviso'}, 'As peças de pronta entrega ficam reservadas até ',
                    el('strong', {texto: dataHora(p.pagarAte)}), '. Depois disso, o pedido é cancelado se não for pago.')
                : null,
            p.codigoRastreio ? el('p', {}, el('strong', {texto: 'Código de rastreio: '}), p.codigoRastreio,
                el('br'), el('span', {class: 'suave', texto: 'Use este código no site da transportadora.'})) : null),
        p.podePagar ? secaoPagamento({caminho, titulo: 'Pagamento', valor: p.total, pagamento: p.pagamento,
            aoConferir: atualizado => desenhar(atualizado, false, caminho)}) : null,
        !p.podePagar && p.status === 'AGUARDANDO_PAGAMENTO' && p.pagamento
            ? aviso(p.pagamento.status === 'EM_ANALISE'
                ? 'Seu pagamento está em análise no Mercado Pago. Assim que for aprovado, atualizamos aqui.'
                : 'Estamos conferindo seu pagamento. Atualize a página em instantes.') : null,
        el('section', {class: 'cartao', 'aria-labelledby': 'titulo-itens'},
            el('h2', {id: 'titulo-itens', texto: 'Itens'}),
            el('ul', {class: 'etapas'}, p.itens.map(i => el('li', {},
                el('span', {texto: `${i.quantidade} × ${i.produto} – ${i.variante}`}),
                el('span', {texto: reais(i.subtotal)})))),
            el('dl', {class: 'dados secao'},
                el('div', {}, el('dt', {texto: 'Produtos'}), el('dd', {texto: reais(p.subtotal)})),
                el('div', {}, el('dt', {texto: `Frete (${p.freteServico})`}), el('dd', {texto: p.freteGratis ? 'Grátis' : reais(p.freteValor)})),
                el('div', {}, el('dt', {texto: 'Total'}), el('dd', {texto: reais(p.total)})),
                el('div', {}, el('dt', {texto: 'Entrega estimada até'}), el('dd', {texto: data(p.dataEstimadaEntrega)})),
                el('div', {}, el('dt', {texto: 'Destino'}), el('dd', {texto: `${p.cidade}/${p.uf}`})))),
        el('section', {class: 'cartao', 'aria-labelledby': 'titulo-historico'},
            el('h2', {id: 'titulo-historico', texto: 'Histórico'}),
            el('ol', {class: 'etapas'}, [...p.historico].reverse().map(h => el('li', {},
                el('span', {texto: (STATUS_PEDIDO[h.status] || [h.status])[0]}),
                el('span', {class: 'suave', texto: dataHora(h.data)}))))));
    if (novo) {
        titulo1.focus();
    }
}

iniciar();
