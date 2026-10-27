/** Pedidos: funil dos últimos 30 dias e lista com filtro por status, busca e paginação. */
import {api, query} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, carregando, caixaErro, vazio, reais, dataHora, parametro, cartao} from '../dom.js';
import {selecao} from '../formulario.js';
import {STATUS_PEDIDO, ETAPA_FUNIL, etiqueta} from '../rotulos.js';

const TAMANHO = 20;

async function iniciar() {
    const tela = await montarLayout('pedidos', 'Pedidos');
    tela.titulo('Pedidos', 'Compras feitas na vitrine');
    const status = parametro('status') || '';
    const busca = parametro('busca') || '';
    const pagina = Math.max(0, Number(parametro('pagina')) || 0);

    const funil = el('div', {}, carregando());
    const corpo = el('div', {}, carregando());

    const filtro = selecao('status', [['', 'Todos os status'], ...Object.entries(STATUS_PEDIDO).map(([k, [r]]) => [k, r])],
        {class: 'form-select w-auto', 'aria-label': 'Filtrar por status'});
    filtro.value = status;
    const campoBusca = el('input', {class: 'form-control', type: 'search', name: 'busca', value: busca,
        placeholder: 'Nome ou e-mail do cliente', 'aria-label': 'Buscar pedidos'});
    const formFiltro = el('form', {class: 'd-flex flex-wrap gap-2', role: 'search'}, filtro,
        el('div', {class: 'flex-fill'}, campoBusca), el('button', {class: 'btn', type: 'submit', texto: 'Filtrar'}));
    formFiltro.addEventListener('submit', evento => {
        evento.preventDefault();
        location.href = 'pedidos.html' + query({status: filtro.value, busca: campoBusca.value.trim()});
    });
    filtro.addEventListener('change', () => formFiltro.requestSubmit());

    substituir(tela.conteudo,
        el('div', {class: 'mb-3'}, funil),
        el('div', {class: 'card'}, el('div', {class: 'card-header'}, formFiltro), corpo));

    carregarFunil(funil);
    const carregar = async () => {
        substituir(corpo, carregando());
        try {
            const r = await api.get('/api/admin/pedidos' + query({status, busca, pagina, tamanho: TAMANHO}));
            substituir(corpo, r.conteudo.length === 0
                ? el('div', {class: 'card-body'}, vazio('Nenhum pedido.'))
                : el('div', {}, tabela(r.conteudo), paginacao(r, status, busca)));
        } catch (erro) {
            if (!erro.redirecionou) {
                substituir(corpo, el('div', {class: 'card-body'}, caixaErro(erro, carregar)));
            }
        }
    };
    await carregar();
}

async function carregarFunil(area) {
    try {
        const f = await api.get('/api/admin/funil?dias=30');
        substituir(area, cartao(`Funil de compra (últimos ${f.dias} dias)`, el('div', {class: 'row g-3'},
            f.etapas.map(e => el('div', {class: 'col-6 col-md'},
                el('div', {class: 'af-subtitulo', texto: ETAPA_FUNIL[e.etapa] || e.etapa}),
                el('div', {class: 'af-numero-grande', texto: String(e.quantidade)}),
                el('div', {class: 'af-subtitulo', texto: e.percentual == null ? '—' : `${String(e.percentual).replace('.', ',')}% dos que viram produto`}))),
            el('div', {class: 'col-12 af-subtitulo',
                texto: 'Só contagens por dia: nenhum dado pessoal, IP ou cookie é guardado.'}))));
    } catch (erro) {
        if (!erro.redirecionou) {
            substituir(area, caixaErro(erro, () => carregarFunil(area)));
        }
    }
}

function tabela(pedidos) {
    return el('div', {class: 'table-responsive'}, el('table', {class: 'table table-vcenter card-table'},
        el('thead', {}, el('tr', {}, el('th', {texto: 'Pedido'}), el('th', {texto: 'Status'}),
            el('th', {class: 'd-none d-md-table-cell', texto: 'Feito em'}), el('th', {class: 'text-end', texto: 'Total'}))),
        el('tbody', {}, pedidos.map(p => el('tr', {class: 'af-linha-clicavel',
                onclick: () => { location.href = `pedido.html?id=${encodeURIComponent(p.id)}`; }},
            el('td', {class: 'af-coluna-texto'},
                el('a', {class: 'text-reset fw-semibold', href: `pedido.html?id=${encodeURIComponent(p.id)}`, texto: `#${p.id} ${p.clienteNome}`}),
                el('div', {class: 'af-subtitulo text-truncate', texto: `${p.quantidadeItens} item(ns)`
                        + (p.status === 'AGUARDANDO_PAGAMENTO' && p.pagarAte ? ` · pagar até ${dataHora(p.pagarAte)}` : '')})),
            el('td', {}, etiqueta(STATUS_PEDIDO, p.status)),
            el('td', {class: 'af-tabular d-none d-md-table-cell', texto: dataHora(p.criadoEm)}),
            el('td', {class: 'af-tabular text-end', texto: reais(p.total)}))))));
}

function paginacao(r, status, busca) {
    if (r.totalPaginas <= 1) {
        return null;
    }
    const link = (pagina, rotulo, desativado) => el('li', {class: 'page-item' + (desativado ? ' disabled' : '')},
        el('a', {class: 'page-link', href: 'pedidos.html' + query({status, busca, pagina}), texto: rotulo}));
    return el('div', {class: 'card-footer d-flex align-items-center'},
        el('p', {class: 'm-0 af-subtitulo', texto: `Página ${r.pagina + 1} de ${r.totalPaginas} · ${r.totalElementos} pedido(s)`}),
        el('ul', {class: 'pagination m-0 ms-auto'},
            link(r.pagina - 1, 'Anterior', r.pagina === 0),
            link(r.pagina + 1, 'Próxima', r.pagina + 1 >= r.totalPaginas)));
}

iniciar().catch(() => {});
