/**
 * Chamadas à API do back-end.
 *
 * - Sessão por cookie (LOJA_SESSAO): o navegador envia sozinho, porque o painel é servido pelo
 *   mesmo servidor da API.
 * - Todo POST/PUT/DELETE leva o token CSRF, obtido em GET /api/auth/csrf (ver README).
 * - Resposta 401 = sessão expirada ou ausente: vai para o login e volta para a mesma página depois.
 * - Resposta 403 num POST/PUT/DELETE costuma ser token CSRF velho (a sessão expirou e outra foi
 *   criada): busca um token novo e tenta UMA vez de novo.
 */

let tokenCsrf = null;

/** Erro de API com a mensagem do back-end ({"erro"}) e os erros por campo ({"campos"}), se houver. */
export class ErroApi extends Error {
    constructor(status, mensagem, campos = {}, dados = null) {
        super(mensagem);
        this.status = status;
        this.campos = campos;
        this.dados = dados;
    }
}

const MENSAGENS_PADRAO = {
    0: 'Sem conexão com o servidor. Confira a internet e tente de novo.',
    400: 'Confira os dados informados.',
    403: 'Ação não permitida. Recarregue a página e tente de novo.',
    404: 'Não encontrado.',
    409: 'A operação conflita com o estado atual. Recarregue a página.',
    413: 'Arquivo grande demais.',
    415: 'Formato de arquivo não suportado.',
    429: 'Muitas tentativas. Aguarde um pouco.',
    500: 'Erro no servidor. Tente de novo em instantes.',
};

async function obterCsrf(forcar = false) {
    if (!tokenCsrf || forcar) {
        const resposta = await fetch('/api/auth/csrf', {credentials: 'same-origin', headers: {Accept: 'application/json'}});
        if (!resposta.ok) {
            throw new ErroApi(resposta.status, 'Não foi possível iniciar a sessão segura.');
        }
        tokenCsrf = await resposta.json();
    }
    return tokenCsrf;
}

/** Esquece o token CSRF (usado depois do login e do logout). */
export function renovarCsrf() {
    tokenCsrf = null;
}

/** Vai para o login, lembrando a página atual para voltar depois. */
export function irParaLogin() {
    const voltar = location.pathname + location.search + location.hash;
    location.href = '/admin/login.html?voltar=' + encodeURIComponent(voltar);
}

/**
 * @param {string} metodo GET, POST, PUT ou DELETE
 * @param {string} url caminho da API (ex.: "/api/admin/produtos")
 * @param {{corpo?: any, formData?: FormData, redirecionarSeDeslogado?: boolean}} opcoes
 */
export async function requisicao(metodo, url, opcoes = {}, jaRenovouCsrf = false) {
    const {corpo, formData, redirecionarSeDeslogado = true} = opcoes;
    const cabecalhos = {Accept: 'application/json'};
    if (metodo !== 'GET') {
        const csrf = await obterCsrf();
        cabecalhos[csrf.cabecalho] = csrf.token;
    }
    let body;
    if (formData) {
        body = formData; // o navegador define o Content-Type multipart com o boundary
    } else if (corpo !== undefined) {
        cabecalhos['Content-Type'] = 'application/json';
        body = JSON.stringify(corpo);
    }

    let resposta;
    try {
        resposta = await fetch(url, {method: metodo, headers: cabecalhos, body, credentials: 'same-origin'});
    } catch {
        throw new ErroApi(0, MENSAGENS_PADRAO[0]);
    }

    if (resposta.status === 401 && redirecionarSeDeslogado) {
        irParaLogin();
        const erro = new ErroApi(401, 'Sua sessão expirou. Entre de novo.');
        erro.redirecionou = true; // a tela não precisa mostrar este erro: já está indo para o login
        throw erro;
    }
    if (resposta.status === 403 && metodo !== 'GET' && !jaRenovouCsrf) {
        await obterCsrf(true);
        return requisicao(metodo, url, opcoes, true);
    }
    if (resposta.status === 204) {
        return null;
    }

    const tipo = resposta.headers.get('Content-Type') || '';
    const dados = tipo.includes('application/json') ? await resposta.json().catch(() => null) : null;
    if (!resposta.ok) {
        const mensagem = (dados && dados.erro) || MENSAGENS_PADRAO[resposta.status] || MENSAGENS_PADRAO[500];
        throw new ErroApi(resposta.status, mensagem, (dados && dados.campos) || {}, dados);
    }
    return dados;
}

export const api = {
    get: (url, opcoes) => requisicao('GET', url, opcoes),
    post: (url, corpo, opcoes = {}) => requisicao('POST', url, {...opcoes, corpo}),
    put: (url, corpo, opcoes = {}) => requisicao('PUT', url, {...opcoes, corpo}),
    delete: (url, opcoes) => requisicao('DELETE', url, opcoes),
    enviarArquivo: (url, formData) => requisicao('POST', url, {formData}),
};

/** Monta uma query string ignorando valores vazios. Aceita listas (repete o parâmetro). */
export function query(parametros) {
    const busca = new URLSearchParams();
    for (const [chave, valor] of Object.entries(parametros)) {
        const valores = Array.isArray(valor) ? valor : [valor];
        for (const v of valores) {
            if (v !== undefined && v !== null && v !== '') {
                busca.append(chave, String(v));
            }
        }
    }
    const texto = busca.toString();
    return texto ? '?' + texto : '';
}
