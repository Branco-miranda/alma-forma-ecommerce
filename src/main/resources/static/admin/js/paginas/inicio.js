/**
 * Início: o que precisa de atenção hoje. Cada cartão carrega sozinho; se um falhar, os outros
 * continuam aparecendo.
 */
import {api, query} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, carregando, caixaErro, vazio, duracao, gramas, dataHora, reais} from '../dom.js';
import {STATUS_ENCOMENDA, STATUS_COBRANCA, ORIGEM_FILA, etiqueta} from '../rotulos.js';

const AGUARDANDO = ['ORCADA', 'APROVADA_PELO_CLIENTE', 'AGUARDANDO_SINAL'];

async function iniciar() {
    const tela = await montarLayout('inicio', 'Início');
    tela.titulo('Início', 'O que precisa da sua atenção');

    const numeros = el('div', {class: 'row row-cards mb-3'});
    const listas = el('div', {class: 'row row-cards'});
    substituir(tela.conteudo, numeros, listas);

    const cartoes = {
        pagamentos: novoCartao('Pagamentos que pedem atenção', 'pedidos.html', 'Ver pedidos'),
        pedidos: novoCartao('Pedidos aguardando pagamento', 'pedidos.html?status=AGUARDANDO_PAGAMENTO', 'Ver pedidos'),
        filamentos: novoCartao('Filamentos abaixo do mínimo', 'filamentos.html', 'Ver filamentos'),
        fila: novoCartao('Fila de produção', 'producao.html', 'Abrir produção'),
        novas: novoCartao('Encomendas novas', 'encomendas.html?status=SOLICITADA', 'Ver todas'),
        aguardando: novoCartao('Encomendas aguardando o cliente', 'encomendas.html', 'Ver encomendas'),
    };
    const resumos = {
        pagamentos: novoResumo('Pagamentos com alerta'),
        pedidos: novoResumo('Pedidos aguardando pagamento'),
        filamentos: novoResumo('Filamentos abaixo do mínimo'),
        fila: novoResumo('Itens na fila'),
        novas: novoResumo('Encomendas novas'),
        aguardando: novoResumo('Aguardando o cliente'),
    };
    Object.values(resumos).forEach(r => numeros.append(r.coluna));
    Object.values(cartoes).forEach(c => listas.append(c.coluna));

    // Pago com pedido cancelado, em duplicidade, valor divergente ou contestação: some ao registrar o reembolso.
    carregar(cartoes.pagamentos, resumos.pagamentos, () => api.get('/api/admin/cobrancas/alertas'), alertas => {
        resumos.pagamentos.definir(alertas.length, alertas.length ? 'reembolso ou conferência' : 'tudo em ordem');
        return alertas.length === 0 ? vazio('Nenhum pagamento pedindo atenção.')
            : lista(alertas.slice(0, 6).map(a => el('a', {class: 'list-group-item list-group-item-action',
                    href: a.pedidoId ? `pedido.html?id=${encodeURIComponent(a.pedidoId)}` : `encomenda.html?id=${encodeURIComponent(a.encomendaId)}`},
                el('div', {class: 'd-flex justify-content-between gap-2'},
                    el('div', {},
                        el('strong', {texto: a.pedidoId ? `Pedido #${a.pedidoId}` : `Encomenda #${a.encomendaId}`}),
                        el('div', {class: 'af-subtitulo', texto: a.alerta})),
                    el('div', {class: 'text-end'}, etiqueta(STATUS_COBRANCA, a.status),
                        el('div', {class: 'af-tabular', texto: reais(a.valor)}))))));
    });

    carregar(cartoes.pedidos, resumos.pedidos,
        () => api.get('/api/admin/pedidos' + query({status: 'AGUARDANDO_PAGAMENTO', tamanho: 6})), pagina => {
            resumos.pedidos.definir(pagina.totalElementos, 'o cliente ainda não pagou');
            return pagina.conteudo.length === 0 ? vazio('Nenhum pedido aguardando pagamento.')
                : lista(pagina.conteudo.map(p => el('a', {class: 'list-group-item list-group-item-action',
                        href: `pedido.html?id=${encodeURIComponent(p.id)}`},
                    el('div', {class: 'd-flex justify-content-between gap-2'},
                        el('div', {class: 'text-truncate'}, el('strong', {texto: `#${p.id} ${p.clienteNome}`}),
                            el('div', {class: 'af-subtitulo', texto: p.pagarAte ? `pagar até ${dataHora(p.pagarAte)}` : ''})),
                        el('span', {class: 'af-tabular', texto: reais(p.total)})))));
        });

    carregar(cartoes.filamentos, resumos.filamentos, () => api.get('/api/admin/filamentos'), filamentos => {
        const abaixo = filamentos.filter(f => f.abaixoDoMinimo);
        resumos.filamentos.definir(abaixo.length, abaixo.length ? 'hora de comprar' : 'tudo em ordem');
        return abaixo.length === 0 ? vazio('Nenhum filamento abaixo do mínimo.')
            : lista(abaixo.map(f => linha(f.nome,
                el('span', {class: 'text-danger af-tabular', texto: `${gramas(f.estoqueGramas)} de ${gramas(f.estoqueMinimoGramas)}`}))));
    });

    carregar(cartoes.fila, resumos.fila, () => api.get('/api/admin/fila'), fila => {
        resumos.fila.definir(fila.itens.length, `${duracao(fila.tempoTotalMin)} no total`);
        return fila.itens.length === 0 ? vazio('A fila está vazia.')
            : lista(fila.itens.slice(0, 6).map(item => linha(
                `${item.posicao + 1}. ${item.produto}${item.variante ? ' – ' + item.variante : ''} × ${item.quantidade}`,
                el('span', {class: 'd-flex gap-2 align-items-center'}, etiqueta(ORIGEM_FILA, item.origem),
                    el('span', {class: 'af-tabular', texto: duracao(item.tempoTotalMin)})))));
    });

    carregar(cartoes.novas, resumos.novas,
        () => api.get('/api/admin/encomendas' + query({status: 'SOLICITADA', tamanho: 6})), pagina => {
            resumos.novas.definir(pagina.totalElementos, 'esperando análise');
            return pagina.conteudo.length === 0 ? vazio('Nenhuma encomenda nova.')
                : lista(pagina.conteudo.map(encomendaLinha));
        });

    carregar(cartoes.aguardando, resumos.aguardando,
        () => api.get('/api/admin/encomendas' + query({status: AGUARDANDO, tamanho: 6})), pagina => {
            resumos.aguardando.definir(pagina.totalElementos, 'aprovação ou sinal');
            return pagina.conteudo.length === 0 ? vazio('Nenhuma encomenda aguardando.')
                : lista(pagina.conteudo.map(encomendaLinha));
        });
}

