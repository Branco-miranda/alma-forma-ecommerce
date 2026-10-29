/**
 * Construção de interface SEM innerHTML: todo texto vindo da API entra como textContent (o
 * navegador o trata como texto, nunca como HTML), o que impede injeção de código (XSS).
 */

/**
 * Cria um elemento. Ex.: el('a', {class: 'btn', href: 'x.html', texto: 'Abrir'})
 * Propriedades: class, texto, on<evento> (ouvinte), dataset, booleanos (true = atributo vazio).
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
        } else if (chave === 'dataset') {
            Object.assign(elemento.dataset, valor);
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

/** Acrescenta filhos (nós ou textos; nulos são ignorados). */
export function acrescentar(pai, filhos) {
    for (const filho of [filhos].flat(Infinity)) {
        if (filho === undefined || filho === null || filho === false) {
            continue;
        }
        pai.append(filho instanceof Node ? filho : document.createTextNode(String(filho)));
    }
    return pai;
}

/** Troca todo o conteúdo de um elemento. */
export function substituir(pai, ...filhos) {
    pai.replaceChildren();
    return acrescentar(pai, filhos);
}

/** Só aceita links http(s) ou caminhos do próprio site (bloqueia "javascript:" e afins). */
export function urlSegura(url) {
    if (typeof url !== 'string') {
        return null;
    }
    if (url.startsWith('/') && !url.startsWith('//')) {
        return url;
    }
    try {
        const u = new URL(url);
        return u.protocol === 'http:' || u.protocol === 'https:' ? u.href : null;
    } catch {
        return null;
    }
}

// ---------- Ícones próprios (traços simples em SVG) ----------

const SVG = 'http://www.w3.org/2000/svg';
const ICONES = {
    inicio: [['path', {d: 'M3 11l9-8 9 8'}], ['path', {d: 'M5 10v10h14V10'}], ['path', {d: 'M10 20v-6h4v6'}]],
    pedidos: [['path', {d: 'M6 8h12l-1 12H7z'}], ['path', {d: 'M9 8V6a3 3 0 0 1 6 0v2'}]],
    produtos: [['path', {d: 'M12 3l8 4.5v9L12 21l-8-4.5v-9z'}], ['path', {d: 'M12 12l8-4.5'}],
        ['path', {d: 'M12 12v9'}], ['path', {d: 'M12 12L4 7.5'}]],
    filamentos: [['circle', {cx: 12, cy: 12, r: 9}], ['circle', {cx: 12, cy: 12, r: 3}], ['path', {d: 'M12 3v6'}]],
    producao: [['path', {d: 'M6 9V3h12v6'}], ['rect', {x: 3, y: 9, width: 18, height: 8, rx: 2}],
        ['path', {d: 'M7 17v4h10v-4'}]],
    encomendas: [['path', {d: 'M4 4h16v12H4z'}], ['path', {d: 'M4 13h4l2 3h4l2-3h4'}], ['path', {d: 'M9 20h6'}]],
    configuracoes: [['path', {d: 'M4 6h10'}], ['path', {d: 'M18 6h2'}], ['circle', {cx: 16, cy: 6, r: 2}],
        ['path', {d: 'M4 12h4'}], ['path', {d: 'M12 12h8'}], ['circle', {cx: 10, cy: 12, r: 2}],
        ['path', {d: 'M4 18h12'}], ['path', {d: 'M20 18h0'}], ['circle', {cx: 18, cy: 18, r: 2}]],
    privacidade: [['path', {d: 'M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z'}], ['path', {d: 'M9 12l2 2 4-4'}]],
    conta: [['circle', {cx: 12, cy: 8, r: 4}], ['path', {d: 'M4 21c0-4 4-6 8-6s8 2 8 6'}]],
    busca: [['circle', {cx: 11, cy: 11, r: 7}], ['path', {d: 'M20 20l-4-4'}]],
    sair: [['path', {d: 'M14 4h5v16h-5'}], ['path', {d: 'M10 8l-4 4 4 4'}], ['path', {d: 'M6 12h10'}]],
    cima: [['path', {d: 'M12 19V5'}], ['path', {d: 'M6 11l6-6 6 6'}]],
    baixo: [['path', {d: 'M12 5v14'}], ['path', {d: 'M6 13l6 6 6-6'}]],
    mais: [['path', {d: 'M12 5v14'}], ['path', {d: 'M5 12h14'}]],
};

