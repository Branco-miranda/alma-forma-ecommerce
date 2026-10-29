/**
 * Configurações: parâmetros do cálculo de custo, volume da impressora, sinal padrão, frete, canais de venda
 * e dados da loja.
 */
import {api} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, carregando, caixaErro, avisar, cartao, percentual} from '../dom.js';
import {campo, entrada, entradaDecimal, entradaInteira, areaTexto, aoEnviar, numeroDe, texto} from '../formulario.js';

const CAMPOS = [
    ['Energia', [
        ['potenciaMediaW', 'Potência média da impressora (W)', {min: 0.01}],
        ['precoKwh', 'Preço do kWh (R$)', {min: 0}],
    ]],
    ['Impressora (volume de impressão)', [
        ['volumeLarguraMm', 'Largura (mm)', {min: 0.01}],
        ['volumeProfundidadeMm', 'Profundidade (mm)', {min: 0.01}],
        ['volumeAlturaMm', 'Altura (mm)', {min: 0.01}],
    ]],
    ['Custos de produção', [
        ['valorHoraMaquina', 'Hora-máquina (R$)', {min: 0}],
        ['valorHoraMaoDeObra', 'Hora de mão de obra (R$)', {min: 0}],
        ['percentualFalhas', '% de falhas', {min: 0, max: 99.99}],
    ]],
    ['Venda (preço sugerido)', [
        ['percentualImposto', '% de imposto', {min: 0, max: 99.99}],
        ['margemAlvo', 'Margem alvo (%)', {min: 0, max: 99.99}],
    ]],
    ['Encomendas personalizadas', [
        ['percentualSinalPadrao', '% de sinal padrão', {min: 0.01, max: 100}],
    ]],
    ['Pedidos', [
        ['preparoProntaEntregaDias', 'Preparo da pronta entrega (dias úteis)', {min: 0, max: 30, step: 1}],
        ['expiracaoReservaMinutos', 'Prazo para pagar (minutos)', {min: 5, max: 10080, step: 1}],
        ['parcelasMaximas', 'Parcelas máximas no cartão', {min: 1, max: 12, step: 1}],
    ]],
];

let tela;

async function iniciar() {
    tela = await montarLayout('configuracoes', 'Configurações');
    tela.titulo('Configurações', 'Custos, impressora e loja');
    await carregar();
}

async function carregar() {
    substituir(tela.conteudo, carregando());
    try {
        const [config, canais, loja] = await Promise.all([api.get('/api/admin/configuracoes'),
            api.get('/api/admin/canais'), api.get('/api/loja')]);
        substituir(tela.conteudo, el('div', {class: 'row row-cards'},
            el('div', {class: 'col-lg-8'}, formulario(config), cartaoCanais(canais)),
            el('div', {class: 'col-lg-4'}, cartaoLoja(loja))));
    } catch (erro) {
        if (!erro.redirecionou) {
            substituir(tela.conteudo, caixaErro(erro, carregar));
        }
    }
}

