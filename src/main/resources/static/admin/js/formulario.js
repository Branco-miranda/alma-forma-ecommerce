/**
 * Formulários: validação no navegador (atributos required, min, max, maxlength, type...) antes de
 * enviar, e exibição dos erros por campo devolvidos pelo back-end ({"campos": {"nome": "..."}}).
 * O back-end valida tudo de novo: a validação daqui é só para avisar mais rápido.
 */
import {el} from './dom.js';
import {ErroApi} from './api.js';

let contadorDeIds = 0;

/** IDs únicos: a mesma tela pode ter vários formulários com campos de mesmo nome. */
function idUnico(nome) {
    contadorDeIds += 1;
    return `campo-${nome}-${contadorDeIds}`;
}

/** Campo com rótulo, entrada e área de erro, no padrão do Tabler. */
export function campo(rotulo, entrada, ajuda = null, classe = 'mb-3') {
    if (!entrada.id) {
        entrada.id = idUnico(entrada.name || 'x');
    }
    return el('div', {class: classe},
        el('label', {class: 'form-label' + (entrada.required ? ' required' : ''), for: entrada.id, texto: rotulo}),
        entrada,
        el('div', {class: 'invalid-feedback'}),
        ajuda ? el('small', {class: 'form-hint', texto: ajuda}) : null);
}

export function entrada(nome, props = {}) {
    return el('input', {class: 'form-control', name: nome, id: idUnico(nome), ...props});
}

/** Entrada de dinheiro/decimal com até 2 casas. */
export function entradaDecimal(nome, props = {}) {
    return entrada(nome, {type: 'number', step: '0.01', inputmode: 'decimal', ...props});
}

export function entradaInteira(nome, props = {}) {
    return entrada(nome, {type: 'number', step: '1', inputmode: 'numeric', ...props});
}

export function areaTexto(nome, props = {}) {
    return el('textarea', {class: 'form-control', name: nome, id: idUnico(nome), rows: 3, ...props});
}

/** @param opcoes lista de [valor, rótulo] */
export function selecao(nome, opcoes, props = {}) {
    const select = el('select', {class: 'form-select', name: nome, id: idUnico(nome), ...props});
    for (const [valor, rotulo] of opcoes) {
        select.append(el('option', {value: valor, texto: rotulo}));
    }
    return select;
}

/** Valor de texto (aparado) ou null se vazio. */
export function texto(form, nome) {
    const valor = form.elements[nome] ? form.elements[nome].value.trim() : '';
    return valor === '' ? null : valor;
}

/** Valor numérico ou null se vazio. */
export function numeroDe(form, nome) {
    const valor = texto(form, nome);
    return valor === null ? null : Number(valor.replace(',', '.'));
}

export function limparErros(form) {
    form.querySelectorAll('.is-invalid').forEach(e => e.classList.remove('is-invalid'));
    form.querySelectorAll('.invalid-feedback').forEach(e => { e.textContent = ''; });
    const geral = form.querySelector('.af-erro-geral');
    if (geral) {
        geral.remove();
    }
}

function marcarInvalido(entradaInvalida, mensagem) {
    entradaInvalida.classList.add('is-invalid');
    const feedback = entradaInvalida.parentElement.querySelector('.invalid-feedback');
    if (feedback) {
        feedback.textContent = mensagem;
    }
}

function erroGeral(form, mensagem) {
    form.prepend(el('div', {class: 'alert alert-danger af-erro-geral', role: 'alert', texto: mensagem}));
}

/** Validação do navegador (mensagens já em português). Devolve true se está tudo certo. */
export function validar(form) {
    limparErros(form);
    let valido = true;
    for (const elemento of form.elements) {
        if (elemento.willValidate && !elemento.checkValidity()) {
            marcarInvalido(elemento, elemento.validationMessage);
            if (valido) {
                elemento.focus();
            }
            valido = false;
        }
    }
    return valido;
}

/** Mostra os erros devolvidos pela API nos campos (ou no topo, se não houver campo com o nome). */
export function mostrarErroDaApi(form, erro) {
    const campos = erro instanceof ErroApi ? erro.campos : {};
    let algumCampo = false;
    for (const [nome, mensagem] of Object.entries(campos || {})) {
        const alvo = form.elements[nome];
        if (alvo && alvo.classList) {
            marcarInvalido(alvo, mensagem);
            algumCampo = true;
        }
    }
    if (!algumCampo || (erro && erro.status !== 400)) {
        erroGeral(form, erro && erro.message ? erro.message : 'Não foi possível salvar.');
    }
}

/**
 * Liga o envio do formulário: valida, desativa o botão com "Salvando…", chama a ação e mostra
 * erros. A ação recebe o form.
 */
export function aoEnviar(form, acao) {
    form.noValidate = true;
    form.addEventListener('submit', async evento => {
        evento.preventDefault();
        if (!validar(form)) {
            return;
        }
        const botao = form.querySelector('button[type=submit]');
        const textoOriginal = botao ? botao.textContent : '';
        if (botao) {
            botao.disabled = true;
            botao.textContent = botao.dataset.carregando || 'Salvando…';
        }
        try {
            await acao(form);
        } catch (erro) {
            if (erro && !erro.redirecionou) {
                mostrarErroDaApi(form, erro);
            }
        } finally {
            if (botao && botao.isConnected) {
                botao.disabled = false;
                botao.textContent = textoOriginal;
            }
        }
    });
    return form;
}

/** Botão que executa uma ação assíncrona, com estado de carregando e erro via alerta do navegador. */
export function botaoAcao(rotulo, classe, acao, confirmacao = null) {
    const botao = el('button', {type: 'button', class: `btn ${classe}`, texto: rotulo});
    botao.addEventListener('click', async () => {
        if (confirmacao && !window.confirm(confirmacao)) {
            return;
        }
        botao.disabled = true;
        const original = botao.textContent;
        botao.textContent = 'Aguarde…';
        try {
            await acao();
        } catch (erro) {
            if (erro && !erro.redirecionou) {
                window.alert(erro.message || 'Não foi possível concluir.');
            }
        } finally {
            if (botao.isConnected) {
                botao.disabled = false;
                botao.textContent = original;
            }
        }
    });
    return botao;
}