export function icone(nome) {
    const svg = document.createElementNS(SVG, 'svg');
    svg.setAttribute('viewBox', '0 0 24 24');
    svg.setAttribute('class', 'af-icone');
    svg.setAttribute('aria-hidden', 'true');
    for (const [tag, atributos] of ICONES[nome] || []) {
        const forma = document.createElementNS(SVG, tag);
        for (const [chave, valor] of Object.entries(atributos)) {
            forma.setAttribute(chave, String(valor));
        }
        svg.append(forma);
    }
    return svg;
}

// ---------- Estados de tela ----------

export function carregando(texto = 'Carregando…') {
    return el('div', {class: 'af-carregando', role: 'status'},
        el('span', {class: 'spinner-border spinner-border-sm', 'aria-hidden': 'true'}), texto);
}

export function vazio(texto) {
    return el('div', {class: 'af-vazio', texto});
}

/** Caixa de erro com botão opcional de "tentar de novo". */
export function caixaErro(erro, tentarDeNovo) {
    const mensagem = erro && erro.message ? erro.message : 'Algo deu errado.';
    return el('div', {class: 'alert alert-danger', role: 'alert'},
        el('div', {texto: mensagem}),
        tentarDeNovo ? el('button', {class: 'btn btn-sm btn-outline-danger mt-2', type: 'button',
            texto: 'Tentar de novo', onclick: tentarDeNovo}) : null);
}

export function alerta(tipo, ...conteudo) {
    return el('div', {class: `alert alert-${tipo}`, role: 'alert'}, ...conteudo);
}

/** Cartão do Tabler: título, conteúdo e ações opcionais no cabeçalho. */
export function cartao(titulo, corpo, acoes = null, classeExtra = '') {
    return el('div', {class: `card ${classeExtra}`.trim()},
        titulo ? el('div', {class: 'card-header'},
            el('h3', {class: 'card-title', texto: titulo}),
            acoes ? el('div', {class: 'card-actions'}, acoes) : null) : null,
        el('div', {class: 'card-body'}, corpo));
}

export function badge(texto, cor = 'secondary') {
    return el('span', {class: `badge bg-${cor}-lt`, texto});
}

/** Aviso rápido no canto da tela (ex.: "Salvo."). */
export function avisar(texto) {
    const aviso = el('div', {class: 'af-toast', role: 'status', texto});
    document.body.append(aviso);
    setTimeout(() => aviso.remove(), 3000);
}

// ---------- Formatação ----------

const FORMATO_REAIS = new Intl.NumberFormat('pt-BR', {style: 'currency', currency: 'BRL'});
const FORMATO_NUMERO = new Intl.NumberFormat('pt-BR', {maximumFractionDigits: 2});

export function reais(valor) {
    return valor === null || valor === undefined || valor === '' ? '—' : FORMATO_REAIS.format(Number(valor));
}

export function numero(valor) {
    return valor === null || valor === undefined ? '—' : FORMATO_NUMERO.format(Number(valor));
}

export function gramas(valor) {
    return valor === null || valor === undefined ? '—' : FORMATO_NUMERO.format(Number(valor)) + ' g';
}

export function percentual(valor) {
    return valor === null || valor === undefined ? '—' : FORMATO_NUMERO.format(Number(valor)) + '%';
}

/** 150 → "2 h 30 min". */
export function duracao(minutos) {
    const total = Math.round(Number(minutos) || 0);
    const h = Math.floor(total / 60);
    const m = total % 60;
    if (h === 0) {
        return `${m} min`;
    }
    return m === 0 ? `${h} h` : `${h} h ${m} min`;
}

/** Data e hora local a partir de um instante ISO. */
export function dataHora(iso) {
    return iso ? new Date(iso).toLocaleString('pt-BR', {dateStyle: 'short', timeStyle: 'short'}) : '—';
}

/** "2026-11-05" → "05/11/2026" (sem passar por Date, para não mudar de dia por causa do fuso). */
export function data(isoData) {
    if (!isoData) {
        return '—';
    }
    const [ano, mes, dia] = isoData.split('-');
    return `${dia}/${mes}/${ano}`;
}

/** Converte texto de valor ("12,50" ou "12.50") em centavos inteiros, para contas sem erro de arredondamento. */
export function centavos(valor) {
    if (valor === null || valor === undefined || valor === '') {
        return null;
    }
    const n = Number(String(valor).replace(',', '.'));
    return Number.isFinite(n) ? Math.round(n * 100) : null;
}

/** Lê parâmetros da URL da página. */
export function parametro(nome) {
    return new URLSearchParams(location.search).get(nome);
}
