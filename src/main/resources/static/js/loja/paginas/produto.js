/**
 * Página do produto: galeria, escolha da cor, preço, disponibilidade e botão Comprar (que só
 * guarda SKU e quantidade no carrinho do navegador; o preço é conferido no servidor).
 */
import {api, registrarFunil} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, carregando, aviso, imagem, reais, parametro, textoDisponibilidade, definirMetadados} from '../dom.js';
import {adicionar} from '../carrinho.js';

async function iniciar() {
    const nomeLoja = await montarLayout('produtos');
    const area = document.querySelector('#conteudo .conteiner');
    const slug = parametro('slug');
    substituir(area, carregando());

    if (!slug) {
        substituir(area, aviso('Produto não informado. Volte ao catálogo.', 'erro'),
            el('a', {class: 'botao', href: '/produtos.html', texto: 'Ver produtos'}));
        return;
    }

    let produto;
    try {
        produto = await api.get(`/api/produtos/${encodeURIComponent(slug)}`);
    } catch (erro) {
        definirMetadados('Produto não encontrado', null, nomeLoja);
        substituir(area,
            el('h1', {texto: erro.status === 404 ? 'Produto não encontrado' : 'Não foi possível carregar o produto'}),
            aviso(erro.status === 404 ? 'Este produto não existe ou não está mais à venda.' : erro.message, 'erro'),
            el('a', {class: 'botao', href: '/produtos.html', texto: 'Ver outros produtos'}));
        return;
    }

    definirMetadados(produto.nome, produto.descricao || `${produto.nome}, peça impressa em 3D.`, nomeLoja);
    registrarFunil('PRODUTO_VISTO');
    substituir(area,
        el('nav', {class: 'trilha', 'aria-label': 'Você está em'},
            el('ol', {},
                el('li', {}, el('a', {href: '/', texto: 'Início'})),
                el('li', {}, el('a', {href: '/produtos.html', texto: 'Produtos'})),
                el('li', {'aria-current': 'page', texto: produto.nome}))),
        el('article', {class: 'produto'},
            galeria(produto),
            informacoes(produto)));
}

function galeria(produto) {
    const fotos = produto.imagens && produto.imagens.length ? produto.imagens : [null];
    const principal = el('div', {class: 'galeria-principal'}, imagem(fotos[0], `${produto.nome}, foto 1`, {ansiosa: true}));
    const botoes = fotos.length > 1 ? fotos.map((url, i) => {
        const botao = el('button', {type: 'button', 'aria-label': `Ver foto ${i + 1} de ${fotos.length}`,
            'aria-current': i === 0 ? 'true' : 'false'}, imagem(url, '', {tamanho: 64}));
        botao.addEventListener('click', () => {
            substituir(principal, imagem(url, `${produto.nome}, foto ${i + 1}`, {ansiosa: true}));
            lista.querySelectorAll('button').forEach(b => b.setAttribute('aria-current', b === botao ? 'true' : 'false'));
        });
        return el('li', {}, botao);
    }) : [];
    const lista = el('ul', {class: 'miniaturas', 'aria-label': 'Fotos do produto'}, botoes);
    return el('section', {'aria-label': 'Fotos'}, principal, botoes.length ? lista : null);
}

function informacoes(produto) {
    const sobEncomenda = produto.disponibilidade === 'SOB_ENCOMENDA';
    const variantes = produto.variantes || [];
    // Em produtos em estoque, cor esgotada fica desabilitada. Sob encomenda, todas podem ser pedidas.
    const disponivel = v => sobEncomenda || v.disponivel !== false;
    const primeiraDisponivel = variantes.find(disponivel);

    const status = el('p', {role: 'status', 'aria-live': 'polite'});
    const quantidade = el('input', {id: 'quantidade', type: 'number', name: 'quantidade', min: 1, max: 99, value: 1,
        inputmode: 'numeric', required: true});
    const comprar = el('button', {class: 'botao botao-comprar', type: 'submit', disabled: !primeiraDisponivel,
        texto: primeiraDisponivel ? 'Comprar' : 'Esgotado'});

    const opcoes = el('div', {class: 'opcoes-cor'}, variantes.map(v => el('label', {class: 'opcao-cor'},
        el('input', {type: 'radio', name: 'cor', value: v.sku, required: true,
            checked: v === primeiraDisponivel, disabled: !disponivel(v)}),
        el('span', {}, v.nome, disponivel(v) ? null : el('span', {class: 'visualmente-oculto', texto: ' (esgotada)'})))));

    const form = el('form', {novalidate: true},
        variantes.length ? el('fieldset', {class: 'cores'}, el('legend', {texto: 'Cor'}), opcoes) : null,
        el('div', {class: 'compra'},
            el('div', {}, el('label', {class: 'rotulo', for: 'quantidade', texto: 'Quantidade'}), quantidade),
            comprar),
        status);

    form.addEventListener('submit', evento => {
        evento.preventDefault();
        const escolhida = form.querySelector('input[name="cor"]:checked');
        const qtd = Number(quantidade.value);
        if (!escolhida) {
            status.textContent = 'Escolha uma cor.';
            return;
        }
        if (!Number.isInteger(qtd) || qtd < 1 || qtd > 99) {
            status.textContent = 'Informe uma quantidade entre 1 e 99.';
            quantidade.focus();
            return;
        }
        adicionar(escolhida.value, qtd);
        registrarFunil('CARRINHO_ADICIONADO');
        substituir(status, 'Adicionado ao carrinho. ', el('a', {href: '/carrinho.html', texto: 'Ver carrinho'}));
    });

    return el('section', {'aria-labelledby': 'nome-produto'},
        el('h1', {id: 'nome-produto', texto: produto.nome}),
        el('p', {class: 'preco', texto: reais(produto.precoVenda)}),
        el('p', {}, el('span', {class: 'disponibilidade', texto: textoDisponibilidade(produto.disponibilidade, produto.prazoProducaoDias)})),
        sobEncomenda ? el('p', {class: 'suave', texto: 'Esta peça é impressa depois do pedido. O prazo conta a partir da confirmação do pagamento.'}) : null,
        form,
        produto.descricao ? el('div', {class: 'secao'},
            el('h2', {texto: 'Sobre a peça'}),
            el('p', {class: 'descricao', texto: produto.descricao})) : null,
        el('aside', {class: 'nota-impressao', 'aria-labelledby': 'titulo-nota'},
            el('h2', {id: 'titulo-nota', class: 'rotulo', texto: 'Sobre a impressão 3D'}),
            el('p', {texto: 'A peça é construída camada por camada. Linhas sutis na superfície são normais e fazem parte do acabamento artesanal.'}),
            el('p', {texto: 'Peças com mais de uma cor são feitas de partes impressas separadamente, cada uma na sua cor, e encaixadas.'})),
        el('p', {class: 'secao'},
            'Quer mudar a cor, o tamanho ou colocar um nome? ',
            el('a', {href: `/encomenda.html?produto=${encodeURIComponent(produto.slug)}`, texto: 'Pedir encomenda personalizada'})));
}

iniciar();