function formulario(config) {
    const divisor = el('strong', {class: 'af-tabular'});
    const form = el('form', {});
    for (const [grupo, campos] of CAMPOS) {
        form.append(el('h4', {class: 'mt-2', texto: grupo}),
            el('div', {class: 'row'}, campos.map(([nome, rotulo, limites]) =>
                el('div', {class: 'col-sm-6 col-md-4'},
                    campo(rotulo, entradaDecimal(nome, {required: true, ...limites, value: config[nome]}))))));
    }
    form.append(...camposDeFrete(config));
    form.append(
        el('div', {class: 'alert alert-info'},
            'Preço sugerido no site = (custo + taxa fixa) ÷ (1 − margem − imposto − comissão do site). Hoje o divisor é ',
            divisor, '. A soma de margem, imposto e comissão de cada canal precisa ficar abaixo de 100%. ',
            'Comissão e taxa ficam em Canais de venda, abaixo.'),
        el('p', {class: 'af-subtitulo', texto: 'Prazo para pagar: depois dele, o pedido não pago é cancelado, o estoque reservado volta '
            + 'e a página de pagamento do Mercado Pago deixa de aceitar pagamento. Pix exige pelo menos 30 minutos. '
            + 'Parcelas: 1 = só à vista; quem paga os juros do parcelamento é definido na sua conta do Mercado Pago.'}),
        el('button', {class: 'btn btn-primary', type: 'submit', texto: 'Salvar configurações'}));

    const atualizarDivisor = () => {
        // A comissão do site (primeira linha de Canais de venda) é lida do outro formulário da página.
        const comissaoSite = Number(document.querySelector('[name="canais[0].comissaoPercentual"]')?.value) || 0;
        const soma = ['margemAlvo', 'percentualImposto']
            .reduce((total, nome) => total + (numeroDe(form, nome) || 0), comissaoSite);
        divisor.textContent = soma >= 100 ? 'inválido (soma ≥ 100%)'
            : `${((100 - soma) / 100).toLocaleString('pt-BR', {maximumFractionDigits: 4})} (soma ${percentual(soma)})`;
    };
    form.addEventListener('input', atualizarDivisor);
    document.addEventListener('input', evento => {
        if (evento.target.name === 'canais[0].comissaoPercentual') {
            atualizarDivisor();
        }
    });
    queueMicrotask(atualizarDivisor); // depois que o cartão dos canais estiver na página

    aoEnviar(form, async () => {
        const corpo = {};
        for (const [, campos] of CAMPOS) {
            for (const [nome] of campos) {
                corpo[nome] = numeroDe(form, nome);
            }
        }
        corpo.freteGratisAtivo = form.elements.freteGratisAtivo.checked;
        corpo.freteGratisAcima = numeroDe(form, 'freteGratisAcima');
        corpo.freteReserva = config.freteReserva.map((linha, i) => ({
            regiao: linha.regiao,
            valor: numeroDe(form, `freteReserva[${i}].valor`),
            prazoDias: numeroDe(form, `freteReserva[${i}].prazoDias`),
        }));
        await api.put('/api/admin/configuracoes', corpo);
        avisar('Configurações salvas. Os custos dos produtos já usam os novos valores.');
    });
    return cartao('Cálculo de custo', form);
}

/**
 * Frete grátis e tabela de reserva por região. Os nomes dos campos da tabela seguem os da API
 * (freteReserva[0].valor...), para os erros do servidor aparecerem embaixo do campo certo.
 */
function camposDeFrete(config) {
    return [
        el('h4', {class: 'mt-2', texto: 'Frete'}),
        el('p', {class: 'af-subtitulo', texto: 'O frete é cotado no Melhor Envio. Grátis: a opção mais barata sai por R$ 0,00 '
            + 'quando os produtos somam pelo menos o valor abaixo; as outras continuam com preço.'}),
        el('div', {class: 'row align-items-end'},
            el('div', {class: 'col-sm-6 col-md-4 mb-3'}, el('label', {class: 'form-check form-switch'},
                el('input', {class: 'form-check-input', type: 'checkbox', name: 'freteGratisAtivo', checked: config.freteGratisAtivo}),
                el('span', {class: 'form-check-label', texto: 'Frete grátis ligado'}))),
            el('div', {class: 'col-sm-6 col-md-4'},
                campo('Grátis a partir de (R$)', entradaDecimal('freteGratisAcima', {required: true, min: 0, value: config.freteGratisAcima})))),
        el('h4', {class: 'mt-2', texto: 'Tabela de reserva'}),
        el('p', {class: 'af-subtitulo', texto: 'Usada quando o Melhor Envio não responde ou não atende o CEP, para o checkout '
            + 'nunca travar. A região sai do CEP de destino.'}),
        ...config.freteReserva.map((linha, i) => el('div', {class: 'row'},
            el('div', {class: 'col-12 col-md-4 fw-semibold pt-md-4 mb-2', texto: linha.nomeRegiao}),
            el('div', {class: 'col-6 col-md-4'}, campo('Valor (R$)', entradaDecimal(`freteReserva[${i}].valor`,
                {required: true, min: 0, value: linha.valor}))),
            el('div', {class: 'col-6 col-md-4'}, campo('Prazo (dias úteis)', entradaInteira(`freteReserva[${i}].prazoDias`,
                {required: true, min: 0, max: 90, value: linha.prazoDias}))))),
    ];
}

/**
 * Comissão (%) e taxa fixa (R$ por unidade) de cada canal, usadas na margem real de cada produto, e o
 * estoque enviado aos canais para itens sob encomenda. Os nomes dos campos seguem os da API
 * (canais[0].comissaoPercentual...), para os erros do servidor aparecerem embaixo do campo certo.
 */
