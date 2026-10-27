/**
 * Cartão "Pagamentos" do pedido e da encomenda: cada tentativa no Mercado Pago, com status, IDs para
 * procurar no painel do Mercado Pago, alertas e o registro manual de reembolso (o reembolso em si é
 * feito no painel do Mercado Pago).
 */
import {api} from './api.js';
import {el, alerta, cartao, vazio, reais, dataHora} from './dom.js';
import {campo, entrada, entradaDecimal, aoEnviar, texto, numeroDe} from './formulario.js';
import {STATUS_COBRANCA, etiqueta} from './rotulos.js';

const METODO = {PIX: 'Pix', CARTAO: 'Cartão'};

/** @param aoMudar chamado depois de registrar um reembolso (recarrega a página) */
export function cartaoCobrancas(cobrancas, aoMudar) {
    if (!cobrancas || cobrancas.length === 0) {
        return cartao('Pagamentos', vazio('Nenhuma tentativa de pagamento online ainda.'));
    }
    return cartao('Pagamentos', el('div', {class: 'd-flex flex-column gap-3'},
        [...cobrancas].reverse().map(c => cobranca(c, aoMudar))));
}

function cobranca(c, aoMudar) {
    const linha = (rotulo, valor) => valor ? el('div', {class: 'af-subtitulo'}, `${rotulo}: `, valor) : null;
    return el('div', {class: 'border-bottom pb-3'},
        el('div', {class: 'd-flex justify-content-between align-items-center'},
            el('span', {class: 'fw-semibold', texto: `${METODO[c.metodo] || c.metodo} · ${reais(c.valor)}`}),
            etiqueta(STATUS_COBRANCA, c.status)),
        c.alerta ? alerta('danger', c.alerta) : null,
        linha('Motivo no gateway', c.statusDetalhe),
        linha('ID do pagamento', c.pagamentoId),
        linha('Aberta em', dataHora(c.criadoEm)),
        linha('Aprovada em', c.aprovadoEm ? dataHora(c.aprovadoEm) : null),
        c.reembolso ? el('div', {class: 'mt-2'},
            el('div', {class: 'fw-semibold', texto: `Reembolso registrado: ${reais(c.reembolso.valor)}`}),
            el('div', {class: 'af-subtitulo', texto: `${dataHora(c.reembolso.data)} · ${c.reembolso.autor}`}),
            el('div', {class: 'af-quebra', texto: c.reembolso.observacao})) : null,
        c.podeRegistrarReembolso ? formularioReembolso(c, aoMudar) : null);
}

function formularioReembolso(c, aoMudar) {
    const form = el('form', {class: 'mt-2'},
        el('div', {class: 'af-subtitulo mb-2', texto: 'Fez o reembolso no painel do Mercado Pago? Registre aqui '
            + '(o status do pedido não muda: cancele à parte, se for o caso).'}),
        campo('Valor reembolsado (R$)', entradaDecimal('valor', {required: true, min: 0.01, max: c.valor, value: c.valor})),
        campo('Motivo', entrada('observacao', {required: true, maxlength: 500, placeholder: 'Ex.: pago depois do cancelamento'})),
        el('button', {class: 'btn btn-sm btn-outline-danger', type: 'submit', texto: 'Registrar reembolso'}));
    aoEnviar(form, async () => {
        if (!window.confirm(`Registrar o reembolso de ${reais(numeroDe(form, 'valor'))}? Não dá para desfazer.`)) {
            return;
        }
        await api.post(`/api/admin/cobrancas/${c.id}/reembolso`, {valor: numeroDe(form, 'valor'), observacao: texto(form, 'observacao')});
        await aoMudar('Reembolso registrado.');
    });
    return form;
}
