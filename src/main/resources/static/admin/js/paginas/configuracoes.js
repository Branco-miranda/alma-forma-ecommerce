/** Configurações: parâmetros do cálculo de custo, volume da impressora, sinal padrão e dados da loja. */
import {api} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, carregando, caixaErro, avisar, cartao, percentual} from '../dom.js';
import {campo, entradaDecimal, aoEnviar, numeroDe} from '../formulario.js';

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
        ['percentualTaxa', '% de taxa (gateway/marketplace)', {min: 0, max: 99.99}],
        ['margemAlvo', 'Margem alvo (%)', {min: 0, max: 99.99}],
    ]],
    ['Encomendas personalizadas', [
        ['percentualSinalPadrao', '% de sinal padrão', {min: 0.01, max: 100}],
    ]],
    ['Pedidos e frete', [
        ['freteValor', 'Frete para todo o Brasil (R$)', {min: 0}],
        ['fretePrazoDias', 'Prazo do frete (dias úteis)', {min: 0, max: 90, step: 1}],
        ['preparoProntaEntregaDias', 'Preparo da pronta entrega (dias úteis)', {min: 0, max: 30, step: 1}],
        ['expiracaoReservaMinutos', 'Prazo para pagar (minutos)', {min: 5, max: 10080, step: 1}],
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
        const [config, loja] = await Promise.all([api.get('/api/admin/configuracoes'), api.get('/api/loja')]);
        substituir(tela.conteudo, el('div', {class: 'row row-cards'},
            el('div', {class: 'col-lg-8'}, formulario(config)),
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
    form.append(
        el('div', {class: 'alert alert-info'},
            'Preço sugerido = custo ÷ (1 − margem − imposto − taxa). Hoje o divisor é ', divisor,
            '. A soma de margem, imposto e taxa precisa ficar abaixo de 100%.'),
        el('p', {class: 'af-subtitulo', texto: 'Prazo para pagar: depois dele, o pedido não pago é cancelado e o estoque reservado volta. '
            + 'Enquanto o pagamento for confirmado à mão, use um prazo maior (ex.: 1440 = 24 horas).'}),
        el('button', {class: 'btn btn-primary', type: 'submit', texto: 'Salvar configurações'}));

    const atualizarDivisor = () => {
        const soma = ['margemAlvo', 'percentualImposto', 'percentualTaxa']
            .reduce((total, nome) => total + (numeroDe(form, nome) || 0), 0);
        divisor.textContent = soma >= 100 ? 'inválido (soma ≥ 100%)'
            : `${((100 - soma) / 100).toLocaleString('pt-BR', {maximumFractionDigits: 4})} (soma ${percentual(soma)})`;
    };
    form.addEventListener('input', atualizarDivisor);
    atualizarDivisor();

    aoEnviar(form, async () => {
        const corpo = {};
        for (const [, campos] of CAMPOS) {
            for (const [nome] of campos) {
                corpo[nome] = numeroDe(form, nome);
            }
        }
        await api.put('/api/admin/configuracoes', corpo);
        avisar('Configurações salvas. Os custos dos produtos já usam os novos valores.');
    });
    return cartao('Cálculo de custo', form);
}

function cartaoLoja(loja) {
    return cartao('Loja', el('div', {},
        el('div', {class: 'form-label', texto: 'Nome da loja'}),
        el('div', {class: 'h3', texto: loja.nome}),
        el('p', {class: 'af-subtitulo'},
            'Definido pela variável de ambiente LOJA_NOME (arquivo .env em desenvolvimento). ',
            'Para mudar, altere a variável e reinicie a aplicação.')));
}

iniciar().catch(() => {});
