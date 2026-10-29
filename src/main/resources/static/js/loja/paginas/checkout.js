/**
 * Checkout como convidado: só os campos necessários para entregar. O CEP preenche cidade e estado
 * e traz as opções de frete (consultas feitas pelo servidor). Preço, frete, total e prazo vêm sempre
 * do servidor; o navegador manda só SKU, quantidade, contato, endereço, o CÓDIGO do frete escolhido
 * (o valor é recalculado ao criar o pedido) e se vai pagar com Pix ou cartão. O pagamento em si é
 * feito na página do Mercado Pago, a partir da página do pedido.
 */
import {api, registrarFunil} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, carregando, aviso, imagem, reais, data, definirMetadados} from '../dom.js';
import {campo, validar, validarAoDigitar, mostrarErrosDaApi, marcarCampo} from '../formulario.js';
import {lerCarrinho, limparCarrinho} from '../carrinho.js';

const UFS = ['AC', 'AL', 'AP', 'AM', 'BA', 'CE', 'DF', 'ES', 'GO', 'MA', 'MT', 'MS', 'MG', 'PA', 'PB', 'PR', 'PE', 'PI',
    'RJ', 'RN', 'RS', 'RO', 'RR', 'SC', 'SP', 'SE', 'TO'];

let area;
let resumoEl;
let freteEl;
let resumoAtual = null;
let cotacao = null;
let freteEscolhido = null;
let cepCotado = '';
let dicaPagamentoEl;

async function iniciar() {
    const nomeLoja = await montarLayout('carrinho');
    definirMetadados('Finalizar compra', null, nomeLoja);
    area = document.querySelector('#conteudo .conteiner');

    const itens = lerCarrinho();
    if (itens.length === 0) {
        substituir(area, el('h1', {texto: 'Finalizar compra'}), aviso('Seu carrinho está vazio.'),
            el('a', {class: 'botao botao-escuro', href: '/produtos.html', texto: 'Ver produtos'}));
        return;
    }
    contarInicioDoCheckout();

    resumoEl = el('aside', {class: 'resumo-carrinho', 'aria-labelledby': 'titulo-resumo'}, carregando('Calculando…'));
    const form = formulario();
    substituir(area,
        el('h1', {texto: 'Finalizar compra'}),
        el('div', {class: 'layout-carrinho'}, form, resumoEl));
    await atualizarResumo();
}

/** Conta "checkout iniciado" uma vez por visita (aba), para recarregar a página não inflar o funil. */
function contarInicioDoCheckout() {
    try {
        if (!sessionStorage.getItem('almaforma.checkout-contado')) {
            sessionStorage.setItem('almaforma.checkout-contado', '1');
            registrarFunil('CHECKOUT_INICIADO');
        }
    } catch {
        registrarFunil('CHECKOUT_INICIADO');
    }
}

async function atualizarResumo() {
    try {
        resumoAtual = await api.post('/api/checkout/resumo', {itens: lerCarrinho()});
        desenharResumo();
        desenharDicaPagamento();
        return resumoAtual;
    } catch (erro) {
        substituir(resumoEl, aviso(erro.message, 'erro'));
        return null;
    }
}

function opcaoEscolhida() {
    return cotacao?.opcoes.find(o => o.codigo === freteEscolhido) ?? null;
}

