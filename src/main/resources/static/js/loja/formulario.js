/**
 * Formulários da vitrine: validação do navegador (mensagens em português) antes de enviar e
 * exibição dos erros por campo devolvidos pelo back-end ({"campos": {...}}).
 */
import {el} from './dom.js';

let contador = 0;

/** Campo com rótulo, entrada, dica opcional e área de erro ligada por aria-describedby. */
export function campo(rotulo, entrada, dica = null) {
    contador += 1;
    entrada.id = entrada.id || `campo-${entrada.name}-${contador}`;
    const idErro = `${entrada.id}-erro`;
    const idDica = dica ? `${entrada.id}-dica` : null;
    entrada.setAttribute('aria-describedby', [idDica, idErro].filter(Boolean).join(' '));
    return el('div', {class: 'campo'},
        el('label', {for: entrada.id, class: entrada.required ? 'obrigatorio' : null, texto: rotulo}),
        entrada,
        dica ? el('p', {class: 'dica', id: idDica, texto: dica}) : null,
        el('p', {class: 'erro-campo', id: idErro}));
}

function marcar(entrada, mensagem) {
    entrada.setAttribute('aria-invalid', 'true');
    const erro = document.getElementById(`${entrada.id}-erro`);
    if (erro) {
        erro.textContent = mensagem;
    }
}

export function limparErros(form) {
    form.querySelectorAll('[aria-invalid]').forEach(e => e.removeAttribute('aria-invalid'));
    form.querySelectorAll('.erro-campo').forEach(e => { e.textContent = ''; });
}

/** Valida com as regras do HTML (required, maxlength, type=email...). Foca o primeiro erro. */
export function validar(form) {
    limparErros(form);
    let primeiro = null;
    for (const entrada of form.elements) {
        if (entrada.willValidate && !entrada.checkValidity()) {
            marcar(entrada, entrada.validationMessage);
            primeiro = primeiro || entrada;
        }
    }
    if (primeiro) {
        primeiro.focus();
    }
    return !primeiro;
}

/**
 * Validação durante o preenchimento: ao sair de um campo, ele é conferido; enquanto o cliente
 * corrige um campo marcado com erro, a mensagem some assim que fica válido.
 */
export function validarAoDigitar(form) {
    const conferir = entrada => {
        if (!entrada.willValidate) {
            return;
        }
        const erro = document.getElementById(`${entrada.id}-erro`);
        if (entrada.checkValidity()) {
            entrada.removeAttribute('aria-invalid');
            if (erro) {
                erro.textContent = '';
            }
        } else {
            marcar(entrada, entrada.validationMessage);
        }
    };
    form.addEventListener('focusout', evento => {
        if (evento.target.value !== '') {
            conferir(evento.target);
        }
    });
    form.addEventListener('input', evento => {
        if (evento.target.getAttribute('aria-invalid') === 'true') {
            conferir(evento.target);
        }
    });
}

/** Marca um campo com uma mensagem própria (ex.: "CEP não encontrado"). */
export function marcarCampo(entrada, mensagem) {
    marcar(entrada, mensagem);
}

/** Erros por campo vindos da API. Devolve true se algum campo foi marcado. */
export function mostrarErrosDaApi(form, campos) {
    let algum = false;
    for (const [nome, mensagem] of Object.entries(campos || {})) {
        const entrada = form.elements[nome];
        if (entrada && entrada.setAttribute) {
            marcar(entrada, mensagem);
            algum = true;
        }
    }
    return algum;
}
