/**
 * Detalhe da encomenda: dados do cliente, imagens de referência, estimativa de custo, orçamento,
 * mudanças de status (só as permitidas agora), histórico e notas internas.
 */
import {api} from '../api.js';
import {montarLayout} from '../layout.js';
import {
    el, substituir, carregando, caixaErro, vazio, alerta, cartao, badge, avisar, reais, percentual,
    duracao, dataHora, data, parametro, urlSegura,
} from '../dom.js';
import {campo, entrada, entradaDecimal, entradaInteira, areaTexto, selecao, aoEnviar, texto, numeroDe, botaoAcao} from '../formulario.js';
import {STATUS_ENCOMENDA, ACAO_STATUS_ENCOMENDA, etiqueta} from '../rotulos.js';
import {cartaoCobrancas} from '../cobrancas.js';

/** Transições que pedem confirmação. */
const CONFIRMAR = {
    CANCELADA: 'Cancelar esta encomenda? Isso não pode ser desfeito.',
    RECUSADA: 'Recusar esta encomenda? Isso não pode ser desfeito.',
    SINAL_PAGO: 'Confirmar que o sinal foi pago fora do Mercado Pago? A encomenda entra na fila de produção.',
};

let tela;
let encomenda;
let filamentos = [];

async function iniciar() {
    tela = await montarLayout('encomendas', 'Encomenda');
    await carregar();
}

async function carregar() {
    const id = parametro('id');
    substituir(tela.conteudo, carregando());
    try {
        [encomenda, filamentos] = await Promise.all([
            api.get(`/api/admin/encomendas/${encodeURIComponent(id)}`),
            api.get('/api/admin/filamentos'),
        ]);
        desenhar();
    } catch (erro) {
        if (!erro.redirecionou) {
            substituir(tela.conteudo, caixaErro(erro, carregar));
        }
    }
}

function atualizar(nova, mensagem) {
    encomenda = nova;
    desenhar();
    avisar(mensagem);
}

function desenhar() {
    const e = encomenda;
    tela.titulo(`Encomenda #${e.id}`, `${e.cliente.nome} · recebida em ${dataHora(e.criadoEm)}`);
    substituir(tela.acoes, etiqueta(STATUS_ENCOMENDA, e.status));

    substituir(tela.conteudo, el('div', {class: 'row row-cards'},
        el('div', {class: 'col-lg-8'},
            el('div', {class: 'd-flex flex-column gap-3'},
                cartaoPedido(),
                cartaoEstimativa(),
                cartaoOrcamento(),
                cartaoCobrancas(e.cobrancas, async mensagem => {
                    await carregar();
                    avisar(mensagem);
                }))),
        el('div', {class: 'col-lg-4'},
            el('div', {class: 'd-flex flex-column gap-3'},
                cartaoStatus(),
                cartaoCliente(),
                cartaoNotas(),
                cartaoHistorico()))));
}

// ---------- Pedido do cliente ----------

function cartaoPedido() {
    const e = encomenda;
    const linha = (rotulo, valor) => valor ? el('div', {class: 'mb-2'},
        el('div', {class: 'af-subtitulo', texto: rotulo}), el('div', {class: 'af-quebra', texto: valor})) : null;
    const imagens = e.imagens.map((img, i) => {
        const url = urlSegura(img.url);
        return url ? el('a', {href: url, target: '_blank', rel: 'noopener'},
            el('img', {src: url, alt: `Referência ${i + 1}`, loading: 'lazy'})) : null;
    });
    return cartao('Pedido do cliente', el('div', {},
        linha('Descrição', e.descricao),
        linha('Personalização', e.personalizacao),
        linha('Cor desejada', e.corDesejada),
        linha('Medidas aproximadas', e.medidasAproximadas),
        e.produtoBase ? el('div', {class: 'mb-2'}, el('div', {class: 'af-subtitulo', texto: 'Produto base'}),
            el('a', {href: `produto.html?id=${encodeURIComponent(e.produtoBase.id)}`, texto: e.produtoBase.nome})) : null,
        e.variantesProdutoBase.length ? el('div', {class: 'mb-2'},
            el('div', {class: 'af-subtitulo', texto: 'Custo das variantes do produto base'}),
            el('ul', {class: 'mb-0'}, e.variantesProdutoBase.map(v =>
                el('li', {texto: `${v.nome}: custo ${reais(v.custo.total)}, sugerido ${reais(v.custo.precoSugerido)}`})))) : null,
        el('div', {class: 'af-subtitulo mb-1', texto: 'Imagens de referência'}),
        imagens.length ? el('div', {class: 'af-imagem-grade'}, imagens) : vazio('Sem imagens.')));
}

