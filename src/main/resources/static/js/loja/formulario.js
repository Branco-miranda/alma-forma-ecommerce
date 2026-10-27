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