function desenharResumo() {
    const r = resumoAtual;
    if (!r) {
        return;
    }
    const opcao = opcaoEscolhida();
    const indisponiveis = r.itens.filter(i => !i.disponivel);
    substituir(resumoEl,
        el('h2', {id: 'titulo-resumo', class: 'rotulo', texto: 'Resumo do pedido'}),
        el('ul', {class: 'itens-carrinho'}, r.itens.map(i => el('li', {class: 'item-carrinho' + (i.disponivel ? '' : ' indisponivel')},
            imagem(i.imagem, '', {tamanho: 72}),
            el('div', {},
                el('div', {class: 'card-nome', texto: i.produto ? `${i.produto} – ${i.variante}` : 'Produto indisponível'}),
                el('div', {class: 'suave', texto: i.precoUnitario != null ? `${i.quantidade} × ${reais(i.precoUnitario)}` : ''}),
                i.mensagem ? el('p', {class: 'erro-campo', texto: i.mensagem}) : null)))),
        linha('Produtos', reais(r.subtotal)),
        linha('Frete', opcao ? (opcao.gratis ? 'Grátis' : reais(opcao.preco)) : 'Informe o CEP'),
        el('div', {class: 'linha-total'}, el('span', {texto: 'Total'}), el('span', {texto: reais(opcao ? opcao.total : r.subtotal)})),
        opcao ? el('p', {class: 'aviso'},
            el('strong', {texto: `Entrega estimada até ${data(opcao.dataEstimadaEntrega)}`}),
            el('br'),
            el('span', {class: 'suave', texto: `${opcao.prazoTotalDias} dias úteis: ${cotacao.prazoProducaoDias} de produção/preparo + ${opcao.prazoFreteDias} de transporte.`}))
            : null,
        r.freteGratisAcima != null && !opcao?.gratis
            ? el('p', {class: 'dica suave', texto: `Frete grátis na opção mais econômica a partir de ${reais(r.freteGratisAcima)} em produtos.`}) : null,
        indisponiveis.length ? el('p', {class: 'aviso aviso-erro'}, 'Há itens indisponíveis. ',
            el('a', {href: '/carrinho.html', texto: 'Revise o carrinho'}), ' antes de finalizar.') : null);
}

function opcaoPagamento(valor, titulo, detalhe, marcado) {
    return el('label', {class: 'opcao-frete'},
        el('input', {type: 'radio', name: 'metodoPagamento', value: valor, checked: marcado}),
        el('span', {class: 'descricao-frete'}, el('strong', {texto: titulo}), el('br'), el('span', {class: 'suave', texto: detalhe})));
}

/** Parcelas e se o pagamento é online dependem das Configurações (vêm do resumo). */
function desenharDicaPagamento() {
    if (!dicaPagamentoEl) {
        return;
    }
    const r = resumoAtual;
    if (r && !r.pagamentoOnline) {
        dicaPagamentoEl.textContent = 'O pagamento online está fora do ar no momento: depois do pedido, '
            + 'enviamos os dados para pagamento pelo WhatsApp ou e-mail.';
        return;
    }
    const parcelas = r && r.parcelasMaximas > 1 ? ` No crédito, em até ${r.parcelasMaximas}x.` : '';
    dicaPagamentoEl.textContent = 'Você paga na página segura do Mercado Pago; os dados do cartão nunca passam pela loja.' + parcelas;
}

function linha(rotulo, valor) {
    return el('div', {class: 'linha-resumo'}, el('span', {class: 'suave', texto: rotulo}), el('span', {texto: valor}));
}

