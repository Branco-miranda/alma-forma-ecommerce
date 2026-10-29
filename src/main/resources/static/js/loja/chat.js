/**
 * Janela de chat de atendimento, em todas as páginas da vitrine (montada por layout.js).
 *
 * O navegador fala SÓ com a loja (/api/chat): nunca com o agente de IA, e nunca vê a chave dele.
 * - Envia a pergunta, depois consulta a resposta a cada 2 s, mostrando a posição estimada na fila.
 * - Desiste depois de ~5 minutos sem resposta, com botão para tentar de novo.
 * - Guarda no navegador só o token da conversa; o histórico fica no servidor.
 * - Todo texto entra como textContent (nunca innerHTML).
 */
import {api} from './api.js';
import {el, substituir} from './dom.js';

const CHAVE_CONVERSA = 'almaforma.chat.conversa.v1';
const CHAVE_ABERTO = 'almaforma.chat.aberto';
const INTERVALO_MS = 2000;
const DESISTIR_APOS_MS = 5 * 60 * 1000;
const TAMANHO_MAXIMO = 2000;
const PENDENTES = ['ENVIANDO', 'NA_FILA', 'PROCESSANDO'];

const MENSAGEM_DEMORA = 'A resposta está demorando mais que o normal.';
const MENSAGEM_ERRO = 'Não conseguimos enviar sua pergunta agora. Tente de novo em instantes.';

// O localStorage pode estar bloqueado (janela anônima): o chat funciona, só não lembra a conversa.
function ler(armazenamento, chave) {
    try {
        return armazenamento.getItem(chave);
    } catch {
        return null;
    }
}

function gravar(armazenamento, chave, valor) {
    try {
        if (valor === null) {
            armazenamento.removeItem(chave);
        } else {
            armazenamento.setItem(chave, valor);
        }
    } catch {
        // sem armazenamento: vale só enquanto a página estiver aberta
    }
}

