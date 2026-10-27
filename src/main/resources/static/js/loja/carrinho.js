/**
 * Carrinho guardado no navegador (localStorage). Guarda SÓ o SKU da variante e a quantidade:
 * preço, nome e disponibilidade são sempre buscados no servidor (POST /api/carrinho/conferir).
 * Assim, mexer no localStorage nunca muda o preço.
 */

const CHAVE = 'almaforma.carrinho.v1';
const QUANTIDADE_MAXIMA = 99;
const EVENTO = 'carrinho-alterado';

/** Lê o carrinho; se o navegador bloquear o localStorage (modo privado, por exemplo), começa vazio. */
export function lerCarrinho() {
    try {
        const dados = JSON.parse(localStorage.getItem(CHAVE) || '[]');
        return Array.isArray(dados)
            ? dados.filter(i => i && typeof i.sku === 'string' && Number.isInteger(i.quantidade) && i.quantidade > 0)
            : [];
    } catch {
        return [];
    }
}

function salvar(itens) {
    try {
        localStorage.setItem(CHAVE, JSON.stringify(itens.map(i => ({sku: i.sku, quantidade: i.quantidade}))));
    } catch {
        // Sem localStorage: o carrinho vale só enquanto a página estiver aberta.
    }
    window.dispatchEvent(new CustomEvent(EVENTO));
}

export function adicionar(sku, quantidade) {
    const itens = lerCarrinho();
    const existente = itens.find(i => i.sku === sku);
    if (existente) {
        existente.quantidade = Math.min(existente.quantidade + quantidade, QUANTIDADE_MAXIMA);
    } else {
        itens.push({sku, quantidade: Math.min(quantidade, QUANTIDADE_MAXIMA)});
    }
    salvar(itens);
}

export function definirQuantidade(sku, quantidade) {
    const itens = lerCarrinho();
    const item = itens.find(i => i.sku === sku);
    if (item) {
        item.quantidade = Math.max(1, Math.min(quantidade, QUANTIDADE_MAXIMA));
        salvar(itens);
    }
}

export function remover(sku) {
    salvar(lerCarrinho().filter(i => i.sku !== sku));
}

/** Esvazia o carrinho (depois que o pedido é criado). */
export function limparCarrinho() {
    salvar([]);
}

export function totalDeItens() {
    return lerCarrinho().reduce((total, i) => total + i.quantidade, 0);
}

export function aoAlterar(funcao) {
    window.addEventListener(EVENTO, funcao);
    // Outra aba mexeu no carrinho.
    window.addEventListener('storage', evento => {
        if (evento.key === CHAVE) {
            funcao();
        }
    });
}
