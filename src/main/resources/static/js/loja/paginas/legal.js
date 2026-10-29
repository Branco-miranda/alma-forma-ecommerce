/**
 * Páginas legais (privacidade, termos, trocas, encomendas e prazos). O texto fica no próprio HTML, para ser
 * revisado e editado sem mexer em código; aqui só entram o layout e os dados da empresa das Configurações do
 * painel, nos elementos com data-empresa="nome|razaoSocial|cnpj|endereco|email|whatsapp".
 */
import {montarLayout, linkWhatsapp} from '../layout.js';
import {dadosDaLoja} from '../api.js';
import {el, substituir} from '../dom.js';

const PENDENTE = '[a preencher em Configurações, no painel]';

async function iniciar() {
    await montarLayout('legal');
    const loja = await dadosDaLoja();
    for (const alvo of document.querySelectorAll('[data-empresa]')) {
        const campo = alvo.dataset.empresa;
        const valor = loja[campo];
        if (!valor) {
            alvo.textContent = PENDENTE;
        } else if (campo === 'email') {
            substituir(alvo, el('a', {href: `mailto:${valor}`, texto: valor}));
        } else if (campo === 'whatsapp') {
            substituir(alvo, el('a', {href: linkWhatsapp(valor), rel: 'noopener', texto: valor}));
        } else {
            alvo.textContent = valor;
        }
    }
}

iniciar();
