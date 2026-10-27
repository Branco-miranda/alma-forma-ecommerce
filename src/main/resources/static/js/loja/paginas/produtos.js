/** Lista de produtos com busca por nome e paginação. */
import {api, query} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, carregando, aviso, parametro, definirMetadados} from '../dom.js';
import {cardProduto} from '../componentes.js';

const TAMANHO = 12;

async function iniciar() {
    const nomeLoja = await montarLayout('produtos');
    const busca = (parametro('busca') || '').trim();
    const pagina = Math.max(0, Number(parametro('pagina')) || 0);
    definirMetadados(busca ? `Busca: ${busca}` : 'Produtos',
        'Veja o catálogo de peças impressas em 3D: decoração, organização e presentes.', nomeLoja);

    const resultado = el('div', {'aria-live': 'polite'}, carregando());
    substituir(document.querySelector('#conteudo .conteiner'),
        el('h1', {texto: busca ? `Resultados para "${busca}"` : 'Produtos'}),
        el('form', {class: 'busca', role: 'search', action: '/produtos.html', method: 'get'},
            el('label', {class: 'visualmente-oculto', for: 'busca-pagina', texto: 'Buscar por nome'}),
            el('input', {id: 'busca-pagina', type: 'search', name: 'busca', maxlength: 100, value: busca,
                placeholder: 'Buscar por nome'}),
            el('button', {class: 'botao', type: 'submit', texto: 'Buscar'})),
        el('div', {class: 'secao'}, resultado));

    try {
        const dados = await api.get('/api/produtos' + query({busca, pagina, tamanho: TAMANHO}));
        if (dados.conteudo.length === 0) {
            substituir(resultado, aviso(busca ? 'Nenhum produto encontrado. Tente outra palavra ou peça uma encomenda personalizada.'
                : 'Os primeiros produtos chegam em breve.'));
            return;
        }
        substituir(resultado,
            el('p', {class: 'suave', texto: `${dados.totalElementos} produto${dados.totalElementos > 1 ? 's' : ''}`}),
            el('ul', {class: 'grade-produtos'}, dados.conteudo.map(cardProduto)),
            paginacao(dados, busca));
    } catch (erro) {
        substituir(resultado, aviso(erro.message, 'erro'));
    }
}

function paginacao(dados, busca) {
    if (dados.totalPaginas <= 1) {
        return null;
    }
    return el('nav', {class: 'paginacao', 'aria-label': 'Páginas'},
        dados.pagina > 0 ? el('a', {class: 'botao', href: '/produtos.html' + query({busca, pagina: dados.pagina - 1}),
            texto: 'Anterior'}) : null,
        el('span', {class: 'suave', texto: `Página ${dados.pagina + 1} de ${dados.totalPaginas}`}),
        dados.pagina + 1 < dados.totalPaginas ? el('a', {class: 'botao', href: '/produtos.html' + query({busca, pagina: dados.pagina + 1}),
            texto: 'Próxima'}) : null);
}

iniciar();
