/** Lista de encomendas personalizadas, com filtro por status e paginação. */
import {api, query} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, carregando, caixaErro, vazio, reais, dataHora, parametro} from '../dom.js';
import {selecao} from '../formulario.js';
import {STATUS_ENCOMENDA, etiqueta} from '../rotulos.js';

const TAMANHO = 20;

async function iniciar() {
    const tela = await montarLayout('encomendas', 'Encomendas');
    tela.titulo('Encomendas', 'Pedidos personalizados e fora do catálogo');
    const status = parametro('status') || '';
    const pagina = Math.max(0, Number(parametro('pagina')) || 0);

    const filtro = selecao('status', [['', 'Todos os status'], ...Object.entries(STATUS_ENCOMENDA).map(([k, [r]]) => [k, r])],
        {class: 'form-select w-auto', 'aria-label': 'Filtrar por status'});
    filtro.value = status;
    filtro.addEventListener('change', () => { location.href = 'encomendas.html' + query({status: filtro.value}); });

    const corpo = el('div', {}, carregando());
    substituir(tela.conteudo, el('div', {class: 'card'},
        el('div', {class: 'card-header'}, filtro),
        corpo));

    const carregar = async () => {
        substituir(corpo, carregando());
        try {
            const r = await api.get('/api/admin/encomendas' + query({status, pagina, tamanho: TAMANHO}));
            substituir(corpo, r.conteudo.length === 0
                ? el('div', {class: 'card-body'}, vazio('Nenhuma encomenda.'))
                : el('div', {}, tabela(r.conteudo), paginacao(r, status)));
        } catch (erro) {
            if (!erro.redirecionou) {
                substituir(corpo, el('div', {class: 'card-body'}, caixaErro(erro, carregar)));
            }
        }
    };
    await carregar();
}

function tabela(encomendas) {
    return el('div', {class: 'table-responsive'}, el('table', {class: 'table table-vcenter card-table'},
        el('thead', {}, el('tr', {}, el('th', {texto: 'Encomenda'}), el('th', {texto: 'Status'}),
            el('th', {class: 'd-none d-md-table-cell', texto: 'Recebida'}), el('th', {class: 'text-end', texto: 'Valor'}))),
        el('tbody', {}, encomendas.map(e => el('tr', {class: 'af-linha-clicavel',
                onclick: () => { location.href = `encomenda.html?id=${encodeURIComponent(e.id)}`; }},
            el('td', {class: 'af-coluna-texto'},
                el('a', {class: 'text-reset fw-semibold', href: `encomenda.html?id=${encodeURIComponent(e.id)}`, texto: `#${e.id} ${e.clienteNome}`}),
                el('div', {class: 'af-subtitulo text-truncate', texto: e.descricao})),
            el('td', {}, etiqueta(STATUS_ENCOMENDA, e.status)),
            el('td', {class: 'af-tabular d-none d-md-table-cell', texto: dataHora(e.criadoEm)}),
            el('td', {class: 'af-tabular text-end', texto: e.valorTotal != null ? reais(e.valorTotal) : '—'}))))));
}

function paginacao(r, status) {
    if (r.totalPaginas <= 1) {
        return null;
    }
    const link = (pagina, rotulo, desativado) => el('li', {class: 'page-item' + (desativado ? ' disabled' : '')},
        el('a', {class: 'page-link', href: 'encomendas.html' + query({status, pagina}), texto: rotulo}));
    return el('div', {class: 'card-footer d-flex align-items-center'},
        el('p', {class: 'm-0 af-subtitulo', texto: `Página ${r.pagina + 1} de ${r.totalPaginas}`}),
        el('ul', {class: 'pagination m-0 ms-auto'},
            link(r.pagina - 1, 'Anterior', r.pagina === 0),
            link(r.pagina + 1, 'Próxima', r.pagina + 1 >= r.totalPaginas)));
}

iniciar().catch(() => {});
