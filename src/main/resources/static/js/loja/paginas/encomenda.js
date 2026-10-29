/**
 * Formulário de encomenda personalizada (POST /api/encomendas, multipart). Tem um campo isca
 * escondido ("website"): pessoas não o veem e o deixam vazio; robôs costumam preenchê-lo.
 */
import {api} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, aviso, parametro, definirMetadados} from '../dom.js';
import {campo, validar, limparErros, mostrarErrosDaApi} from '../formulario.js';

const TIPOS = ['image/jpeg', 'image/png', 'image/webp'];
const MAXIMO_BYTES = 5 * 1024 * 1024;
const MAXIMO_IMAGENS = 3;

async function iniciar() {
    const nomeLoja = await montarLayout('encomenda');
    definirMetadados('Encomenda personalizada', 'Conte sua ideia, envie referências e receba um orçamento antes de produzir.', nomeLoja);
    const area = document.querySelector('#conteudo .conteiner');

    const slugBase = parametro('produto');
    const produtoBase = el('div');
    if (slugBase) {
        api.get(`/api/produtos/${encodeURIComponent(slugBase)}`)
            .then(p => substituir(produtoBase, aviso(`Baseada no produto: ${p.nome}. Conte abaixo o que quer mudar.`)))
            .catch(() => {});
    }

    const entrada = (nome, props) => el('input', {name: nome, ...props});
    const imagens = el('input', {type: 'file', name: 'imagens', accept: TIPOS.join(','), multiple: true});
    const erroGeral = el('div');

    const form = el('form', {class: 'formulario', novalidate: true},
        produtoBase,
        el('fieldset', {class: 'cartao'},
            el('legend', {class: 'rotulo', texto: 'Seus dados'}),
            campo('Nome', entrada('nome', {type: 'text', required: true, maxlength: 120, autocomplete: 'name'})),
            campo('E-mail', entrada('email', {type: 'email', required: true, maxlength: 254, autocomplete: 'email'}),
                'Para enviarmos o orçamento.'),
            campo('WhatsApp', entrada('whatsapp', {type: 'tel', required: true, maxlength: 20, autocomplete: 'tel',
                // Parênteses e hífen escapados: os navegadores validam o pattern no modo "v" das expressões regulares.
                pattern: '[0-9+\\(\\)\\s\\-]{10,20}', placeholder: '(11) 91234-5678'}), 'Com DDD.')),
        el('fieldset', {class: 'cartao'},
            el('legend', {class: 'rotulo', texto: 'Sua ideia'}),
            campo('O que você quer?', el('textarea', {name: 'descricao', required: true, maxlength: 5000, rows: 5}),
                'Descreva a peça: para que serve, formato, detalhes.'),
            campo('Personalização', entrada('personalizacao', {type: 'text', maxlength: 500}),
                'Ex.: nome ou frase a ser gravada (opcional).'),
            campo('Cor desejada', entrada('corDesejada', {type: 'text', maxlength: 120}), 'Opcional.'),
            campo('Medidas aproximadas', entrada('medidasAproximadas', {type: 'text', maxlength: 200}),
                'Ex.: 15 cm de altura (opcional).'),
            campo('Imagens de referência', imagens, 'Até 3 imagens JPEG, PNG ou WEBP, de até 5 MB cada (opcional).')),
        // Campo isca: escondido de pessoas e leitores de tela; robôs costumam preenchê-lo.
        el('div', {class: 'campo-isca', 'aria-hidden': 'true'},
            el('label', {for: 'website', texto: 'Deixe este campo vazio'}),
            el('input', {id: 'website', name: 'website', type: 'text', tabindex: '-1', autocomplete: 'off'})),
        slugBase ? el('input', {type: 'hidden', name: 'produtoBaseSlug', value: slugBase}) : null,
        erroGeral,
        el('button', {class: 'botao botao-escuro', type: 'submit', texto: 'Enviar pedido de orçamento'}),
        el('p', {class: 'dica suave'}, 'Usamos seus dados e imagens só para o orçamento e a produção. Veja a ',
            el('a', {href: '/privacidade.html', texto: 'política de privacidade'}), ' e as regras de ',
            el('a', {href: '/encomendas-e-prazos.html', texto: 'encomendas e prazos'}), '.'));

    form.addEventListener('submit', async evento => {
        evento.preventDefault();
        substituir(erroGeral);
        if (!validar(form) || !imagensValidas(form, imagens)) {
            return;
        }
        const botao = form.querySelector('button[type="submit"]');
        botao.disabled = true;
        botao.textContent = 'Enviando…';
        try {
            const resposta = await api.enviarFormulario('/api/encomendas', new FormData(form));
            sucesso(area, resposta);
        } catch (erro) {
            const marcou = mostrarErrosDaApi(form, erro.campos);
            if (!marcou || erro.status !== 400) {
                substituir(erroGeral, aviso(erro.message, 'erro'));
            }
            botao.disabled = false;
            botao.textContent = 'Enviar pedido de orçamento';
        }
    });

    substituir(area,
        el('h1', {texto: 'Encomenda personalizada'}),
        el('p', {class: 'suave', texto: 'Conte sua ideia e envie referências. Respondemos com um orçamento e só produzimos depois da sua aprovação.'}),
        form);
}

function imagensValidas(form, entrada) {
    limparErros(form);
    const arquivos = [...entrada.files];
    let mensagem = null;
    if (arquivos.length > MAXIMO_IMAGENS) {
        mensagem = `Envie no máximo ${MAXIMO_IMAGENS} imagens.`;
    } else if (arquivos.some(a => !TIPOS.includes(a.type))) {
        mensagem = 'Envie só imagens JPEG, PNG ou WEBP.';
    } else if (arquivos.some(a => a.size > MAXIMO_BYTES)) {
        mensagem = 'Cada imagem deve ter no máximo 5 MB.';
    }
    if (mensagem) {
        mostrarErrosDaApi(form, {imagens: mensagem});
        entrada.focus();
        return false;
    }
    return true;
}

function sucesso(area, resposta) {
    const link = `${location.origin}/acompanhar.html?token=${encodeURIComponent(resposta.token)}`;
    const titulo = el('h1', {tabindex: '-1', texto: 'Pedido recebido!'});
    substituir(area,
        titulo,
        aviso(resposta.mensagem, 'sucesso'),
        el('div', {class: 'cartao'},
            el('p', {class: 'rotulo', texto: 'Seu link de acompanhamento'}),
            el('p', {class: 'suave', texto: 'Guarde este link: é por ele que você vê o orçamento e o andamento. Quem tiver o link consegue ver a encomenda.'}),
            el('p', {}, el('a', {href: `/acompanhar.html?token=${encodeURIComponent(resposta.token)}`, texto: link}))));
    titulo.focus();
}

iniciar();
