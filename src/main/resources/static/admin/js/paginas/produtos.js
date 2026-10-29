/** Lista de produtos com busca (nome, slug, SKU), filtro por status e paginação. */
import {api, query} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, carregando, caixaErro, vazio, reais, parametro, urlSegura} from '../dom.js';
import {STATUS_PRODUTO, DISPONIBILIDADE, etiqueta} from '../rotulos.js';

const TAMANHO = 20;

async function iniciar() {
    const tela = await montarLayout('produtos', 'Produtos');
    const busca = parametro('busca') || '';
    const status = parametro('status') || '';
    const pagina = Math.max(0, Number(parametro('pagina')) || 0);
    tela.titulo('Produtos', busca ? `Resultados para "${busca}"` : 'Catálogo da loja');
    // Planilhas para importar no Bling (só produtos publicados). Link simples: o navegador manda o cookie da sessão.
    tela.acoes.append(
        el('a', {class: 'btn btn-outline-secondary', href: '/api/admin/exportacao/bling/produtos.csv', download: true,
            title: 'Planilha de produtos e variações no layout de importação do Bling', texto: 'CSV para o Bling'}),
        el('a', {class: 'btn btn-outline-secondary', href: '/api/admin/exportacao/bling/precos-por-canal.csv', download: true,
            title: 'Preço de cada SKU no site, no Mercado Livre e na Shopee', texto: 'Preços por canal'}),
        el('a', {class: 'btn btn-primary', href: 'produto.html', texto: 'Novo produto'}));

    const filtros = el('ul', {class: 'nav nav-tabs card-header-tabs'},
        [['', 'Todos'], ['RASCUNHO', 'Rascunhos'], ['PUBLICADO', 'Publicados']].map(([valor, rotulo]) =>
            el('li', {class: 'nav-item'},
                el('a', {class: 'nav-link' + (valor === status ? ' active' : ''), href: 'produtos.html' + query({busca, status: valor}),
                    texto: rotulo}))));
    const corpo = el('div', {}, carregando());
    substituir(tela.conteudo, el('div', {class: 'card'},
        el('div', {class: 'card-header'}, filtros),
        corpo));

    const carregar = async () => {
        substituir(corpo, carregando());
        try {
            const resultado = await api.get('/api/admin/produtos' + query({busca, status, pagina, tamanho: TAMANHO}));
            substituir(corpo, resultado.conteudo.length === 0
                ? el('div', {class: 'card-body'}, vazio(busca ? 'Nenhum produto encontrado.' : 'Nenhum produto cadastrado ainda.'))
                : el('div', {}, tabela(resultado.conteudo), paginacao(resultado, busca, status)));
        } catch (erro) {
            if (!erro.redirecionou) {
                substituir(corpo, el('div', {class: 'card-body'}, caixaErro(erro, carregar)));
            }
        }
    };
    await carregar();
}

function tabela(produtos) {
    const linhas = produtos.map(p => {
        const principal = p.imagens.find(i => i.principal);
        const url = principal ? urlSegura(principal.url) : null;
        const custos = p.variantes.map(v => v.custo.total);
        const estoque = p.variantes.reduce((total, v) => total + v.estoque, 0);
        const abrir = () => { location.href = `produto.html?id=${encodeURIComponent(p.id)}`; };
        return el('tr', {class: 'af-linha-clicavel', onclick: abrir},
            el('td', {class: 'w-1'}, url ? el('img', {class: 'af-miniatura', src: url, alt: ''}) : el('span', {class: 'af-miniatura-vazia'})),
            el('td', {},
                el('a', {href: `produto.html?id=${encodeURIComponent(p.id)}`, class: 'text-reset fw-semibold', texto: p.nome}),
                el('div', {class: 'af-subtitulo', texto: `${p.variantes.length} variante(s) · ${DISPONIBILIDADE[p.disponibilidade]}`})),
            el('td', {}, etiqueta(STATUS_PRODUTO, p.status)),
            el('td', {class: 'af-tabular d-none d-md-table-cell',
                texto: p.disponibilidade === 'EM_ESTOQUE' ? `${estoque} pronta(s)` : `${p.prazoProducaoDias} dia(s)`}),
            el('td', {class: 'af-tabular d-none d-sm-table-cell',
                texto: custos.length ? faixa(Math.min(...custos), Math.max(...custos)) : '—'}),
            el('td', {class: 'af-tabular text-end', texto: reais(p.precoVenda)}));
    });
    return el('div', {class: 'table-responsive'},
        el('table', {class: 'table table-vcenter card-table'},
            el('thead', {}, el('tr', {},
                el('th'), el('th', {texto: 'Produto'}), el('th', {texto: 'Status'}),
                el('th', {class: 'd-none d-md-table-cell', texto: 'Estoque / prazo'}),
                el('th', {class: 'd-none d-sm-table-cell', texto: 'Custo'}),
                el('th', {class: 'text-end', texto: 'Preço'}))),
            el('tbody', {}, linhas)));
}

function faixa(menor, maior) {
    return menor === maior ? reais(menor) : `${reais(menor)} – ${reais(maior)}`;
}

function paginacao(resultado, busca, status) {
    if (resultado.totalPaginas <= 1) {
        return null;
    }
    const link = (pagina, rotulo, desativado) => el('li', {class: 'page-item' + (desativado ? ' disabled' : '')},
        el('a', {class: 'page-link', href: 'produtos.html' + query({busca, status, pagina}), texto: rotulo}));
    return el('div', {class: 'card-footer d-flex align-items-center'},
        el('p', {class: 'm-0 af-subtitulo',
            texto: `Página ${resultado.pagina + 1} de ${resultado.totalPaginas} · ${resultado.totalElementos} produto(s)`}),
        el('ul', {class: 'pagination m-0 ms-auto'},
            link(resultado.pagina - 1, 'Anterior', resultado.pagina === 0),
            link(resultado.pagina + 1, 'Próxima', resultado.pagina + 1 >= resultado.totalPaginas)));
}

iniciar().catch(() => {});