function encomendaLinha(e) {
    return el('a', {class: 'list-group-item list-group-item-action', href: `encomenda.html?id=${encodeURIComponent(e.id)}`},
        el('div', {class: 'd-flex justify-content-between gap-2'},
            el('div', {class: 'text-truncate'},
                el('strong', {texto: `#${e.id} ${e.clienteNome}`}),
                el('div', {class: 'af-subtitulo text-truncate', texto: e.descricao})),
            el('div', {class: 'text-end'},
                etiqueta(STATUS_ENCOMENDA, e.status),
                el('div', {class: 'af-subtitulo', texto: e.valorTotal != null ? reais(e.valorTotal) : dataHora(e.criadoEm)}))));
}

function novoResumo(rotulo) {
    const valor = el('div', {class: 'af-numero-grande', texto: '…'});
    const detalhe = el('div', {class: 'af-subtitulo'});
    const coluna = el('div', {class: 'col-6 col-lg'},
        el('div', {class: 'card card-sm'}, el('div', {class: 'card-body'},
            el('div', {class: 'af-subtitulo', texto: rotulo}), valor, detalhe)));
    return {
        coluna,
        definir(numero, texto) {
            valor.textContent = String(numero);
            detalhe.textContent = texto;
        },
        erro() {
            valor.textContent = '—';
            detalhe.textContent = 'não carregou';
        },
    };
}

function novoCartao(titulo, href, rotuloLink) {
    const corpo = el('div', {}, carregando());
    const coluna = el('div', {class: 'col-12 col-lg-6'},
        el('div', {class: 'card h-100'},
            el('div', {class: 'card-header'},
                el('h3', {class: 'card-title', texto: titulo}),
                el('div', {class: 'card-actions'}, el('a', {href, class: 'btn btn-sm btn-ghost-primary', texto: rotuloLink}))),
            el('div', {class: 'card-body'}, corpo)));
    return {coluna, corpo};
}

async function carregar(cartao, resumo, buscar, desenhar) {
    substituir(cartao.corpo, carregando());
    try {
        substituir(cartao.corpo, desenhar(await buscar()));
    } catch (erro) {
        if (erro.redirecionou) {
            return;
        }
        resumo.erro();
        substituir(cartao.corpo, caixaErro(erro, () => carregar(cartao, resumo, buscar, desenhar)));
    }
}

function lista(itens) {
    return el('div', {class: 'list-group list-group-flush'}, itens);
}

function linha(texto, direita) {
    return el('div', {class: 'list-group-item d-flex justify-content-between align-items-center gap-2'},
        el('span', {class: 'text-truncate', texto}), direita);
}

iniciar().catch(() => {});
