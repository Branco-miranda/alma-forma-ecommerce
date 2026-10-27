/**
 * Produção: registrar peças prontas (soma o estoque e desconta o filamento) e a fila de produção,
 * com ordem editável pelos botões ↑ ↓ (funcionam igual no celular e no computador).
 */
import {api, query} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, carregando, caixaErro, vazio, alerta, cartao, avisar, duracao, gramas, icone} from '../dom.js';
import {campo, entradaInteira, selecao, aoEnviar, numeroDe, botaoAcao} from '../formulario.js';
import {ORIGEM_FILA, etiqueta} from '../rotulos.js';

let tela;
let areaFila;
let variantes = [];

async function iniciar() {
    tela = await montarLayout('producao', 'Produção');
    tela.titulo('Produção', 'Registrar peças prontas e organizar a fila');
    areaFila = el('div', {}, carregando());
    const areaFormularios = el('div', {}, carregando());
    substituir(tela.conteudo, el('div', {class: 'row row-cards'},
        el('div', {class: 'col-lg-5'}, areaFormularios),
        el('div', {class: 'col-lg-7'}, areaFila)));

    try {
        variantes = await carregarVariantes();
        substituir(areaFormularios, cartaoRegistrar(), el('div', {class: 'mt-3'}, cartaoAdicionarNaFila()));
    } catch (erro) {
        if (!erro.redirecionou) {
            substituir(areaFormularios, caixaErro(erro, () => location.reload()));
        }
    }
    await carregarFila();
}

/** Todas as variantes do catálogo, para os seletores (até 100 produtos). */
async function carregarVariantes() {
    const pagina = await api.get('/api/admin/produtos' + query({tamanho: 100}));
    return pagina.conteudo.flatMap(p => p.variantes.map(v => ({
        id: v.id, rotulo: `${p.nome} – ${v.nome} (${v.sku})`, produto: p.nome,
    }))).sort((a, b) => a.rotulo.localeCompare(b.rotulo, 'pt-BR'));
}

function seletorVariante() {
    return selecao('varianteId', [['', 'Escolha a variante'], ...variantes.map(v => [String(v.id), v.rotulo])], {required: true});
}

function cartaoRegistrar() {
    const resultado = el('div');
    const form = el('form', {},
        campo('Variante', seletorVariante()),
        campo('Quantidade pronta', entradaInteira('quantidade', {required: true, min: 1, max: 1000, value: 1})),
        el('button', {class: 'btn btn-primary', type: 'submit', texto: 'Registrar produção'}),
        resultado);

    aoEnviar(form, async () => {
        substituir(resultado);
        try {
            const r = await api.post('/api/admin/producao', {
                varianteId: numeroDe(form, 'varianteId'), quantidade: numeroDe(form, 'quantidade'),
            });
            avisar('Produção registrada.');
            substituir(resultado, alerta('success',
                el('div', {class: 'fw-semibold', texto: `${r.quantidadeProduzida} unidade(s) de ${r.sku}. Estoque agora: ${r.estoque}.`}),
                el('ul', {class: 'mb-0'}, r.consumo.map(c =>
                    el('li', {texto: `${c.filamento}: −${gramas(c.gramasConsumidos)} (restam ${gramas(c.estoqueRestanteGramas)})`})))));
        } catch (erro) {
            if (erro.status === 409 && erro.dados && erro.dados.faltas) {
                substituir(resultado, alerta('danger',
                    el('div', {class: 'fw-semibold', texto: 'Filamento insuficiente. Nada foi alterado.'}),
                    el('ul', {class: 'mb-0'}, erro.dados.faltas.map(f =>
                        el('li', {texto: `${f.filamento}: precisa de ${gramas(f.necessarioGramas)}, tem ${gramas(f.disponivelGramas)}`})))));
                return;
            }
            throw erro;
        }
    });

    return cartao('Registrar produção', variantes.length === 0
        ? vazio('Cadastre produtos com variantes para registrar produção.')
        : el('div', {}, el('p', {class: 'af-subtitulo', texto: 'Soma ao estoque da variante e desconta os gramas de cada filamento.'}), form));
}