// ---------- Estimativa ----------

function cartaoEstimativa() {
    const est = encomenda.estimativa;
    const linhasFilamento = el('div');
    const adicionarLinha = (filamentoId = '', g = '') => {
        const seletor = selecao('filamentoId', [['', 'Filamento'], ...filamentos.map(f => [String(f.id), f.nome])], {required: true});
        seletor.value = filamentoId ? String(filamentoId) : '';
        const linhaEl = el('div', {class: 'row g-2 mb-2 af-linha-filamento'},
            el('div', {class: 'col-7'}, seletor, el('div', {class: 'invalid-feedback'})),
            el('div', {class: 'col-3'}, entradaDecimal('gramas', {required: true, min: 0.01, placeholder: 'g', value: g}),
                el('div', {class: 'invalid-feedback'})),
            el('div', {class: 'col-2'}, el('button', {class: 'btn btn-outline-secondary w-100', type: 'button', texto: '×',
                'aria-label': 'Remover filamento', onclick: () => linhaEl.remove()})));
        linhasFilamento.append(linhaEl);
    };
    (est ? est.filamentos : []).forEach(f => adicionarLinha(f.filamentoId, f.gramas));

    const form = el('form', {},
        el('p', {class: 'af-subtitulo', texto: 'Valores da encomenda inteira. Interno: o cliente nunca vê. Os tempos também alimentam a fila.'}),
        el('div', {class: 'row'},
            el('div', {class: 'col-6 col-md-3'}, campo('Impressão (min)', entradaInteira('tempoImpressaoMin', {required: true, min: 0,
                value: est?.tempoImpressaoMin}))),
            el('div', {class: 'col-6 col-md-3'}, campo('Montagem (min)', entradaInteira('tempoMontagemMin', {required: true, min: 0,
                value: est?.tempoMontagemMin ?? 0}))),
            el('div', {class: 'col-6 col-md-3'}, campo('Embalagem (R$)', entradaDecimal('custoEmbalagem', {required: true, min: 0,
                value: est?.custoEmbalagem ?? 0}))),
            el('div', {class: 'col-6 col-md-3'}, campo('Componentes (R$)', entradaDecimal('custoComponentes', {required: true, min: 0,
                value: est?.custoComponentes ?? 0})))),
        el('div', {class: 'form-label', texto: 'Filamentos'}),
        linhasFilamento,
        el('button', {class: 'btn btn-sm btn-outline-secondary mb-3', type: 'button', texto: 'Adicionar filamento',
            onclick: () => adicionarLinha()}),
        el('div', {}, el('button', {class: 'btn btn-primary', type: 'submit', texto: 'Calcular e salvar estimativa'})));

    aoEnviar(form, async () => {
        const filamentosEstimados = [...linhasFilamento.querySelectorAll('.af-linha-filamento')].map(linhaEl => ({
            filamentoId: Number(linhaEl.querySelector('select').value),
            gramas: Number(linhaEl.querySelector('input').value),
        }));
        atualizar(await api.put(`/api/admin/encomendas/${encomenda.id}/estimativa`, {
            tempoImpressaoMin: numeroDe(form, 'tempoImpressaoMin'),
            tempoMontagemMin: numeroDe(form, 'tempoMontagemMin'),
            custoEmbalagem: numeroDe(form, 'custoEmbalagem'),
            custoComponentes: numeroDe(form, 'custoComponentes'),
            filamentos: filamentosEstimados,
        }), 'Estimativa salva.');
    });

    const resultado = est ? el('div', {class: 'card card-sm bg-light mb-3'}, el('div', {class: 'card-body'},
        el('div', {class: 'row'},
            el('div', {class: 'col-6 col-md-3'}, el('div', {class: 'af-subtitulo', texto: 'Custo'}),
                el('div', {class: 'h3 m-0', texto: reais(est.custo.total)})),
            el('div', {class: 'col-6 col-md-3'}, el('div', {class: 'af-subtitulo', texto: 'Preço sugerido'}),
                el('div', {class: 'h3 m-0', texto: reais(est.custo.precoSugerido)})),
            el('div', {class: 'col-12 col-md-6 af-subtitulo'},
                `Material ${reais(est.custo.material)} · energia ${reais(est.custo.energia)} · máquina ${reais(est.custo.horaMaquina)} · `
                + `mão de obra ${reais(est.custo.maoDeObra)} · falhas ${reais(est.custo.falhas)} · `
                + `${duracao(est.tempoImpressaoMin)} de impressão`)))) : null;

    return cartao('Estimativa de custo (interna)', el('div', {}, resultado,
        encomenda.status === 'CONCLUIDA' || encomenda.status === 'RECUSADA' || encomenda.status === 'CANCELADA' ? null : form));
}