function formulario() {
    const entrada = (nome, props) => el('input', {name: nome, ...props});
    const cep = entrada('endereco.cep', {type: 'text', required: true, inputmode: 'numeric', autocomplete: 'postal-code',
        maxlength: 9, pattern: '[0-9]{5}-?[0-9]{3}', placeholder: '00000-000'});
    const statusCep = el('p', {class: 'dica', role: 'status', 'aria-live': 'polite'});
    const uf = el('select', {name: 'endereco.uf', required: true, autocomplete: 'address-level1'},
        el('option', {value: '', texto: 'Escolha'}), UFS.map(sigla => el('option', {value: sigla, texto: sigla})));
    const erroGeral = el('div');
    freteEl = el('div', {}, el('p', {class: 'dica', texto: 'Digite o CEP para ver as opções de frete.'}));
    dicaPagamentoEl = el('p', {class: 'dica suave'});
    desenharDicaPagamento();

    const form = el('form', {class: 'formulario', novalidate: true},
        el('fieldset', {class: 'cartao'},
            el('legend', {class: 'rotulo', texto: 'Seus dados'}),
            campo('Nome completo', entrada('cliente.nome', {type: 'text', required: true, maxlength: 120, autocomplete: 'name'})),
            campo('E-mail', entrada('cliente.email', {type: 'email', required: true, maxlength: 254, autocomplete: 'email'}),
                'Para enviarmos a confirmação.'),
            campo('WhatsApp', entrada('cliente.whatsapp', {type: 'tel', required: true, maxlength: 20, autocomplete: 'tel',
                pattern: '[0-9+\\(\\)\\s\\-]{10,20}', placeholder: '(11) 91234-5678'}), 'Com DDD. Para falarmos sobre o pedido, se precisar.')),
        el('fieldset', {class: 'cartao'},
            el('legend', {class: 'rotulo', texto: 'Endereço de entrega'}),
            campo('CEP', cep), statusCep,
            campo('Rua', entrada('endereco.logradouro', {type: 'text', required: true, maxlength: 200, autocomplete: 'address-line1'})),
            campo('Número', entrada('endereco.numero', {type: 'text', required: true, maxlength: 20}), 'Sem número? Escreva "s/n".'),
            campo('Complemento', entrada('endereco.complemento', {type: 'text', maxlength: 100, autocomplete: 'address-line2'}), 'Opcional.'),
            campo('Bairro', entrada('endereco.bairro', {type: 'text', required: true, maxlength: 100})),
            campo('Cidade', entrada('endereco.cidade', {type: 'text', required: true, maxlength: 100, autocomplete: 'address-level2'})),
            campo('Estado', uf)),
        el('fieldset', {class: 'cartao'},
            el('legend', {class: 'rotulo', texto: 'Frete'}),
            freteEl),
        el('fieldset', {class: 'cartao'},
            el('legend', {class: 'rotulo', texto: 'Pagamento'}),
            el('div', {class: 'opcoes-frete'},
                opcaoPagamento('PIX', 'Pix', 'Aprovação na hora.', true),
                opcaoPagamento('CARTAO', 'Cartão de crédito ou débito', 'Digitado na página segura do Mercado Pago.', false)),
            dicaPagamentoEl),
        el('div', {class: 'campo-isca', 'aria-hidden': 'true'},
            el('label', {for: 'website', texto: 'Deixe este campo vazio'}),
            el('input', {id: 'website', name: 'website', type: 'text', tabindex: '-1', autocomplete: 'off'})),
        erroGeral,
        el('button', {class: 'botao botao-comprar botao-largo', type: 'submit', texto: 'Finalizar pedido'}),
        el('p', {class: 'dica suave', texto: 'Ao finalizar, reservamos as peças de pronta entrega por um tempo e mostramos '
            + 'o link do seu pedido, com o botão para pagar.'}),
        el('p', {class: 'dica suave'}, 'Usamos seus dados só para este pedido e a entrega. Veja a ',
            el('a', {href: '/privacidade.html', texto: 'política de privacidade'}), ', os ',
            el('a', {href: '/termos.html', texto: 'termos de uso'}), ' e as ',
            el('a', {href: '/trocas.html', texto: 'trocas e devoluções'}), '.'));

    validarAoDigitar(form);
    ligarCep(form, cep, statusCep);

    form.addEventListener('submit', async evento => {
        evento.preventDefault();
        substituir(erroGeral);
        if (!validar(form)) {
            return;
        }
        if (!opcaoEscolhida()) {
            substituir(erroGeral, aviso('Escolha uma opção de frete (digite o CEP para ver as opções).', 'erro'));
            form.elements['endereco.cep'].focus();
            return;
        }
        const botao = form.querySelector('button[type="submit"]');
        botao.disabled = true;
        botao.textContent = 'Enviando pedido…';
        const v = nome => form.elements[nome].value.trim();
        try {
            const criado = await api.post('/api/pedidos', {
                itens: lerCarrinho(),
                cliente: {nome: v('cliente.nome'), email: v('cliente.email'), whatsapp: v('cliente.whatsapp')},
                endereco: {
                    cep: v('endereco.cep'), logradouro: v('endereco.logradouro'), numero: v('endereco.numero'),
                    complemento: v('endereco.complemento') || null, bairro: v('endereco.bairro'),
                    cidade: v('endereco.cidade'), uf: v('endereco.uf'),
                },
                freteOpcao: freteEscolhido,
                metodoPagamento: form.elements.metodoPagamento.value,
                website: form.elements.website.value,
            });
            limparCarrinho();
            location.href = `/pedido.html?token=${encodeURIComponent(criado.token)}&novo=1`;
        } catch (erro) {
            const marcou = mostrarErrosDaApi(form, erro.campos);
            if (!marcou || erro.status !== 400) {
                substituir(erroGeral, aviso(erro.message, 'erro'));
            }
            if (erro.status === 409) {
                await atualizarResumo(); // mostra o que ficou indisponível
                await cotarFrete(cepCotado, true); // o frete pode ter mudado (ex.: transportadora fora do ar)
            }
            botao.disabled = false;
            botao.textContent = 'Finalizar pedido';
        }
    });
    return form;
}