function cartaoCanais(dados) {
    const form = el('form', {},
        el('p', {class: 'af-subtitulo', texto: 'Site: taxa do Mercado Pago (entra no preço sugerido dos produtos e das '
            + 'encomendas). Mercado Livre e Shopee: os valores iniciais são só exemplos; confira as tarifas atuais da '
            + 'sua categoria e do tipo de anúncio. Taxa fixa: cobrada por unidade vendida.'}),
        ...dados.canais.map((canal, i) => el('div', {class: 'row'},
            el('div', {class: 'col-12 col-md-4 fw-semibold pt-md-4 mb-2', texto: canal.nome}),
            el('div', {class: 'col-6 col-md-4'}, campo('Comissão (%)', entradaDecimal(`canais[${i}].comissaoPercentual`,
                {required: true, min: 0, max: 99.99, value: canal.comissaoPercentual}))),
            el('div', {class: 'col-6 col-md-4'}, campo('Taxa fixa (R$)', entradaDecimal(`canais[${i}].taxaFixa`,
                {required: true, min: 0, value: canal.taxaFixa}))))),
        el('div', {class: 'row'},
            el('div', {class: 'col-sm-6 col-md-4'}, campo('Estoque nos canais (sob encomenda)',
                entradaInteira('estoqueSobEncomenda', {required: true, min: 0, max: 9999, value: dados.estoqueSobEncomenda}),
                'Os marketplaces só vendem com estoque. O prazo de produção vai como dias de preparo.'))),
        el('button', {class: 'btn btn-primary', type: 'submit', texto: 'Salvar canais'}));

    aoEnviar(form, async () => {
        await api.put('/api/admin/canais', {
            canais: dados.canais.map((canal, i) => ({
                canal: canal.canal,
                comissaoPercentual: numeroDe(form, `canais[${i}].comissaoPercentual`),
                taxaFixa: numeroDe(form, `canais[${i}].taxaFixa`),
            })),
            estoqueSobEncomenda: numeroDe(form, 'estoqueSobEncomenda'),
        });
        avisar('Canais salvos. Preços sugeridos e margens já usam os novos valores.');
    });
    return cartao('Canais de venda', form, null, 'mt-3');
}

/** Nome da loja (só leitura) e dados da empresa do rodapé e das páginas legais da vitrine. */
function cartaoLoja(loja) {
    const form = el('form', {},
        campo('Razão social', entrada('razaoSocial', {maxlength: 150, value: loja.razaoSocial || ''})),
        campo('CNPJ', entrada('cnpj', {maxlength: 20, value: loja.cnpj || '', placeholder: '00.000.000/0000-00'})),
        campo('E-mail de contato', entrada('email', {type: 'email', maxlength: 254, value: loja.email || ''})),
        campo('WhatsApp', entrada('whatsapp', {type: 'tel', maxlength: 20, value: loja.whatsapp || '',
            placeholder: '11912345678'}), 'Com DDD, só números.'),
        campo('Endereço', areaTexto('endereco', {maxlength: 300, rows: 2, value: loja.endereco || ''}),
            'Rua, número, bairro, cidade/UF e CEP.'),
        el('button', {class: 'btn btn-primary', type: 'submit', texto: 'Salvar dados da empresa'}));
    aoEnviar(form, async () => {
        await api.put('/api/admin/configuracoes/empresa', {
            razaoSocial: texto(form, 'razaoSocial'),
            cnpj: texto(form, 'cnpj'),
            email: texto(form, 'email'),
            whatsapp: texto(form, 'whatsapp'),
            endereco: texto(form, 'endereco'),
        });
        avisar('Dados da empresa salvos. O rodapé e as páginas legais já mostram os novos dados.');
    });
    return cartao('Loja', el('div', {},
        el('div', {class: 'form-label', texto: 'Nome da loja'}),
        el('div', {class: 'h3', texto: loja.nome}),
        el('p', {class: 'af-subtitulo'},
            'Definido pela variável de ambiente LOJA_NOME (arquivo .env em desenvolvimento). ',
            'Para mudar, altere a variável e reinicie a aplicação.'),
        el('h4', {class: 'mt-3', texto: 'Dados da empresa'}),
        el('p', {class: 'af-subtitulo', texto: 'Aparecem no rodapé e nas páginas legais da vitrine. A lei pede razão '
            + 'social, CNPJ, endereço e contato visíveis na loja virtual.'}),
        form));
}

iniciar().catch(() => {});