// ---------- Orçamento ----------

function cartaoOrcamento() {
    const e = encomenda;
    const orc = e.orcamento;
    const podeOrcar = ['SOLICITADA', 'EM_ANALISE', 'ORCADA'].includes(e.status);
    const link = location.origin + e.linkAcompanhamento;

    const atual = orc ? el('div', {class: 'mb-3'},
        el('div', {class: 'row'},
            info('Valor total', reais(orc.valorTotal)),
            info(`Sinal (${percentual(orc.percentualSinal)})`, reais(orc.valorSinal)),
            info('Prazo', `${orc.prazoDias} dia(s)`),
            info('Válido até', data(orc.validoAte), orc.vencido ? badge('vencido', 'red') : null)),
        orc.observacao ? el('p', {class: 'af-quebra af-subtitulo mt-2', texto: orc.observacao}) : null) : null;

    const copiar = el('button', {class: 'btn btn-outline-secondary', type: 'button', texto: 'Copiar link'});
    copiar.addEventListener('click', async () => {
        try {
            await navigator.clipboard.writeText(link);
            avisar('Link copiado. Envie ao cliente.');
        } catch {
            window.prompt('Copie o link:', link);
        }
    });

    let form = null;
    if (podeOrcar) {
        form = el('form', {},
            el('div', {class: 'row'},
                el('div', {class: 'col-6 col-md-4'}, campo('Valor total (R$)', entradaDecimal('valorTotal', {required: true, min: 0.01,
                    value: orc?.valorTotal ?? e.estimativa?.custo.precoSugerido}))),
                el('div', {class: 'col-6 col-md-4'}, campo('% de sinal', entradaDecimal('percentualSinal', {min: 0.01, max: 100,
                    placeholder: `padrão: ${e.percentualSinalPadrao}`, value: orc?.percentualSinal}))),
                el('div', {class: 'col-6 col-md-2'}, campo('Prazo (dias)', entradaInteira('prazoDias', {required: true, min: 1, max: 365,
                    value: orc?.prazoDias}))),
                el('div', {class: 'col-6 col-md-2'}, campo('Validade (dias)', entradaInteira('validadeDias', {required: true, min: 1,
                    max: 90, value: 7})))),
            campo('Observação para o cliente', areaTexto('observacaoCliente', {maxlength: 2000, value: orc?.observacao ?? ''})),
            el('button', {class: 'btn btn-primary', type: 'submit', texto: orc ? 'Enviar novo orçamento' : 'Enviar orçamento'}));

        aoEnviar(form, async () => {
            atualizar(await api.put(`/api/admin/encomendas/${e.id}/orcamento`, {
                valorTotal: numeroDe(form, 'valorTotal'),
                percentualSinal: numeroDe(form, 'percentualSinal'),
                prazoDias: numeroDe(form, 'prazoDias'),
                validadeDias: numeroDe(form, 'validadeDias'),
                observacaoCliente: texto(form, 'observacaoCliente'),
            }), 'Orçamento enviado. O cliente foi avisado.');
        });
    }

    return cartao('Orçamento', el('div', {},
        atual,
        el('div', {class: 'input-group mb-3'},
            el('input', {class: 'form-control', type: 'text', readonly: true, value: link, 'aria-label': 'Link de acompanhamento'}),
            copiar),
        form ?? (orc ? null : vazio('Sem orçamento.'))));
}

