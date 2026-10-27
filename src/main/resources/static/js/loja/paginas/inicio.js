/** Página inicial: banner com chamadas, selos de confiança, novidades e chamada para encomenda. */
import {api, query} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, carregando, aviso, imagem, definirMetadados} from '../dom.js';
import {cardProduto} from '../componentes.js';

async function iniciar() {
    const nomeLoja = await montarLayout('inicio');
    definirMetadados(null, 'Peças decorativas e utilitárias impressas em 3D, feitas uma a uma. Pronta entrega ou sob encomenda.', nomeLoja);
    document.title = `${nomeLoja} · Peças impressas em 3D`;

    const grade = el('div', {}, carregando('Carregando novidades…'));
    substituir(document.querySelector('#conteudo .conteiner'),
        el('section', {class: 'banner', 'aria-labelledby': 'titulo-banner'},
            el('div', {class: 'banner-texto'},
                el('h1', {id: 'titulo-banner', texto: 'Peças impressas em 3D, feitas uma a uma'}),
                el('p', {texto: 'Decoração, organização e presentes com acabamento cuidadoso. Escolha uma peça do catálogo ou peça uma do seu jeito.'}),
                el('div', {class: 'banner-acoes'},
                    el('a', {class: 'botao botao-escuro', href: '/produtos.html', texto: 'Ver catálogo'}),
                    el('a', {class: 'botao', href: '/encomenda.html', texto: 'Personalize sua peça'})),
                el('ul', {class: 'selos', 'aria-label': 'Por que comprar aqui'},
                    el('li', {texto: 'Pronta entrega ou produzido sob encomenda, com prazo informado'}),
                    el('li', {texto: 'Cada peça é conferida antes de ser embalada'}),
                    el('li', {texto: 'Encomendas personalizadas com orçamento antes de produzir'}))),
            el('div', {class: 'banner-imagem'},
                imagem(null, 'Peças impressas em 3D da loja', {tamanho: 800, ansiosa: true}))),
        el('section', {class: 'secao', 'aria-labelledby': 'titulo-novidades'},
            el('div', {class: 'cabecalho-secao'},
                el('h2', {id: 'titulo-novidades', texto: 'Novidades'}),
                el('a', {href: '/produtos.html', texto: 'Ver todos'})),
            grade),
        el('section', {class: 'secao cartao', 'aria-labelledby': 'titulo-sob-medida'},
            el('h2', {id: 'titulo-sob-medida', texto: 'Tem uma ideia diferente?'}),
            el('p', {class: 'suave', texto: 'Conte o que você imagina, mande fotos de referência e receba um orçamento. Só produzimos depois da sua aprovação.'}),
            el('a', {class: 'botao botao-escuro', href: '/encomenda.html', texto: 'Pedir encomenda personalizada'})));

    try {
        const pagina = await api.get('/api/produtos' + query({tamanho: 8}));
        substituir(grade, pagina.conteudo.length === 0
            ? aviso('Os primeiros produtos chegam em breve.')
            : el('ul', {class: 'grade-produtos'}, pagina.conteudo.map(cardProduto)));
    } catch (erro) {
        substituir(grade, aviso(erro.message, 'erro'));
    }
}

iniciar();
