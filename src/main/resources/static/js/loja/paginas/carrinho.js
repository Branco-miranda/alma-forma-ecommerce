/**
 * Carrinho: os itens (SKU e quantidade) vêm do navegador; nome, preço, disponibilidade e total vêm
 * SEMPRE do servidor (POST /api/carrinho/conferir). O fechamento do pedido chega na próxima etapa.
 */
import {api} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, carregando, aviso, imagem, reais, textoDisponibilidade, definirMetadados} from '../dom.js';
import {lerCarrinho, definirQuantidade, remover, aoAlterar} from '../carrinho.js';

let area;
let pedidoAtual = 0;

async function iniciar() {
    const nomeLoja = await montarLayout('carrinho');
    definirMetadados('Carrinho', null, nomeLoja);
    area = document.querySelector('#conteudo .conteiner');
    aoAlterar(desenhar);
    await desenhar();
}

async function desenhar() {
    const itens = lerCarrinho();
    if (itens.length === 0) {
        substituir(area,
            el('h1', {texto: 'Carrinho'}),
            aviso('Seu carrinho está vazio.'),
            el('a', {class: 'botao botao-escuro', href: '/produtos.html', texto: 'Ver produtos'}));
        return;
    }

    // Se o cliente clicar rápido em + e −, só a resposta mais recente é desenhada.
    const numero = ++pedidoAtual;
    if (!area.querySelector('.layout-carrinho')) {
        substituir(area, el('h1', {texto: 'Carrinho'}), carregando('Conferindo preços e disponibilidade…'));
    }
    try {
        const conferido = await api.post('/api/carrinho/conferir', {itens});
        if (numero === pedidoAtual) {
            // Redesenhar troca os botões: guarda qual tinha o foco do teclado para devolvê-lo depois.
            const foco = document.activeElement && document.activeElement.getAttribute('data-foco');
            substituir(area, el('h1', {texto: 'Carrinho'}), conteudo(conferido));
            const alvo = foco && [...area.querySelectorAll('[data-foco]')].find(e => e.getAttribute('data-foco') === foco);
            if (alvo && !alvo.disabled) {
                alvo.focus();
            }
        }
    } catch (erro) {
        if (numero === pedidoAtual) {
            substituir(area, el('h1', {texto: 'Carrinho'}), aviso(erro.message, 'erro'),
                el('button', {class: 'botao', type: 'button', texto: 'Tentar de novo', onclick: desenhar}));
        }
    }
}

function conteudo(carrinho) {
    const indisponiveis = carrinho.itens.filter(i => !i.disponivel).length;
    return el('div', {class: 'layout-carrinho'},
        el('section', {'aria-label': 'Itens do carrinho'},
            el('ul', {class: 'itens-carrinho'}, carrinho.itens.map(item))),
        el('aside', {class: 'resumo-carrinho', 'aria-labelledby': 'titulo-resumo'},
            el('h2', {id: 'titulo-resumo', class: 'rotulo', texto: 'Resumo'}),
            el('div', {class: 'linha-total', 'aria-live': 'polite'},
                el('span', {texto: `Total (${carrinho.quantidadeItens} ${carrinho.quantidadeItens === 1 ? 'item' : 'itens'})`}),
                el('span', {texto: reais(carrinho.total)})),
            indisponiveis ? el('p', {class: 'aviso aviso-erro', texto: 'Alguns itens não estão disponíveis. Ajuste ou remova para continuar.'}) : null,
            el('p', {class: 'suave', texto: 'O frete e a data estimada de entrega aparecem no próximo passo.'}),
            carrinho.podeFinalizar
                ? el('a', {class: 'botao botao-comprar botao-largo', href: '/checkout.html', texto: 'Finalizar compra'})
                : el('button', {class: 'botao botao-comprar botao-largo', type: 'button', disabled: true, texto: 'Finalizar compra'}),
            el('a', {class: 'botao botao-largo secao', href: '/produtos.html', texto: 'Continuar comprando'})));
}

function item(i) {
    const nome = i.produto ? `${i.produto}${i.variante ? ' – ' + i.variante : ''}` : `Produto ${i.sku}`;
    const alterar = nova => definirQuantidade(i.sku, nova);
    return el('li', {class: 'item-carrinho' + (i.disponivel ? '' : ' indisponivel')},
        i.slug ? el('a', {href: `/produto.html?slug=${encodeURIComponent(i.slug)}`, tabindex: '-1', 'aria-hidden': 'true'},
            imagem(i.imagem, '', {tamanho: 72})) : imagem(null, '', {tamanho: 72}),
        el('div', {},
            i.slug ? el('a', {href: `/produto.html?slug=${encodeURIComponent(i.slug)}`, class: 'card-nome', texto: nome})
                : el('span', {class: 'card-nome', texto: nome}),
            i.precoUnitario != null ? el('div', {class: 'suave', texto: `${reais(i.precoUnitario)} cada · ${textoDisponibilidade(i.disponibilidade, i.prazoProducaoDias)}`}) : null,
            i.mensagem ? el('p', {class: 'erro-campo', role: 'alert', texto: i.mensagem}) : null,
            el('div', {class: 'controle-qtd'},
                el('button', {type: 'button', 'aria-label': `Diminuir quantidade de ${nome}`, texto: '−', 'data-foco': `menos-${i.sku}`,
                    disabled: i.quantidade <= 1, onclick: () => alterar(i.quantidade - 1)}),
                el('output', {'aria-label': 'Quantidade', texto: String(i.quantidade)}),
                el('button', {type: 'button', 'aria-label': `Aumentar quantidade de ${nome}`, texto: '+', 'data-foco': `mais-${i.sku}`,
                    disabled: i.quantidade >= 99, onclick: () => alterar(i.quantidade + 1)}),
                i.subtotal != null ? el('strong', {texto: ` ${reais(i.subtotal)}`}) : null),
            el('div', {}, el('button', {type: 'button', class: 'link-acao', texto: 'Remover',
                'aria-label': `Remover ${nome} do carrinho`, onclick: () => remover(i.sku)}))));
}

iniciar();