function info(rotulo, valor, extra = null) {
    return el('div', {class: 'col-6 col-md-3 mb-2'},
        el('div', {class: 'af-subtitulo', texto: rotulo}), el('div', {class: 'fw-semibold'}, valor, extra ? ' ' : null, extra));
}

// ---------- Status ----------

function cartaoStatus() {
    const e = encomenda;
    const proximos = e.proximosStatus.filter(s => s !== 'ORCADA');
    const observacao = entrada('observacao', {maxlength: 500, placeholder: 'Observação (opcional, interna)'});
    const botoes = proximos.map(status => botaoAcao(ACAO_STATUS_ENCOMENDA[status] || status,
        ['CANCELADA', 'RECUSADA'].includes(status) ? 'btn-outline-danger w-100' : 'btn-outline-primary w-100',
        async () => {
            atualizar(await api.post(`/api/admin/encomendas/${e.id}/status`, {status, observacao: observacao.value.trim() || null}),
                'Status atualizado.');
        }, CONFIRMAR[status] || null));

    return cartao('Andamento', el('div', {},
        el('div', {class: 'mb-2'}, 'Status atual: ', etiqueta(STATUS_ENCOMENDA, e.status)),
        e.status === 'ORCADA' && e.orcamento && !e.orcamento.vencido
            ? alerta('info', 'Aguardando o cliente aprovar ou recusar pelo link.') : null,
        proximos.length ? el('div', {}, el('div', {class: 'mb-2'}, observacao), el('div', {class: 'd-grid gap-2'}, botoes))
            : vazio('Encomenda encerrada.')));
}

// ---------- Cliente ----------

function cartaoCliente() {
    const c = encomenda.cliente;
    const digitos = c.whatsapp.replace(/\D/g, '');
    const whatsapp = digitos.length >= 10 ? `https://wa.me/${digitos.startsWith('55') ? digitos : '55' + digitos}` : null;
    return cartao('Cliente', el('div', {},
        el('div', {class: 'fw-semibold', texto: c.nome}),
        el('div', {}, el('a', {href: 'mailto:' + encodeURIComponent(c.email).replace('%40', '@'), texto: c.email})),
        el('div', {}, whatsapp ? el('a', {href: whatsapp, target: '_blank', rel: 'noopener noreferrer', texto: c.whatsapp})
            : el('span', {texto: c.whatsapp}))));
}

// ---------- Notas internas ----------

function cartaoNotas() {
    const form = el('form', {},
        campo('Nova nota', areaTexto('texto', {required: true, maxlength: 5000, rows: 2})),
        el('button', {class: 'btn btn-sm btn-primary', type: 'submit', texto: 'Adicionar nota'}));
    aoEnviar(form, async () => {
        atualizar(await api.post(`/api/admin/encomendas/${encomenda.id}/notas`, {texto: texto(form, 'texto')}), 'Nota adicionada.');
    });
    return cartao('Notas internas', el('div', {},
        encomenda.notas.length === 0 ? vazio('Nenhuma nota.') : el('div', {class: 'mb-3'}, encomenda.notas.map(n =>
            el('div', {class: 'mb-2 pb-2 border-bottom'},
                el('div', {class: 'af-quebra', texto: n.texto}),
                el('div', {class: 'af-subtitulo', texto: `${n.autor} · ${dataHora(n.data)}`})))),
        form));
}

// ---------- Histórico ----------

function cartaoHistorico() {
    return cartao('Histórico', el('ul', {class: 'list-unstyled mb-0'}, [...encomenda.historico].reverse().map(h =>
        el('li', {class: 'mb-2'},
            etiqueta(STATUS_ENCOMENDA, h.status),
            el('div', {class: 'af-subtitulo', texto: `${dataHora(h.data)} · ${h.autor}`}),
            h.observacao ? el('div', {class: 'af-quebra', texto: h.observacao}) : null))));
}

iniciar().catch(() => {});