function cartaoAdicionarNaFila() {
    const form = el('form', {},
        campo('Variante', seletorVariante()),
        el('div', {class: 'row'},
            el('div', {class: 'col-6'}, campo('Quantidade', entradaInteira('quantidade', {required: true, min: 1, max: 1000, value: 1}))),
            el('div', {class: 'col-6'}, campo('Origem', selecao('origem', Object.entries(ORIGEM_FILA).map(([k, [rotulo]]) => [k, rotulo]))))),
        el('button', {class: 'btn btn-outline-primary', type: 'submit', texto: 'Adicionar à fila'}));

    aoEnviar(form, async () => {
        desenharFila(await api.post('/api/admin/fila', {
            varianteId: numeroDe(form, 'varianteId'),
            quantidade: numeroDe(form, 'quantidade'),
            origem: form.elements.origem.value,
        }));
        avisar('Item adicionado ao fim da fila.');
    });
    return cartao('Adicionar à fila', variantes.length === 0 ? vazio('Nenhuma variante cadastrada.') : form);
}

async function carregarFila() {
    substituir(areaFila, carregando());
    try {
        desenharFila(await api.get('/api/admin/fila'));
    } catch (erro) {
        if (!erro.redirecionou) {
            substituir(areaFila, caixaErro(erro, carregarFila));
        }
    }
}

function desenharFila(fila) {
    const ids = fila.itens.map(i => i.id);
    const mover = async (indice, deslocamento) => {
        const nova = [...ids];
        [nova[indice], nova[indice + deslocamento]] = [nova[indice + deslocamento], nova[indice]];
        desenharFila(await api.put('/api/admin/fila/ordem', {itemIds: nova}));
    };

    const itens = fila.itens.map((item, i) => el('div', {class: 'list-group-item'},
        el('div', {class: 'd-flex align-items-center gap-2'},
            el('div', {class: 'd-flex flex-column gap-1'},
                botaoIcone('cima', 'Subir', i === 0, () => mover(i, -1)),
                botaoIcone('baixo', 'Descer', i === fila.itens.length - 1, () => mover(i, 1))),
            el('div', {class: 'flex-fill text-truncate'},
                el('div', {class: 'fw-semibold text-truncate', texto: `${i + 1}. ${item.produto}${item.variante ? ' – ' + item.variante : ''}`}),
                el('div', {class: 'af-subtitulo d-flex flex-wrap gap-2 align-items-center'},
                    etiqueta(ORIGEM_FILA, item.origem),
                    item.sku ? el('span', {texto: item.sku}) : null,
                    item.encomendaId ? el('a', {href: `encomenda.html?id=${encodeURIComponent(item.encomendaId)}`, texto: 'ver encomenda'}) : null,
                    item.pedidoId ? el('a', {href: `pedido.html?id=${encodeURIComponent(item.pedidoId)}`, texto: `ver pedido #${item.pedidoId}`}) : null,
                    el('span', {texto: `× ${item.quantidade}`}),
                    el('span', {class: 'af-tabular', texto: duracao(item.tempoTotalMin)})),
                item.descricao ? el('div', {class: 'af-subtitulo text-truncate', texto: item.descricao}) : null),
            botaoAcao('Remover', 'btn-sm btn-outline-danger', async () =>
                desenharFila(await api.delete(`/api/admin/fila/${item.id}`)), 'Tirar este item da fila?'))));

    substituir(areaFila, cartao('Fila de produção', el('div', {},
        el('div', {class: 'af-subtitulo mb-2'},
            el('strong', {class: 'text-body', texto: `Total estimado: ${duracao(fila.tempoTotalMin)}`}),
            ` (impressão ${duracao(fila.tempoImpressaoTotalMin)} + montagem ${duracao(fila.tempoMontagemTotalMin)})`),
        fila.itens.length === 0 ? vazio('A fila está vazia.') : el('div', {class: 'list-group list-group-flush'}, itens))));
}

function botaoIcone(nome, rotulo, desativado, acao) {
    const botao = el('button', {class: 'btn btn-sm btn-icon btn-ghost-secondary', type: 'button', title: rotulo,
        'aria-label': rotulo, disabled: desativado}, icone(nome));
    botao.addEventListener('click', async () => {
        botao.disabled = true;
        try {
            await acao();
        } catch (erro) {
            if (!erro.redirecionou) {
                window.alert(erro.message);
                await carregarFila();
            }
        }
    });
    return botao;
}

iniciar().catch(() => {});