/** Ao completar 8 números, consulta o CEP no servidor e preenche cidade, estado (e rua e bairro, se vazios). */
function ligarCep(form, cep, status) {
    let ultimaConsulta = '';
    cep.addEventListener('input', async () => {
        const digitos = cep.value.replace(/\D/g, '').slice(0, 8);
        cep.value = digitos.length > 5 ? `${digitos.slice(0, 5)}-${digitos.slice(5)}` : digitos;
        if (digitos.length !== 8 || digitos === ultimaConsulta) {
            return;
        }
        ultimaConsulta = digitos;
        cotarFrete(digitos);
        status.textContent = 'Procurando o endereço…';
        try {
            const endereco = await api.get(`/api/cep/${digitos}`);
            const preencher = (nome, valor) => {
                const campoEntrada = form.elements[nome];
                if (valor && (!campoEntrada.value || nome === 'endereco.cidade' || nome === 'endereco.uf')) {
                    campoEntrada.value = valor;
                    campoEntrada.removeAttribute('aria-invalid');
                }
            };
            preencher('endereco.logradouro', endereco.logradouro);
            preencher('endereco.bairro', endereco.bairro);
            preencher('endereco.cidade', endereco.cidade);
            preencher('endereco.uf', endereco.uf);
            status.textContent = `Endereço encontrado: ${endereco.cidade}/${endereco.uf}.`;
            form.elements['endereco.numero'].focus();
        } catch (erro) {
            if (erro.status === 404) {
                status.textContent = '';
                marcarCampo(cep, 'CEP não encontrado. Confira os números.');
            } else {
                status.textContent = 'Não conseguimos consultar o CEP agora. Preencha cidade e estado à mão.';
            }
        }
    });
}

/** Busca as opções de frete no servidor e as mostra como rádios; a mais barata já vem escolhida. */
async function cotarFrete(cep, forcar = false) {
    if (!cep || (cep === cepCotado && cotacao && !forcar)) {
        return;
    }
    cepCotado = cep;
    substituir(freteEl, el('p', {class: 'dica', texto: 'Calculando o frete…'}));
    try {
        const resposta = await api.post('/api/frete/cotar', {cep, itens: lerCarrinho()});
        if (cep !== cepCotado) {
            return; // o cliente já digitou outro CEP
        }
        cotacao = resposta;
        if (!opcaoEscolhida()) {
            freteEscolhido = cotacao.opcoes[0]?.codigo ?? null;
        }
        desenharFrete();
    } catch (erro) {
        cotacao = null;
        freteEscolhido = null;
        substituir(freteEl, aviso(erro.message, 'erro'));
    }
    desenharResumo();
}

function desenharFrete() {
    const opcoes = el('div', {class: 'opcoes-frete'}, cotacao.opcoes.map(o => {
        const radio = el('input', {type: 'radio', name: 'freteOpcao', value: o.codigo, checked: o.codigo === freteEscolhido});
        radio.addEventListener('change', () => {
            freteEscolhido = o.codigo;
            desenharResumo();
        });
        return el('label', {class: 'opcao-frete'}, radio,
            el('span', {class: 'descricao-frete'},
                el('strong', {texto: o.servico}),
                el('br'),
                el('span', {class: 'suave', texto: `Chega até ${data(o.dataEstimadaEntrega)} (${o.prazoTotalDias} dias úteis)`})),
            el('span', {class: 'preco-frete', texto: o.gratis ? 'Grátis' : reais(o.preco)}));
    }));
    substituir(freteEl, cotacao.aviso ? aviso(cotacao.aviso) : null, opcoes);
}

iniciar();
