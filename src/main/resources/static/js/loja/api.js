/**
 * Chamadas aos endpoints PÚBLICOS da API. POSTs levam o token CSRF (GET /api/auth/csrf), como
 * exige o back-end para todo POST, mesmo sem login.
 */

let tokenCsrf = null;

export class ErroApi extends Error {
    constructor(status, mensagem, campos = {}, dados = null) {
        super(mensagem);
        this.status = status;
        this.campos = campos;
        this.dados = dados;
    }
}

const MENSAGENS = {
    0: 'Sem conexão. Confira a internet e tente de novo.',
    404: 'Não encontrado.',
    413: 'Arquivo grande demais.',
    415: 'Formato de arquivo não suportado. Envie JPEG, PNG ou WEBP.',
    429: 'Muitas tentativas seguidas. Tente de novo mais tarde.',
    500: 'Algo deu errado do nosso lado. Tente de novo em instantes.',
};

async function csrf(forcar = false) {
    if (!tokenCsrf || forcar) {
        const resposta = await fetch('/api/auth/csrf', {credentials: 'same-origin', headers: {Accept: 'application/json'}});
        if (!resposta.ok) {
            throw new ErroApi(resposta.status, MENSAGENS[500]);
        }
        tokenCsrf = await resposta.json();
    }
    return tokenCsrf;
}

async function requisicao(metodo, url, {corpo, formData} = {}, jaRenovou = false) {
    const cabecalhos = {Accept: 'application/json'};
    if (metodo !== 'GET') {
        const token = await csrf();
        cabecalhos[token.cabecalho] = token.token;
    }
    let body;
    if (formData) {
        body = formData;
    } else if (corpo !== undefined) {
        cabecalhos['Content-Type'] = 'application/json';
        body = JSON.stringify(corpo);
    }

    let resposta;
    try {
        resposta = await fetch(url, {method: metodo, headers: cabecalhos, body, credentials: 'same-origin'});
    } catch {
        throw new ErroApi(0, MENSAGENS[0]);
    }
    // Token CSRF velho (sessão expirou): pega outro e tenta uma vez.
    if (resposta.status === 403 && metodo !== 'GET' && !jaRenovou) {
        await csrf(true);
        return requisicao(metodo, url, {corpo, formData}, true);
    }
    const tipo = resposta.headers.get('Content-Type') || '';
    const dados = tipo.includes('application/json') ? await resposta.json().catch(() => null) : null;
    if (!resposta.ok) {
        throw new ErroApi(resposta.status, (dados && dados.erro) || MENSAGENS[resposta.status] || MENSAGENS[500],
            (dados && dados.campos) || {}, dados);
    }
    return dados;
}

export const api = {
    get: url => requisicao('GET', url),
    post: (url, corpo) => requisicao('POST', url, {corpo}),
    enviarFormulario: (url, formData) => requisicao('POST', url, {formData}),
};

export function query(parametros) {
    const busca = new URLSearchParams();
    for (const [chave, valor] of Object.entries(parametros)) {
        if (valor !== undefined && valor !== null && valor !== '') {
            busca.append(chave, String(valor));
        }
    }
    const texto = busca.toString();
    return texto ? '?' + texto : '';
}

/**
 * Funil de compra: avisa o servidor que uma etapa aconteceu (produto visto, carrinho, checkout).
 * Não manda nada que identifique o visitante. Falhas são ignoradas: nunca atrapalham a compra.
 */
export function registrarFunil(etapa) {
    api.post('/api/funil', {etapa}).catch(() => {});
}

let lojaEmCache = null;

/** Nome da loja (GET /api/loja), buscado uma vez por página. */
export async function dadosDaLoja() {
    if (!lojaEmCache) {
        lojaEmCache = api.get('/api/loja').catch(() => ({nome: 'Alma Forma'}));
    }
    return lojaEmCache;
}
