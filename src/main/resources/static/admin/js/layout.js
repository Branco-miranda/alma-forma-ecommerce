/**
 * Estrutura comum das telas: menu lateral, topo com busca e usuário, e cabeçalho da página.
 * Antes de mostrar qualquer coisa, confere se há sessão (GET /api/admin/eu); sem sessão, vai
 * para o login.
 */
import {api, renovarCsrf} from './api.js';
import {el, icone, substituir, carregando, caixaErro} from './dom.js';

const MENU = [
    ['inicio', 'Início', 'index.html'],
    ['pedidos', 'Pedidos', 'pedidos.html'],
    ['produtos', 'Produtos', 'produtos.html'],
    ['filamentos', 'Filamentos', 'filamentos.html'],
    ['producao', 'Produção', 'producao.html'],
    ['encomendas', 'Encomendas', 'encomendas.html'],
    ['configuracoes', 'Configurações', 'configuracoes.html'],
    ['privacidade', 'Privacidade', 'privacidade.html'],
    ['conta', 'Minha conta', 'conta.html'],
];

let nomeDaLoja = 'Alma Forma';

/**
 * Monta a tela e devolve onde colocar o conteúdo.
 * @returns {Promise<{conteudo: HTMLElement, acoes: HTMLElement, titulo: (t: string, sub?: string) => void, admin: object}>}
 */
export async function montarLayout(paginaAtiva, titulo) {
    const app = document.getElementById('app');
    substituir(app, el('div', {class: 'container-xl py-4'}, carregando('Abrindo o painel…')));

    let admin;
    try {
        [admin] = await Promise.all([
            api.get('/api/admin/eu'),
            api.get('/api/loja').then(loja => { nomeDaLoja = loja.nome; }).catch(() => {}),
        ]);
    } catch (erro) {
        if (erro.status !== 401) {
            substituir(app, el('div', {class: 'container-xl py-4'}, caixaErro(erro, () => location.reload())));
        }
        throw erro;
    }

    const tituloEl = el('h2', {class: 'page-title', texto: titulo});
    const subtituloEl = el('div', {class: 'af-subtitulo'});
    const acoes = el('div', {class: 'col-auto ms-auto d-flex gap-2 flex-wrap'});
    const conteudo = el('div', {class: 'container-xl'});

    substituir(app,
        menuLateral(paginaAtiva),
        el('div', {class: 'page-wrapper'},
            topo(admin),
            el('div', {class: 'page-header d-print-none'},
                el('div', {class: 'container-xl'},
                    el('div', {class: 'row g-2 align-items-center'},
                        el('div', {class: 'col'}, tituloEl, subtituloEl),
                        acoes))),
            el('div', {class: 'page-body'}, conteudo)));

    document.title = `${titulo} · ${nomeDaLoja}`;
    return {
        conteudo,
        acoes,
        admin,
        titulo(novo, subtitulo = '') {
            tituloEl.textContent = novo;
            subtituloEl.textContent = subtitulo;
            document.title = `${novo} · ${nomeDaLoja}`;
        },
    };
}

function menuLateral(paginaAtiva) {
    const itens = MENU.map(([chave, rotulo, href]) =>
        el('li', {class: 'nav-item'},
            el('a', {class: 'nav-link' + (chave === paginaAtiva ? ' active' : ''), href,
                    'aria-current': chave === paginaAtiva ? 'page' : null},
                el('span', {class: 'nav-link-icon d-md-none d-lg-inline-block'}, icone(chave)),
                el('span', {class: 'nav-link-title', texto: rotulo}))));

    return el('aside', {class: 'navbar navbar-vertical navbar-expand-lg af-lateral'},
        el('div', {class: 'container-fluid'},
            el('button', {class: 'navbar-toggler', type: 'button', 'data-bs-toggle': 'collapse',
                    'data-bs-target': '#menu-lateral', 'aria-controls': 'menu-lateral', 'aria-expanded': 'false',
                    'aria-label': 'Abrir menu'},
                el('span', {class: 'navbar-toggler-icon'})),
            el('div', {class: 'navbar-brand px-lg-3 py-lg-3'},
                el('a', {class: 'af-marca', href: 'index.html', texto: nomeDaLoja})),
            el('div', {class: 'collapse navbar-collapse', id: 'menu-lateral'},
                el('ul', {class: 'navbar-nav pt-lg-2'}, itens))));
}

function topo(admin) {
    const busca = el('form', {class: 'af-busca', action: 'produtos.html', method: 'get', role: 'search'},
        el('div', {class: 'input-icon'},
            el('span', {class: 'input-icon-addon'}, icone('busca')),
            el('input', {class: 'form-control', type: 'search', name: 'busca', placeholder: 'Buscar produtos por nome ou SKU',
                'aria-label': 'Buscar produtos', value: new URLSearchParams(location.search).get('busca') || ''})));

    const sair = el('button', {class: 'btn btn-ghost-secondary btn-sm', type: 'button', title: 'Sair'},
        icone('sair'), el('span', {class: 'd-none d-sm-inline ms-1', texto: 'Sair'}));
    sair.addEventListener('click', async () => {
        sair.disabled = true;
        try {
            await api.post('/api/auth/logout', undefined, {redirecionarSeDeslogado: false});
        } catch {
            // mesmo com erro, segue para o login
        }
        renovarCsrf();
        location.href = 'login.html';
    });

    return el('header', {class: 'navbar af-topo d-print-none'},
        el('div', {class: 'container-xl gap-2 flex-nowrap'},
            busca,
            el('div', {class: 'd-flex align-items-center gap-2 ms-auto'},
                el('span', {class: 'd-none d-md-inline af-subtitulo text-truncate', texto: admin.nome}),
                sair)));
}
