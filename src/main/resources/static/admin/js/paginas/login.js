import {api, renovarCsrf} from '../api.js';
import {aoEnviar} from '../formulario.js';

/** Só volta para páginas do próprio painel (evita redirecionar para outro site). */
function destinoSeguro() {
    const voltar = new URLSearchParams(location.search).get('voltar');
    return voltar && voltar.startsWith('/admin/') && !voltar.startsWith('//') ? voltar : '/admin/index.html';
}

async function iniciar() {
    api.get('/api/loja').then(loja => {
        document.getElementById('nome-loja').textContent = loja.nome;
        document.title = `Entrar · ${loja.nome}`;
    }).catch(() => {});

    // Já está logado? Vai direto.
    try {
        await api.get('/api/admin/eu', {redirecionarSeDeslogado: false});
        location.replace(destinoSeguro());
        return;
    } catch {
        // sem sessão: mostra o formulário
    }

    const form = document.getElementById('form-login');
    aoEnviar(form, async () => {
        await api.post('/api/auth/login', {
            email: form.elements.email.value.trim(),
            senha: form.elements.senha.value,
        }, {redirecionarSeDeslogado: false});
        // O ID da sessão muda no login; pega um token CSRF novo nas próximas chamadas.
        renovarCsrf();
        location.replace(destinoSeguro());
    });
}

iniciar();
