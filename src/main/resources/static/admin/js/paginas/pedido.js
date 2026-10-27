/**
 * Detalhe do pedido no painel: cliente, endereço, itens, valores, pagamentos no Mercado Pago (com
 * alertas e registro de reembolso), mudanças de status (só as permitidas), rastreio, ajuste de frete
 * (antes do pagamento) e histórico.
 */
import {api} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, carregando, caixaErro, alerta, cartao, badge, avisar, reais, dataHora, data, parametro} from '../dom.js';
import {campo, entrada, entradaDecimal, entradaInteira, aoEnviar, texto, numeroDe, botaoAcao} from '../formulario.js';
import {STATUS_PEDIDO, ACAO_STATUS_PEDIDO, DISPONIBILIDADE, etiqueta} from '../rotulos.js';
import {cartaoCobrancas} from '../cobrancas.js';

const CONFIRMAR = {
    PAGO: 'Confirmar que o pagamento foi recebido fora do Mercado Pago? Itens sob encomenda entram na fila de produção '
        + 'e a página de pagamento online em aberto é cancelada.',
    CANCELADO: 'Cancelar este pedido? O estoque reservado volta e não dá para desfazer.',
};

let tela;
let pedido;

async function iniciar() {
    tela = await montarLayout('pedidos', 'Pedido');
    await carregar();
}

async function carregar() {
    substituir(tela.conteudo, carregando());
    try {
        pedido = await api.get(`/api/admin/pedidos/${encodeURIComponent(parametro('id'))}`);
        desenhar();
    } catch (erro) {
        if (!erro.redirecionou) {
            substituir(tela.conteudo, caixaErro(erro, carregar));
        }
    }
}

function atualizar(novo, mensagem) {
    pedido = novo;
    desenhar();
    avisar(mensagem);
}

function desenhar() {
    const p = pedido;
    tela.titulo(`Pedido #${p.id}`, `${p.cliente.nome} · feito em ${dataHora(p.criadoEm)}`);
    substituir(tela.acoes, etiqueta(STATUS_PEDIDO, p.status));
    substituir(tela.conteudo, el('div', {class: 'row row-cards'},
        el('div', {class: 'col-lg-8'}, el('div', {class: 'd-flex flex-column gap-3'}, cartaoItens(),
            cartaoCobrancas(p.cobrancas, async mensagem => {
                await carregar();
                avisar(mensagem);
            }), cartaoEntrega())),
        el('div', {class: 'col-lg-4'}, el('div', {class: 'd-flex flex-column gap-3'},
            cartaoStatus(), cartaoCliente(), cartaoRastreio(), cartaoHistorico()))));
}

function cartaoItens() {
    const p = pedido;
    return cartao('Itens', el('div', {},
        el('div', {class: 'table-responsive'}, el('table', {class: 'table table-vcenter'},
            el('thead', {}, el('tr', {}, el('th', {texto: 'Produto'}), el('th', {texto: 'Qtd.'}),
                el('th', {class: 'text-end', texto: 'Preço'}), el('th', {class: 'text-end', texto: 'Subtotal'}))),
            el('tbody', {}, p.itens.map(i => el('tr', {},
                el('td', {},
                    el('div', {class: 'fw-semibold', texto: `${i.produto} – ${i.variante}`}),
                    el('div', {class: 'af-subtitulo'}, `SKU ${i.sku} · ${DISPONIBILIDADE[i.disponibilidade]}`,
                        i.estoqueReservado > 0 ? el('span', {}, ' ', badge(`${i.estoqueReservado} reservada(s)`, 'blue')) : null)),
                el('td', {class: 'af-tabular', texto: `× ${i.quantidade}`}),
                el('td', {class: 'af-tabular text-end', texto: reais(i.precoUnitario)}),
                el('td', {class: 'af-tabular text-end', texto: reais(i.subtotal)})))))),
        el('div', {class: 'd-flex justify-content-between'}, el('span', {class: 'af-subtitulo', texto: 'Produtos'}), el('span', {texto: reais(p.subtotal)})),
        el('div', {class: 'd-flex justify-content-between'}, el('span', {class: 'af-subtitulo', texto: `Frete (${p.fretePrazoDias} dias úteis)`}),
            el('span', {texto: p.frete.gratis ? 'Grátis' : reais(p.freteValor)})),
        el('div', {class: 'd-flex justify-content-between fw-bold fs-3'}, el('span', {texto: 'Total'}), el('span', {texto: reais(p.total)}))));
}