export function montarChat() {
    let conversa = ler(localStorage, CHAVE_CONVERSA);
    let carregado = false;
    let aguardando = false;
    let sequencia = 0;

    const botaoAbrir = el('button', {class: 'botao botao-escuro chat-botao', type: 'button',
        'aria-expanded': 'false', 'aria-controls': 'chat-janela', texto: 'Dúvidas? Fale conosco'});
    const botaoFechar = el('button', {class: 'botao chat-fechar', type: 'button', texto: 'Fechar'});
    const lista = el('div', {class: 'chat-mensagens', role: 'log', 'aria-label': 'Mensagens do atendimento'},
        el('p', {class: 'chat-balao chat-loja',
            texto: 'Olá! Tire aqui suas dúvidas sobre produtos, prazos, frete e encomendas.'}));
    const campo = el('textarea', {id: 'chat-texto', name: 'texto', rows: 2, maxlength: TAMANHO_MAXIMO, required: true,
        placeholder: 'Escreva sua pergunta'});
    const botaoEnviar = el('button', {class: 'botao botao-escuro', type: 'submit', texto: 'Enviar'});
    const formulario = el('form', {class: 'chat-formulario', novalidate: true},
        el('label', {class: 'visualmente-oculto', for: 'chat-texto', texto: 'Sua pergunta'}),
        campo, botaoEnviar);
    const janela = el('section', {id: 'chat-janela', class: 'chat-janela', role: 'dialog', 'aria-modal': 'false',
        'aria-labelledby': 'chat-titulo', hidden: true},
        el('div', {class: 'chat-topo'},
            el('div', {},
                el('h2', {id: 'chat-titulo', texto: 'Atendimento'}),
                el('p', {class: 'suave', texto: 'Respostas automáticas. Não envie CPF, senhas nem dados de cartão.'})),
            botaoFechar),
        lista, formulario);

    document.body.append(botaoAbrir, janela);

    botaoAbrir.addEventListener('click', () => abrir(true));
    botaoFechar.addEventListener('click', () => fechar(true));
    janela.addEventListener('keydown', evento => {
        if (evento.key === 'Escape') {
            fechar(true);
        }
    });
    formulario.addEventListener('submit', evento => {
        evento.preventDefault();
        const texto = campo.value.trim();
        if (!texto || aguardando) {
            campo.focus();
            return;
        }
        campo.value = '';
        enviar(texto);
    });
    // Enter envia; Shift+Enter quebra a linha.
    campo.addEventListener('keydown', evento => {
        if (evento.key === 'Enter' && !evento.shiftKey && !evento.isComposing) {
            evento.preventDefault();
            formulario.requestSubmit();
        }
    });

    // Continua aberta ao trocar de página.
    if (ler(sessionStorage, CHAVE_ABERTO) === '1') {
        abrir(false);
    }

    function abrir(focar) {
        janela.hidden = false;
        botaoAbrir.hidden = true;
        botaoAbrir.setAttribute('aria-expanded', 'true');
        gravar(sessionStorage, CHAVE_ABERTO, '1');
        if (!carregado) {
            carregado = true;
            carregarConversa();
        }
        if (focar) {
            campo.focus();
        }
    }

    function fechar(focar) {
        janela.hidden = true;
        botaoAbrir.hidden = false;
        botaoAbrir.setAttribute('aria-expanded', 'false');
        gravar(sessionStorage, CHAVE_ABERTO, null);
        if (focar) {
            botaoAbrir.focus();
        }
    }

    async function carregarConversa() {
        if (!conversa) {
            return;
        }
        try {
            const dados = await api.get(`/api/chat/conversas/${encodeURIComponent(conversa)}`);
            for (const m of dados.mensagens) {
                const item = novoItem(m.pergunta, m);
                if (PENDENTES.includes(m.status)) {
                    acompanhar(item);
                }
            }
        } catch (erro) {
            if (erro.status === 404) {
                // Conversa apagada (mais de 90 dias parada): a próxima pergunta abre outra.
                conversa = null;
                gravar(localStorage, CHAVE_CONVERSA, null);
            }
        }
    }

    async function enviar(texto) {
        const item = novoItem(texto, {status: 'ENVIANDO', criadaEm: new Date().toISOString()});
        definirAguardando(true);
        try {
            const resposta = await api.post('/api/chat', {conversa, texto});
            guardarConversa(resposta.conversa);
            atualizar(item, resposta);
            if (PENDENTES.includes(resposta.status)) {
                acompanhar(item);
            } else {
                definirAguardando(false);
            }
        } catch (erro) {
            // 503 (agente fora do ar ou fila cheia) traz a conversa: a próxima tentativa continua nela.
            guardarConversa(erro.dados && erro.dados.conversa);
            const podeTentar = erro.status !== 429 && erro.status !== 400;
            atualizar(item, {status: 'FALHOU', aviso: erro.message || MENSAGEM_ERRO, podeTentar});
            definirAguardando(false);
        }
    }

    /** Consulta a resposta a cada 2 s, uma consulta por vez, até chegar ou passar de ~5 minutos. */
    function acompanhar(item) {
        definirAguardando(true);
        const inicio = Date.parse(item.dados.criadaEm) || Date.now();
        const passo = async () => {
            if (Date.now() - inicio > DESISTIR_APOS_MS) {
                atualizar(item, {...item.dados, status: 'DESISTIU', aviso: MENSAGEM_DEMORA, podeTentar: true});
                definirAguardando(false);
                return;
            }
            try {
                const dados = await api.get(`/api/chat/${encodeURIComponent(item.dados.id)}`);
                atualizar(item, dados);
                if (!PENDENTES.includes(dados.status)) {
                    definirAguardando(false);
                    return;
                }
            } catch (erro) {
                if (erro.status === 404) {
                    atualizar(item, {status: 'FALHOU', aviso: 'A resposta desta pergunta se perdeu. Tente enviar de novo.',
                        podeTentar: true});
                    definirAguardando(false);
                    return;
                }
                // Sem conexão ou erro passageiro: tenta de novo na próxima volta.
            }
            setTimeout(passo, INTERVALO_MS);
        };
        setTimeout(passo, INTERVALO_MS);
    }

    function guardarConversa(token) {
        if (token && token !== conversa) {
            conversa = token;
            gravar(localStorage, CHAVE_CONVERSA, token);
        }
    }

    function definirAguardando(valor) {
        aguardando = valor;
        botaoEnviar.disabled = valor;
        botaoEnviar.textContent = valor ? 'Aguarde…' : 'Enviar';
    }

    /** Uma pergunta na lista: o balão do cliente e, embaixo, a situação ou a resposta. */
    function novoItem(pergunta, dados) {
        const situacao = el('div', {class: 'chat-situacao'});
        const item = {chave: ++sequencia, pergunta, dados: {}, situacao};
        lista.append(el('div', {class: 'chat-item'}, el('p', {class: 'chat-balao chat-cliente', texto: pergunta}), situacao));
        atualizar(item, dados);
        return item;
    }

    function atualizar(item, dados) {
        item.dados = {...item.dados, ...dados};
        substituir(item.situacao, conteudoSituacao(item));
        lista.scrollTop = lista.scrollHeight;
    }

    function conteudoSituacao(item) {
        const d = item.dados;
        switch (d.status) {
            case 'RESPONDIDA':
                return el('p', {class: 'chat-balao chat-loja', texto: d.resposta});
            case 'ENVIANDO':
                return el('p', {class: 'chat-status', texto: 'Enviando…'});
            case 'NA_FILA':
                return el('p', {class: 'chat-status', texto: textoFila(d.aFrente)});
            case 'PROCESSANDO':
                return el('p', {class: 'chat-status', texto: 'Escrevendo a resposta…'});
            default: // FALHOU ou DESISTIU
                return el('div', {class: 'aviso aviso-erro', role: 'alert'},
                    el('p', {texto: d.aviso || MENSAGEM_ERRO}),
                    d.podeTentar !== false && !item.reenviada && el('button', {class: 'botao', type: 'button',
                        texto: 'Tentar de novo', onclick: () => tentarDeNovo(item)}));
        }
    }

    function tentarDeNovo(item) {
        if (aguardando) {
            return;
        }
        item.reenviada = true;
        substituir(item.situacao, conteudoSituacao(item));
        enviar(item.pergunta);
    }
}

function textoFila(aFrente) {
    if (aFrente === undefined || aFrente === null) {
        return 'Sua pergunta está na fila…';
    }
    if (aFrente === 0) {
        return 'Sua pergunta é a próxima da fila…';
    }
    return `Sua pergunta está na fila: há cerca de ${aFrente} ${aFrente === 1 ? 'pergunta' : 'perguntas'} antes dela.`;
}
