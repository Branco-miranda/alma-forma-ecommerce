/**
 * Construção da interface SEM innerHTML: textos da API entram como textContent, então nunca são
 * interpretados como HTML (proteção contra XSS).
 */

export function el(tag, props = {}, ...filhos) {
    const elemento = document.createElement(tag);
    for (const [chave, valor] of Object.entries(props || {})) {
        if (valor === undefined || valor === null || valor === false) {
            continue;
        }
        if (chave === 'class') {
            elemento.className = valor;
        } else if (chave === 'texto') {
            elemento.textContent = String(valor);
        } else if (chave.startsWith('on') && typeof valor === 'function') {
            elemento.addEventListener(chave.slice(2), valor);
        } else if (chave === 'value') {
            elemento.value = valor;
        } else if (valor === true) {
            elemento.setAttribute(chave, '');
        } else {
            elemento.setAttribute(chave, String(valor));
        }
    }
    acrescentar(elemento, filhos);
    return elemento;
}

export function acrescentar(pai, filhos) {
    for (const filho of [filhos].flat(Infinity)) {
        if (filho === undefined || filho === null || filho === false) {
            continue;
        }
        pai.append(filho instanceof Node ? filho : document.createTextNode(String(filho)));
    }
    return pai;
}

export function substituir(pai, ...filhos) {
    pai.replaceChildren();
    return acrescentar(pai, filhos);
}

/** Só aceita caminhos do próprio site ou http(s). */
export function urlSegura(url) {
    if (typeof url !== 'string') {
        return null;
    }
    if (url.startsWith('/') && !url.startsWith('//')) {
        return url;
    }
    try {
        const u = new URL(url);
        return u.protocol === 'https:' || u.protocol === 'http:' ? u.href : null;
    } catch {
        return null;
    }
}

export const PLACEHOLDER = '/img/placeholder-produto.svg';

/**
 * Imagem com carregamento lento. Sem foto, mostra o placeholder. width/height evitam que a página
 * "pule" enquanto a imagem carrega.
 */
export function imagem(url, alt, {tamanho = 600, ansiosa = false} = {}) {
    const img = el('img', {
        src: urlSegura(url) || PLACEHOLDER,
        alt: url ? alt : `${alt} (foto em breve)`,
        width: tamanho, height: tamanho,
        loading: ansiosa ? 'eager' : 'lazy',
        decoding: 'async',
    });
    img.addEventListener('error', () => {
        if (!img.src.endsWith(PLACEHOLDER)) {
            img.src = PLACEHOLDER;
        }
    }, {once: true});
    return img;
}

export function carregando(texto = 'Carregando…') {
    return el('p', {class: 'carregando', role: 'status', texto});
}

export function aviso(texto, tipo = '') {
    return el('div', {class: `aviso ${tipo ? 'aviso-' + tipo : ''}`.trim(), role: tipo === 'erro' ? 'alert' : 'status'}, texto);
}

const REAIS = new Intl.NumberFormat('pt-BR', {style: 'currency', currency: 'BRL'});

export function reais(valor) {
    return valor === null || valor === undefined ? '—' : REAIS.format(Number(valor));
}

export function dataHora(iso) {
    return iso ? new Date(iso).toLocaleString('pt-BR', {dateStyle: 'short', timeStyle: 'short'}) : '—';
}

/** "2026-11-05" → "05/11/2026" sem passar por Date (evita mudar de dia por causa do fuso). */
export function data(isoData) {
    if (!isoData) {
        return '—';
    }
    const [ano, mes, dia] = isoData.split('-');
    return `${dia}/${mes}/${ano}`;
}

export function parametro(nome) {
    return new URLSearchParams(location.search).get(nome);
}

/** Texto curto de disponibilidade, usado em cards, produto e carrinho. */
export function textoDisponibilidade(disponibilidade, prazoDias) {
    if (disponibilidade === 'SOB_ENCOMENDA') {
        return prazoDias ? `Sob encomenda · produzido em até ${prazoDias} dia${prazoDias > 1 ? 's' : ''}` : 'Sob encomenda';
    }
    return 'Pronta entrega';
}

/** Atualiza title e meta description da página (o nome da loja vem da API). */
export function definirMetadados(titulo, descricao, nomeLoja) {
    document.title = titulo ? `${titulo} · ${nomeLoja}` : nomeLoja;
    if (descricao) {
        let meta = document.querySelector('meta[name="description"]');
        if (!meta) {
            meta = el('meta', {name: 'description'});
            document.head.append(meta);
        }
        meta.setAttribute('content', descricao.length > 160 ? descricao.slice(0, 157) + '…' : descricao);
    }
}