function cartaoEntrega() {
    const p = pedido;
    const e = p.endereco;
    const enderecoTexto = `${e.logradouro}, ${e.numero}${e.complemento ? ' – ' + e.complemento : ''}\n${e.bairro} – ${e.cidade}/${e.uf}\nCEP ${e.cep.slice(0, 5)}-${e.cep.slice(5)}`;
    const copiar = el('button', {class: 'btn btn-sm btn-outline-secondary', type: 'button', texto: 'Copiar endereço'});
    copiar.addEventListener('click', async () => {
        try {
            await navigator.clipboard.writeText(`${p.cliente.nome}\n${enderecoTexto}`);
            avisar('Endereço copiado.');
        } catch {
            window.prompt('Copie o endereço:', enderecoTexto);
        }
    });

    let formFrete = null;
    if (p.status === 'AGUARDANDO_PAGAMENTO') {
        formFrete = el('form', {class: 'mt-3'},
            el('div', {class: 'fw-semibold mb-2', texto: 'Ajustar frete deste pedido'}),
            el('div', {class: 'row'},
                el('div', {class: 'col-6'}, campo('Valor (R$)', entradaDecimal('valor', {required: true, min: 0, value: p.freteValor}))),
                el('div', {class: 'col-6'}, campo('Prazo (dias úteis)', entradaInteira('prazoDias', {required: true, min: 0, max: 90, value: p.fretePrazoDias})))),
            el('button', {class: 'btn btn-sm btn-primary', type: 'submit', texto: 'Salvar frete'}));
        aoEnviar(formFrete, async () => {
            atualizar(await api.put(`/api/admin/pedidos/${p.id}/frete`, {valor: numeroDe(formFrete, 'valor'),
                prazoDias: numeroDe(formFrete, 'prazoDias')}), 'Frete ajustado. Total e data recalculados.');
        });
    }

    return cartao('Entrega', el('div', {},
        el('p', {class: 'af-quebra mb-2', texto: enderecoTexto}),
        copiar,
        dadosDoFrete(p.frete),
        el('div', {class: 'row mt-3'},
            el('div', {class: 'col-6'}, el('div', {class: 'af-subtitulo', texto: 'Entrega estimada até'}),
                el('div', {class: 'fw-semibold', texto: data(p.dataEstimadaEntrega)})),
            el('div', {class: 'col-6'}, el('div', {class: 'af-subtitulo', texto: 'Produção / preparo'}),
                el('div', {class: 'fw-semibold', texto: `${p.prazoProducaoDias} dia(s) útil(eis)`}))),
        formFrete));
}

const ORIGEM_FRETE = {
    MELHOR_ENVIO: 'cotado no Melhor Envio',
    TABELA_RESERVA: 'tabela de reserva (o Melhor Envio não respondeu)',
    MANUAL: 'ajustado no painel',
};

