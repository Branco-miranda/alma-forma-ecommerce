/** Minha conta: dados do admin logado e troca de senha. */
import {api} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, avisar, cartao} from '../dom.js';
import {campo, entrada, aoEnviar} from '../formulario.js';

async function iniciar() {
    const tela = await montarLayout('conta', 'Minha conta');
    tela.titulo('Minha conta', tela.admin.email);

    const form = el('form', {autocomplete: 'on'},
        // Campo escondido com o e-mail: ajuda o gerenciador de senhas a salvar a senha nova na conta certa.
        el('input', {type: 'email', name: 'usuario', autocomplete: 'username', value: tela.admin.email, hidden: true}),
        campo('Senha atual', entrada('senhaAtual', {type: 'password', required: true, autocomplete: 'current-password'})),
        campo('Nova senha', entrada('novaSenha', {type: 'password', required: true, minlength: 8, maxlength: 72,
            autocomplete: 'new-password'}), 'Pelo menos 8 caracteres. Prefira uma frase longa ou uma senha gerada.'),
        campo('Repita a nova senha', entrada('confirmacao', {type: 'password', required: true, minlength: 8,
            maxlength: 72, autocomplete: 'new-password'})),
        el('button', {class: 'btn btn-primary', type: 'submit', texto: 'Trocar senha'}));

    aoEnviar(form, async () => {
        const confirmacao = form.elements.confirmacao;
        if (form.elements.novaSenha.value !== confirmacao.value) {
            confirmacao.setCustomValidity('As duas senhas novas não são iguais.');
            confirmacao.reportValidity();
            confirmacao.addEventListener('input', () => confirmacao.setCustomValidity(''), {once: true});
            return;
        }
        await api.put('/api/admin/eu/senha', {
            senhaAtual: form.elements.senhaAtual.value,
            novaSenha: form.elements.novaSenha.value,
        });
        form.reset();
        avisar('Senha alterada.');
    });

    substituir(tela.conteudo, el('div', {class: 'row row-cards'},
        el('div', {class: 'col-lg-6'}, cartao('Trocar senha', el('div', {},
            el('p', {class: 'af-subtitulo', texto: 'Depois de 5 senhas atuais erradas, a troca fica bloqueada por '
                + '15 minutos, como o login.'}),
            form)))));
}

iniciar().catch(() => {});