/** Serviço escolhido e caixa usada na cotação: o que é preciso para emitir a etiqueta no Melhor Envio. */
function dadosDoFrete(f) {
    const cm = valor => Number(valor).toLocaleString('pt-BR', {maximumFractionDigits: 1});
    return el('div', {class: 'mt-3'},
        el('div', {class: 'af-subtitulo', texto: 'Frete escolhido'}),
        el('div', {class: 'fw-semibold'}, f.servico, f.gratis ? el('span', {}, ' ', badge('grátis', 'green')) : null),
        el('div', {class: 'af-subtitulo', texto: ORIGEM_FRETE[f.origem] || f.origem}),
        f.pacote ? el('div', {class: 'af-subtitulo mt-1',
            texto: `Caixa: ${cm(f.pacote.comprimentoCm)} × ${cm(f.pacote.larguraCm)} × ${cm(f.pacote.alturaCm)} cm, ${f.pacote.pesoGramas} g`}) : null);
}

function cartaoStatus() {
    const p = pedido;
    const observacao = entrada('observacao', {maxlength: 500, placeholder: 'Observação (opcional, interna)'});
    const botoes = p.proximosStatus.map(status => botaoAcao(ACAO_STATUS_PEDIDO[status] || status,
        status === 'CANCELADO' ? 'btn-outline-danger w-100' : 'btn-outline-primary w-100',
        async () => atualizar(await api.post(`/api/admin/pedidos/${p.id}/status`,
            {status, observacao: observacao.value.trim() || null}), 'Status atualizado.'),
        CONFIRMAR[status] || null));
    return cartao('Andamento', el('div', {},
        el('div', {class: 'mb-2'}, 'Status atual: ', etiqueta(STATUS_PEDIDO, p.status)),
        p.status === 'AGUARDANDO_PAGAMENTO' && p.pagarAte
            ? alerta('warning', `Se não for pago até ${dataHora(p.pagarAte)}, o pedido é cancelado e o estoque volta.`) : null,
        botoes.length ? el('div', {}, el('div', {class: 'mb-2'}, observacao), el('div', {class: 'd-grid gap-2'}, botoes))
            : el('p', {class: 'af-subtitulo', texto: 'Pedido encerrado.'}),
        el('p', {class: 'mt-3 mb-0'}, el('a', {href: p.linkAcompanhamento, target: '_blank', rel: 'noopener', texto: 'Abrir a página do cliente'}))));
}

function cartaoCliente() {
    const c = pedido.cliente;
    const digitos = c.whatsapp.replace(/\D/g, '');
    const whatsapp = digitos.length >= 10 ? `https://wa.me/${digitos.startsWith('55') ? digitos : '55' + digitos}` : null;
    return cartao('Cliente', el('div', {},
        el('div', {class: 'fw-semibold', texto: c.nome}),
        el('div', {}, el('a', {href: 'mailto:' + c.email, texto: c.email})),
        el('div', {}, whatsapp ? el('a', {href: whatsapp, target: '_blank', rel: 'noopener noreferrer', texto: c.whatsapp})
            : el('span', {texto: c.whatsapp}))));
}

function cartaoRastreio() {
    const p = pedido;
    if (p.status === 'CANCELADO') {
        return null;
    }
    const form = el('form', {},
        campo('Código de rastreio', entrada('codigo', {required: true, maxlength: 60, value: p.codigoRastreio, placeholder: 'Ex.: BR123456789BR'})),
        el('button', {class: 'btn btn-sm btn-primary', type: 'submit', texto: p.codigoRastreio ? 'Atualizar rastreio' : 'Salvar rastreio'}));
    aoEnviar(form, async () => {
        atualizar(await api.put(`/api/admin/pedidos/${p.id}/rastreio`, {codigo: texto(form, 'codigo')}), 'Rastreio salvo.');
    });
    return cartao('Rastreio', form);
}

function cartaoHistorico() {
    return cartao('Histórico', el('ul', {class: 'list-unstyled mb-0'}, [...pedido.historico].reverse().map(h =>
        el('li', {class: 'mb-2'},
            etiqueta(STATUS_PEDIDO, h.status),
            el('div', {class: 'af-subtitulo', texto: `${dataHora(h.data)} · ${h.autor}`}),
            h.observacao ? el('div', {class: 'af-quebra', texto: h.observacao}) : null))));
}

iniciar().catch(() => {});
