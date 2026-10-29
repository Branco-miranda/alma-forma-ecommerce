/**
 * Formulário do produto, em abas: Dados, Peças, Variantes, Custo, Canais, Imagens e Origem do modelo.
 * Toda alteração devolve o produto completo da API (com custo recalculado e avisos), e a tela é
 * redesenhada a partir dele, na mesma aba.
 */
import {api} from '../api.js';
import {montarLayout} from '../layout.js';
import {
    el, substituir, carregando, caixaErro, vazio, alerta, cartao, badge, avisar, reais, gramas, numero,
    percentual, duracao, centavos, parametro, urlSegura,
} from '../dom.js';
import {
    campo, entrada, entradaDecimal, entradaInteira, areaTexto, selecao, aoEnviar, texto, numeroDe, botaoAcao,
} from '../formulario.js';
import {STATUS_PRODUTO, DISPONIBILIDADE, ORIGEM_MODELO, etiqueta} from '../rotulos.js';

const ABAS = [
    ['dados', 'Dados'],
    ['pecas', 'Peças'],
    ['variantes', 'Variantes'],
    ['custo', 'Custo'],
    ['canais', 'Canais'],
    ['imagens', 'Imagens'],
    ['origem', 'Origem do modelo'],
];
const TIPOS_IMAGEM = ['image/jpeg', 'image/png', 'image/webp'];
const TAMANHO_MAXIMO_IMAGEM = 5 * 1024 * 1024;

let tela;
let produto = null;
let filamentos = null;

async function iniciar() {
    tela = await montarLayout('produtos', 'Produto');
    const id = parametro('id');
    if (!id) {
        tela.titulo('Novo produto', 'Comece pelos dados básicos; peças, variantes e imagens vêm depois.');
        substituir(tela.conteudo, cartao('Dados do produto', formularioDados(null)));
        return;
    }
    await carregar(id);
}

async function carregar(id) {
    substituir(tela.conteudo, carregando());
    try {
        [produto, filamentos] = await Promise.all([
            api.get(`/api/admin/produtos/${encodeURIComponent(id)}`),
            api.get('/api/admin/filamentos'),
        ]);
        desenhar();
    } catch (erro) {
        if (!erro.redirecionou) {
            substituir(tela.conteudo, caixaErro(erro, () => carregar(id)));
        }
    }
}

/** Guarda o produto devolvido pela API e redesenha a tela. */
function atualizar(novo, mensagem = 'Salvo.') {
    produto = novo;
    desenhar();
    avisar(mensagem);
}

function abaAtiva() {
    const aba = location.hash.replace('#', '');
    return ABAS.some(([chave]) => chave === aba) ? aba : 'dados';
}

function desenhar() {
    tela.titulo(produto.nome, `${DISPONIBILIDADE[produto.disponibilidade]} · /${produto.slug}`);
    substituir(tela.acoes,
        etiqueta(STATUS_PRODUTO, produto.status),
        produto.status === 'PUBLICADO'
            ? botaoAcao('Despublicar', 'btn-outline-secondary', async () =>
                atualizar(await api.post(`/api/admin/produtos/${produto.id}/despublicar`), 'Produto despublicado.'))
            : botaoAcao('Publicar', 'btn-success', async () =>
                atualizar(await api.post(`/api/admin/produtos/${produto.id}/publicar`), 'Produto publicado.')),
        botaoAcao('Excluir', 'btn-outline-danger', async () => {
            await api.delete(`/api/admin/produtos/${produto.id}`);
            location.href = 'produtos.html';
        }, `Excluir "${produto.nome}" com peças, variantes e imagens? Não dá para desfazer.`));

    const ativa = abaAtiva();
    const abas = el('ul', {class: 'nav nav-tabs card-header-tabs af-abas', role: 'tablist'},
        ABAS.map(([chave, rotulo]) => el('li', {class: 'nav-item', role: 'presentation'},
            el('a', {class: 'nav-link' + (chave === ativa ? ' active' : ''), href: '#' + chave, role: 'tab',
                'aria-selected': chave === ativa ? 'true' : 'false', texto: rotulo}))));

    const conteudoAba = {
        dados: () => formularioDados(produto),
        pecas: abaPecas,
        variantes: abaVariantes,
        custo: abaCusto,
        canais: abaCanais,
        imagens: abaImagens,
        origem: abaOrigem,
    }[ativa]();

    substituir(tela.conteudo,
        produto.avisos.length ? alerta('warning',
            el('div', {class: 'fw-semibold mb-1', texto: 'Atenção'}),
            el('ul', {class: 'mb-0'}, produto.avisos.map(aviso => el('li', {texto: aviso})))) : null,
        el('div', {class: 'card'},
            el('div', {class: 'card-header'}, abas),
            el('div', {class: 'card-body'}, conteudoAba)));
}

window.addEventListener('hashchange', () => {
    if (produto) {
        desenhar();
    }
});

/** Corpo completo do PUT do produto (a API exige todos os campos), com os valores trocados. */
function corpoProduto(trocas = {}) {
    return {
        nome: produto.nome,
        slug: produto.slug,
        descricao: produto.descricao,
        precoVenda: produto.precoVenda,
        disponibilidade: produto.disponibilidade,
        prazoProducaoDias: produto.prazoProducaoDias,
        observacoesPreparo: produto.observacoesPreparo,
        tempoMontagemMin: produto.tempoMontagemMin,
        custoEmbalagem: produto.custoEmbalagem,
        pesoEmbaladoGramas: produto.pesoEmbaladoGramas,
        embalagemComprimentoCm: produto.embalagemComprimentoCm,
        embalagemLarguraCm: produto.embalagemLarguraCm,
        embalagemAlturaCm: produto.embalagemAlturaCm,
        origemModelo: produto.origemModelo,
        tipoLicenca: produto.tipoLicenca,
        linkModelo: produto.linkModelo,
        creditoAutor: produto.creditoAutor,
        ...trocas,
    };
}

// ===================== Dados =====================

function formularioDados(atual) {
    const preco = entradaDecimal('precoVenda', {required: true, min: 0.01, value: atual?.precoVenda});
    const disponibilidade = selecao('disponibilidade', Object.entries(DISPONIBILIDADE));
    disponibilidade.value = atual?.disponibilidade ?? 'EM_ESTOQUE';
    const prazo = entradaInteira('prazoProducaoDias', {min: 1, max: 365, value: atual?.prazoProducaoDias});
    const campoPrazo = campo('Prazo de produção (dias)', prazo, 'Obrigatório para produtos sob encomenda.');

    const atualizarPrazo = () => {
        const sobEncomenda = disponibilidade.value === 'SOB_ENCOMENDA';
        prazo.required = sobEncomenda;
        campoPrazo.querySelector('label').classList.toggle('required', sobEncomenda);
    };
    disponibilidade.addEventListener('change', atualizarPrazo);
    atualizarPrazo();

    const form = el('form', {},
        el('div', {class: 'row'},
            el('div', {class: 'col-lg-8'},
                campo('Nome', entrada('nome', {required: true, maxlength: 200, value: atual?.nome})),
                campo('Slug (endereço na vitrine)', entrada('slug', {maxlength: 200, pattern: '[a-z0-9]+(-[a-z0-9]+)*',
                    placeholder: 'gerado a partir do nome', value: atual?.slug}),
                'Só letras minúsculas sem acento, números e hífens. Vazio: gerado automaticamente.'),
                campo('Descrição', areaTexto('descricao', {rows: 5, maxlength: 20000, value: atual?.descricao ?? ''})),
                el('div', {class: 'row'},
                    el('div', {class: 'col-sm-6'}, campo('Disponibilidade', disponibilidade)),
                    el('div', {class: 'col-sm-6'}, campoPrazo)),
                campo('Observações de preparo (internas)', areaTexto('observacoesPreparo', {maxlength: 5000,
                    value: atual?.observacoesPreparo ?? ''}), 'Nunca aparecem para o cliente.'),
                el('div', {class: 'row'},
                    el('div', {class: 'col-sm-6'}, campo('Tempo de montagem (min)', entradaInteira('tempoMontagemMin', {
                        min: 0, value: atual?.tempoMontagemMin ?? 0}))),
                    el('div', {class: 'col-sm-6'}, campo('Custo de embalagem (R$)', entradaDecimal('custoEmbalagem', {
                        min: 0, value: atual?.custoEmbalagem ?? 0})))),
                el('h4', {class: 'mt-2', texto: 'Embalagem para o frete'}),
                el('p', {class: 'af-subtitulo', texto: 'Produto já embalado, pronto para postar. Sem peso e medidas, o frete não é calculado e o cliente não consegue finalizar a compra.'}),
                el('div', {class: 'row'},
                    el('div', {class: 'col-6 col-md-3'}, campo('Peso (g)', entradaInteira('pesoEmbaladoGramas', {
                        min: 1, max: 30000, value: atual?.pesoEmbaladoGramas}))),
                    el('div', {class: 'col-6 col-md-3'}, campo('Comprimento (cm)', entradaDecimal('embalagemComprimentoCm', {
                        min: 0.1, max: 200, step: '0.1', value: atual?.embalagemComprimentoCm}))),
                    el('div', {class: 'col-6 col-md-3'}, campo('Largura (cm)', entradaDecimal('embalagemLarguraCm', {
                        min: 0.1, max: 200, step: '0.1', value: atual?.embalagemLarguraCm}))),
                    el('div', {class: 'col-6 col-md-3'}, campo('Altura (cm)', entradaDecimal('embalagemAlturaCm', {
                        min: 0.1, max: 200, step: '0.1', value: atual?.embalagemAlturaCm}))))),
            el('div', {class: 'col-lg-4'},
                campo('Preço de venda (R$)', preco),
                atual ? painelMargem(preco) : alerta('info', 'O custo e a margem aparecem depois de cadastrar peças e variantes.'))),
        el('button', {class: 'btn btn-primary', type: 'submit', texto: atual ? 'Salvar dados' : 'Criar produto'}));

    aoEnviar(form, async () => {
        const dados = {
            nome: texto(form, 'nome'),
            slug: texto(form, 'slug'),
            descricao: texto(form, 'descricao'),
            precoVenda: numeroDe(form, 'precoVenda'),
            disponibilidade: form.elements.disponibilidade.value,
            prazoProducaoDias: numeroDe(form, 'prazoProducaoDias'),
            observacoesPreparo: texto(form, 'observacoesPreparo'),
            tempoMontagemMin: numeroDe(form, 'tempoMontagemMin'),
            custoEmbalagem: numeroDe(form, 'custoEmbalagem'),
            pesoEmbaladoGramas: numeroDe(form, 'pesoEmbaladoGramas'),
            embalagemComprimentoCm: numeroDe(form, 'embalagemComprimentoCm'),
            embalagemLarguraCm: numeroDe(form, 'embalagemLarguraCm'),
            embalagemAlturaCm: numeroDe(form, 'embalagemAlturaCm'),
        };
        if (!atual) {
            const criado = await api.post('/api/admin/produtos', dados);
            location.href = `produto.html?id=${encodeURIComponent(criado.id)}#pecas`;
            return;
        }
        atualizar(await api.put(`/api/admin/produtos/${produto.id}`, corpoProduto(dados)), 'Dados salvos.');
    });
    return form;
}

/**
 * Margem de cada variante com o preço DIGITADO (atualiza enquanto digita). Contas em centavos
 * inteiros, para não ter erro de arredondamento.
 */
function painelMargem(entradaPreco) {
    const corpo = el('div');
    const atualizarPainel = () => {
        const preco = centavos(entradaPreco.value);
        if (produto.variantes.length === 0) {
            substituir(corpo, vazio('Cadastre peças e variantes para ver o custo e a margem.'));
            return;
        }
        substituir(corpo, el('div', {class: 'list-group list-group-flush'}, produto.variantes.map(v => {
            const custo = centavos(v.custo.total);
            const margem = preco === null ? null : preco - custo;
            const pct = preco ? (margem / preco) * 100 : null;
            return el('div', {class: 'list-group-item px-0'},
                el('div', {class: 'd-flex justify-content-between'},
                    el('strong', {texto: v.nome}),
                    v.custo.completo ? null : badge('custo incompleto', 'yellow')),
                el('div', {class: 'd-flex justify-content-between af-margem'},
                    el('span', {class: 'af-subtitulo', texto: 'Custo'}), el('span', {texto: reais(v.custo.total)})),
                el('div', {class: 'd-flex justify-content-between af-margem'},
                    el('span', {class: 'af-subtitulo', texto: 'Margem'}),
                    el('span', {class: margem !== null && margem < 0 ? 'text-danger fw-semibold' : 'fw-semibold',
                        texto: margem === null ? '—' : `${reais(margem / 100)} (${percentual(pct.toFixed(2))})`})),
                el('div', {class: 'd-flex justify-content-between af-margem'},
                    el('span', {class: 'af-subtitulo', texto: 'Preço sugerido'}),
                    el('span', {texto: reais(v.custo.precoSugerido)})));
        })));
    };
    entradaPreco.addEventListener('input', atualizarPainel);
    atualizarPainel();
    return el('div', {class: 'card card-sm bg-light'}, el('div', {class: 'card-body'},
        el('div', {class: 'fw-semibold mb-1', texto: 'Custo e margem com este preço'}), corpo));
}

// ===================== Peças =====================

function abaPecas() {
    const areaForm = el('div', {class: 'mt-3'});
    const linhas = produto.pecas.map(p => el('tr', {},
        el('td', {}, el('strong', {texto: p.nome}), p.cabeNaImpressora ? null : el('span', {}, ' ', badge('não cabe na impressora', 'red'))),
        el('td', {class: 'af-tabular', texto: `× ${p.quantidade}`}),
        el('td', {class: 'af-tabular', texto: duracao(p.tempoImpressaoMin)}),
        el('td', {class: 'af-tabular', texto: gramas(p.gramas)}),
        el('td', {class: 'af-tabular d-none d-md-table-cell',
            texto: `${numero(p.larguraMm)} × ${numero(p.profundidadeMm)} × ${numero(p.alturaMm)} mm`}),
        el('td', {class: 'text-end text-nowrap'},
            el('button', {class: 'btn btn-sm btn-outline-secondary me-1', type: 'button', texto: 'Editar',
                onclick: () => substituir(areaForm, formularioPeca(p, areaForm))}),
            botaoAcao('Remover', 'btn-sm btn-outline-danger', async () =>
                atualizar(await api.delete(`/api/admin/produtos/${produto.id}/pecas/${p.id}`), 'Peça removida.'),
            `Remover a peça "${p.nome}"? As variantes perdem o filamento dela.`))));

    return el('div', {},
        el('p', {class: 'af-subtitulo'}, 'Tempo, gramas e medidas de UMA unidade da peça. Tempo total de impressão do produto: ',
            el('strong', {texto: duracao(produto.tempoImpressaoMin)}), '.'),
        produto.pecas.length === 0 ? vazio('Nenhuma peça cadastrada.') : el('div', {class: 'table-responsive'},
            el('table', {class: 'table table-vcenter'},
                el('thead', {}, el('tr', {}, el('th', {texto: 'Peça'}), el('th', {texto: 'Qtd.'}), el('th', {texto: 'Tempo'}),
                    el('th', {texto: 'Gramas'}), el('th', {class: 'd-none d-md-table-cell', texto: 'Medidas (L × P × A)'}), el('th'))),
                el('tbody', {}, linhas))),
        el('button', {class: 'btn btn-outline-primary', type: 'button', texto: 'Adicionar peça',
            onclick: () => substituir(areaForm, formularioPeca(null, areaForm))}),
        areaForm);
}

function formularioPeca(peca, area) {
    const form = el('form', {class: 'card card-body'},
        el('h4', {texto: peca ? `Editar ${peca.nome}` : 'Nova peça'}),
        el('div', {class: 'row'},
            el('div', {class: 'col-md-6'}, campo('Nome', entrada('nome', {required: true, maxlength: 120, value: peca?.nome}))),
            el('div', {class: 'col-6 col-md-3'}, campo('Qtd. por produto', entradaInteira('quantidade', {required: true, min: 1,
                value: peca?.quantidade ?? 1}))),
            el('div', {class: 'col-6 col-md-3'}, campo('Tempo (min)', entradaInteira('tempoImpressaoMin', {required: true, min: 0,
                value: peca?.tempoImpressaoMin}))),
            el('div', {class: 'col-6 col-md-3'}, campo('Gramas', entradaDecimal('gramas', {required: true, min: 0, value: peca?.gramas}))),
            el('div', {class: 'col-6 col-md-3'}, campo('Largura (mm)', entradaDecimal('larguraMm', {required: true, min: 0.01,
                value: peca?.larguraMm}))),
            el('div', {class: 'col-6 col-md-3'}, campo('Profundidade (mm)', entradaDecimal('profundidadeMm', {required: true, min: 0.01,
                value: peca?.profundidadeMm}))),
            el('div', {class: 'col-6 col-md-3'}, campo('Altura (mm)', entradaDecimal('alturaMm', {required: true, min: 0.01,
                value: peca?.alturaMm})))),
        botoesFormulario(peca ? 'Salvar peça' : 'Adicionar peça', area));

    aoEnviar(form, async () => {
        const corpo = {
            nome: texto(form, 'nome'),
            quantidade: numeroDe(form, 'quantidade'),
            tempoImpressaoMin: numeroDe(form, 'tempoImpressaoMin'),
            gramas: numeroDe(form, 'gramas'),
            larguraMm: numeroDe(form, 'larguraMm'),
            profundidadeMm: numeroDe(form, 'profundidadeMm'),
            alturaMm: numeroDe(form, 'alturaMm'),
        };
        const base = `/api/admin/produtos/${produto.id}/pecas`;
        atualizar(peca ? await api.put(`${base}/${peca.id}`, corpo) : await api.post(base, corpo),
            peca ? 'Peça salva.' : 'Peça adicionada.');
    });
    return form;
}

// ===================== Variantes =====================

function abaVariantes() {
    const areaForm = el('div', {class: 'mt-3'});
    const limite = produto.variantes.length >= 3;
    const semFilamentos = produto.pecas.length > 0 && filamentos.length === 0;

    const cartoes = produto.variantes.map(v => el('div', {class: 'col-md-6 col-xl-4'},
        el('div', {class: 'card card-sm h-100'}, el('div', {class: 'card-body'},
            el('div', {class: 'd-flex justify-content-between align-items-start gap-2'},
                el('div', {}, el('strong', {texto: v.nome}), el('div', {class: 'af-subtitulo', texto: `SKU ${v.sku}`})),
                produto.disponibilidade === 'EM_ESTOQUE' ? badge(`${v.estoque} pronta(s)`, v.estoque > 0 ? 'green' : 'secondary') : null),
            el('ul', {class: 'list-unstyled my-2 af-subtitulo'},
                produto.pecas.map(p => {
                    const f = v.filamentos.find(x => x.pecaId === p.id);
                    return el('li', {}, `${p.nome}: `, f ? el('span', {class: 'text-body', texto: f.filamento})
                        : el('span', {class: 'text-danger', texto: 'sem filamento'}));
                })),
            el('div', {class: 'd-flex justify-content-between af-margem'},
                el('span', {class: 'af-subtitulo', texto: 'Custo'}), el('strong', {texto: reais(v.custo.total)})),
            el('div', {class: 'mt-2 d-flex gap-1'},
                el('button', {class: 'btn btn-sm btn-outline-secondary', type: 'button', texto: 'Editar',
                    onclick: () => substituir(areaForm, formularioVariante(v, areaForm))}),
                botaoAcao('Excluir', 'btn-sm btn-outline-danger', async () =>
                    atualizar(await api.delete(`/api/admin/produtos/${produto.id}/variantes/${v.id}`), 'Variante excluída.'),
                `Excluir a variante "${v.nome}"?`))))));

    return el('div', {},
        el('p', {class: 'af-subtitulo', texto: 'De 1 a 3 variantes de cor. Sem AMS: cada peça é impressa em uma única cor.'}),
        semFilamentos ? alerta('warning', 'Cadastre os filamentos antes de criar variantes. ',
            el('a', {href: 'filamentos.html', texto: 'Ir para Filamentos'})) : null,
        produto.variantes.length === 0 ? vazio('Nenhuma variante cadastrada. É preciso ao menos uma para publicar.')
            : el('div', {class: 'row row-cards mb-3'}, cartoes),
        el('button', {class: 'btn btn-outline-primary', type: 'button', texto: limite ? 'Limite de 3 variantes' : 'Adicionar variante',
            disabled: limite || semFilamentos, onclick: () => substituir(areaForm, formularioVariante(null, areaForm))}),
        areaForm);
}

function formularioVariante(variante, area) {
    const opcoes = [['', 'Escolha o filamento'], ...filamentos.map(f => [String(f.id), `${f.nome} (${gramas(f.estoqueGramas)})`])];
    const seletores = produto.pecas.map(p => {
        const seletor = selecao(`peca-${p.id}`, opcoes, {required: true});
        const atual = variante?.filamentos.find(x => x.pecaId === p.id);
        seletor.value = atual ? String(atual.filamentoId) : '';
        return [p, seletor];
    });

    const form = el('form', {class: 'card card-body'},
        el('h4', {texto: variante ? `Editar ${variante.nome}` : 'Nova variante'}),
        el('div', {class: 'row'},
            el('div', {class: 'col-md-6'}, campo('Nome da variante', entrada('nome', {required: true, maxlength: 120,
                placeholder: 'Ex.: Branco e marrom', value: variante?.nome}))),
            el('div', {class: 'col-md-6'}, campo('SKU', entrada('sku', {required: true, maxlength: 60,
                pattern: '[A-Za-z0-9_\\-]+', placeholder: 'Ex.: VASO-BM', value: variante?.sku}),
            'Letras, números, hífen e sublinhado. Único na loja.'))),
        seletores.length ? el('h5', {texto: 'Filamento de cada peça'}) : null,
        el('div', {class: 'row'}, seletores.map(([p, seletor]) =>
            el('div', {class: 'col-md-6'}, campo(`${p.nome} (${gramas(p.gramas)} × ${p.quantidade})`, seletor)))),
        botoesFormulario(variante ? 'Salvar variante' : 'Adicionar variante', area));

    aoEnviar(form, async () => {
        const corpo = {
            nome: texto(form, 'nome'),
            sku: texto(form, 'sku'),
            filamentos: seletores.map(([p, seletor]) => ({pecaId: p.id, filamentoId: Number(seletor.value)})),
        };
        const base = `/api/admin/produtos/${produto.id}/variantes`;
        atualizar(variante ? await api.put(`${base}/${variante.id}`, corpo) : await api.post(base, corpo),
            variante ? 'Variante salva.' : 'Variante adicionada.');
    });
    return form;
}

// ===================== Custo =====================

function abaCusto() {
    const preco = entradaDecimal('simularPreco', {min: 0.01, value: produto.precoVenda});
    const areaForm = el('div', {class: 'mt-3'});

    const linhasComponentes = produto.componentes.map(c => el('tr', {},
        el('td', {texto: c.nome}),
        el('td', {class: 'af-tabular', texto: numero(c.quantidade)}),
        el('td', {class: 'af-tabular', texto: reais(c.custoUnitario)}),
        el('td', {class: 'af-tabular', texto: reais(c.custoTotal)}),
        el('td', {class: 'text-end text-nowrap'},
            el('button', {class: 'btn btn-sm btn-outline-secondary me-1', type: 'button', texto: 'Editar',
                onclick: () => substituir(areaForm, formularioComponente(c, areaForm))}),
            botaoAcao('Remover', 'btn-sm btn-outline-danger', async () =>
                atualizar(await api.delete(`/api/admin/produtos/${produto.id}/componentes/${c.id}`), 'Componente removido.'),
            `Remover "${c.nome}"?`))));

    return el('div', {},
        el('div', {class: 'row g-3'},
            el('div', {class: 'col-lg-8'}, tabelaCusto()),
            el('div', {class: 'col-lg-4'},
                campo('Simular preço de venda (R$)', preco, 'Só simula; para mudar o preço, use a aba Dados.'),
                painelMargem(preco))),
        el('h4', {class: 'mt-4', texto: 'Componentes comprados prontos'}),
        produto.componentes.length === 0 ? vazio('Nenhum componente (ímãs, lâmpadas, argolas…).') :
            el('div', {class: 'table-responsive'}, el('table', {class: 'table table-vcenter'},
                el('thead', {}, el('tr', {}, el('th', {texto: 'Componente'}), el('th', {texto: 'Qtd.'}),
                    el('th', {texto: 'Unitário'}), el('th', {texto: 'Total'}), el('th'))),
                el('tbody', {}, linhasComponentes))),
        el('button', {class: 'btn btn-outline-primary', type: 'button', texto: 'Adicionar componente',
            onclick: () => substituir(areaForm, formularioComponente(null, areaForm))}),
        areaForm);
}

function tabelaCusto() {
    if (produto.variantes.length === 0) {
        return vazio('O custo é calculado por variante. Cadastre peças e variantes primeiro.');
    }
    const itens = [['energia', 'Energia'], ['material', 'Material'], ['horaMaquina', 'Hora-máquina'],
        ['maoDeObra', 'Mão de obra'], ['embalagem', 'Embalagem'], ['componentes', 'Componentes'], ['falhas', 'Falhas']];
    return el('div', {class: 'table-responsive'}, el('table', {class: 'table table-sm'},
        el('thead', {}, el('tr', {}, el('th'), produto.variantes.map(v => el('th', {class: 'text-end', texto: v.nome})))),
        el('tbody', {},
            itens.map(([chave, rotulo]) => el('tr', {}, el('td', {texto: rotulo}),
                produto.variantes.map(v => el('td', {class: 'text-end af-tabular', texto: reais(v.custo[chave])})))),
            el('tr', {class: 'fw-bold'}, el('td', {texto: 'Custo total'}),
                produto.variantes.map(v => el('td', {class: 'text-end af-tabular'}, reais(v.custo.total),
                    v.custo.completo ? null : el('div', {}, badge('incompleto', 'yellow'))))),
            el('tr', {}, el('td', {texto: 'Preço sugerido'}),
                produto.variantes.map(v => el('td', {class: 'text-end af-tabular', texto: reais(v.custo.precoSugerido)}))),
            el('tr', {}, el('td', {texto: `Margem com ${reais(produto.precoVenda)}`}),
                produto.variantes.map(v => el('td', {class: 'text-end af-tabular' + (v.margem.valor < 0 ? ' text-danger' : ''),
                    texto: `${reais(v.margem.valor)} (${percentual(v.margem.percentual)})`}))))));
}

function formularioComponente(componente, area) {
    const form = el('form', {class: 'card card-body'},
        el('h4', {texto: componente ? `Editar ${componente.nome}` : 'Novo componente'}),
        el('div', {class: 'row'},
            el('div', {class: 'col-md-6'}, campo('Nome', entrada('nome', {required: true, maxlength: 120,
                placeholder: 'Ex.: Ímã de neodímio 6 mm', value: componente?.nome}))),
            el('div', {class: 'col-6 col-md-3'}, campo('Quantidade', entradaDecimal('quantidade', {required: true, min: 0.01,
                value: componente?.quantidade ?? 1}))),
            el('div', {class: 'col-6 col-md-3'}, campo('Custo unitário (R$)', entradaDecimal('custoUnitario', {required: true,
                min: 0, value: componente?.custoUnitario})))),
        botoesFormulario(componente ? 'Salvar componente' : 'Adicionar componente', area));

    aoEnviar(form, async () => {
        const corpo = {nome: texto(form, 'nome'), quantidade: numeroDe(form, 'quantidade'), custoUnitario: numeroDe(form, 'custoUnitario')};
        const base = `/api/admin/produtos/${produto.id}/componentes`;
        atualizar(componente ? await api.put(`${base}/${componente.id}`, corpo) : await api.post(base, corpo),
            componente ? 'Componente salvo.' : 'Componente adicionado.');
    });
    return form;
}

// ===================== Canais de venda =====================

/**
 * Preço no Mercado Livre e na Shopee (o do site é o preço de venda, na aba Dados) e a margem real de cada
 * variante em cada canal: preço − comissão − taxa fixa − imposto − custo. Sem preço digitado, vale o
 * sugerido (o maior entre as variantes).
 */
function abaCanais() {
    const marketplaces = produto.precosCanal.filter(p => p.canal !== 'SITE');
    // Nomes iguais aos da API (precos[0].preco...), para os erros do servidor aparecerem no campo certo.
    const form = el('form', {},
        el('div', {class: 'row'}, marketplaces.map((p, i) => el('div', {class: 'col-sm-6 col-md-4'},
            campo(`Preço no ${p.nome} (R$)`, entradaDecimal(`precos[${i}].preco`, {min: 0.01,
                value: p.digitado ? p.preco : '', placeholder: p.preco === null ? '' : `sugerido: ${numero(p.preco)}`}),
            `Comissão ${percentual(p.comissaoPercentual)} + ${reais(p.taxaFixa)} por unidade. Vazio = preço sugerido.`)))),
        el('button', {class: 'btn btn-primary', type: 'submit', texto: 'Salvar preços dos canais'}));

    aoEnviar(form, async () => {
        const precos = marketplaces.map((p, i) => ({canal: p.canal, preco: numeroDe(form, `precos[${i}].preco`)}));
        atualizar(await api.put(`/api/admin/produtos/${produto.id}/precos-canal`, {precos}), 'Preços dos canais salvos.');
    });

    return el('div', {},
        el('p', {class: 'af-subtitulo'}, 'O preço do site é o preço de venda (aba Dados). Comissão e taxa de cada canal ficam em ',
            el('a', {href: 'configuracoes.html', texto: 'Configurações'}), '.'),
        form,
        produto.variantes.length === 0 ? el('div', {class: 'mt-3'}, vazio('Cadastre peças e variantes para ver a margem real.'))
            : produto.variantes.map(tabelaCanais));
}

function tabelaCanais(variante) {
    const linhas = [
        ['Preço', c => el('span', {}, reais(c.preco), c.precoDigitado ? null : el('span', {}, ' ', badge('sugerido', 'azure')))],
        ['Comissão', c => `− ${reais(c.comissao)}`],
        ['Taxa fixa', c => `− ${reais(c.taxaFixa)}`],
        ['Imposto', c => `− ${reais(c.imposto)}`],
        ['Recebido', c => reais(c.recebido)],
        ['Custo', () => `− ${reais(variante.custo.total)}`],
    ];
    return el('div', {class: 'mt-4'},
        el('h4', {}, variante.nome, ' ', el('span', {class: 'af-subtitulo', texto: `SKU ${variante.sku}`}),
            variante.custo.completo ? null : el('span', {}, ' ', badge('custo incompleto', 'yellow'))),
        el('div', {class: 'table-responsive'}, el('table', {class: 'table table-sm'},
            el('thead', {}, el('tr', {}, el('th'), variante.canais.map(c => el('th', {class: 'text-end', texto: c.nome})))),
            el('tbody', {},
                linhas.map(([rotulo, valor]) => el('tr', {}, el('td', {texto: rotulo}),
                    variante.canais.map(c => el('td', {class: 'text-end af-tabular'}, valor(c))))),
                el('tr', {class: 'fw-bold'}, el('td', {texto: 'Margem real'}),
                    variante.canais.map(c => el('td', {class: 'text-end af-tabular' + (c.margem.valor < 0 ? ' text-danger' : ''),
                        texto: `${reais(c.margem.valor)} (${percentual(c.margem.percentual)})`}))),
                el('tr', {}, el('td', {texto: 'Preço sugerido'}),
                    variante.canais.map(c => el('td', {class: 'text-end af-tabular', texto: reais(c.precoSugerido)})))))));
}

// ===================== Imagens =====================

function abaImagens() {
    const imagens = [...produto.imagens].sort((a, b) => a.ordem - b.ordem);
    const base = `/api/admin/produtos/${produto.id}/imagens`;

    const mover = async (indice, deslocamento) => {
        const ids = imagens.map(i => i.id);
        [ids[indice], ids[indice + deslocamento]] = [ids[indice + deslocamento], ids[indice]];
        atualizar(await api.put(`${base}/ordem`, {imagemIds: ids}), 'Ordem salva.');
    };

    const grade = el('div', {class: 'af-imagem-grade mb-3'}, imagens.map((img, i) => {
        const url = urlSegura(img.url);
        return el('div', {class: 'card card-sm'},
            url ? el('img', {src: url, alt: `Imagem ${i + 1} de ${produto.nome}`, loading: 'lazy'}) : null,
            el('div', {class: 'card-body p-2'},
                el('div', {class: 'mb-1'}, img.principal ? badge('Principal', 'green') : badge(`Posição ${i + 1}`)),
                el('div', {class: 'd-flex flex-wrap gap-1'},
                    img.principal ? null : botaoAcao('Principal', 'btn-sm btn-outline-primary', async () =>
                        atualizar(await api.put(`${base}/${img.id}/principal`), 'Imagem principal definida.')),
                    i > 0 ? botaoAcao('◀', 'btn-sm btn-outline-secondary', () => mover(i, -1)) : null,
                    i < imagens.length - 1 ? botaoAcao('▶', 'btn-sm btn-outline-secondary', () => mover(i, 1)) : null,
                    botaoAcao('Remover', 'btn-sm btn-outline-danger', async () =>
                        atualizar(await api.delete(`${base}/${img.id}`), 'Imagem removida.'), 'Remover esta imagem?'))));
    }));

    const arquivo = el('input', {class: 'form-control', type: 'file', name: 'arquivo', accept: TIPOS_IMAGEM.join(','), required: true});
    const form = el('form', {class: 'card card-body'},
        campo('Enviar imagem', arquivo, 'JPEG, PNG ou WEBP, até 5 MB. A primeira imagem vira a principal.'),
        el('div', {}, el('button', {class: 'btn btn-primary', type: 'submit', texto: 'Enviar'})));

    aoEnviar(form, async () => {
        const escolhido = arquivo.files[0];
        // Conferência rápida no navegador; o servidor confere de novo pelo conteúdo do arquivo.
        if (!TIPOS_IMAGEM.includes(escolhido.type)) {
            throw new Error('Formato não suportado. Envie JPEG, PNG ou WEBP.');
        }
        if (escolhido.size > TAMANHO_MAXIMO_IMAGEM) {
            throw new Error('A imagem deve ter no máximo 5 MB.');
        }
        const dados = new FormData();
        dados.append('arquivo', escolhido);
        atualizar(await api.enviarArquivo(base, dados), 'Imagem enviada.');
    });

    return el('div', {},
        imagens.length === 0 ? vazio('Nenhuma imagem ainda.') : grade,
        imagens.length >= 10 ? alerta('info', 'Limite de 10 imagens atingido.') : form);
}

// ===================== Origem do modelo =====================

function abaOrigem() {
    const origem = selecao('origemModelo', Object.entries(ORIGEM_MODELO));
    origem.value = produto.origemModelo;
    const form = el('form', {},
        alerta('info', 'Informações internas: não aparecem na vitrine. Atenção às licenças livres: muitas (ex.: Creative Commons NC) ',
            'proíbem venda, e outras (ex.: BY) exigem crédito ao autor.'),
        el('div', {class: 'row'},
            el('div', {class: 'col-md-6'}, campo('Origem', origem)),
            el('div', {class: 'col-md-6'}, campo('Tipo de licença', entrada('tipoLicenca', {maxlength: 120,
                placeholder: 'Ex.: CC BY 4.0, licença comercial', value: produto.tipoLicenca}))),
            el('div', {class: 'col-md-6'}, campo('Link do modelo', entrada('linkModelo', {type: 'url', maxlength: 2048,
                pattern: 'https?://.+', placeholder: 'https://…', value: produto.linkModelo}))),
            el('div', {class: 'col-md-6'}, campo('Crédito do autor', entrada('creditoAutor', {maxlength: 200,
                value: produto.creditoAutor})))),
        el('button', {class: 'btn btn-primary', type: 'submit', texto: 'Salvar origem'}));

    aoEnviar(form, async () => {
        atualizar(await api.put(`/api/admin/produtos/${produto.id}`, corpoProduto({
            origemModelo: form.elements.origemModelo.value,
            tipoLicenca: texto(form, 'tipoLicenca'),
            linkModelo: texto(form, 'linkModelo'),
            creditoAutor: texto(form, 'creditoAutor'),
        })), 'Origem salva.');
    });

    const link = urlSegura(produto.linkModelo);
    return el('div', {}, form,
        link ? el('p', {class: 'mt-3'}, el('a', {href: link, target: '_blank', rel: 'noopener noreferrer', texto: 'Abrir link do modelo'})) : null);
}

// ===================== Apoio =====================

function botoesFormulario(rotulo, area) {
    return el('div', {class: 'd-flex gap-2'},
        el('button', {class: 'btn btn-primary', type: 'submit', texto: rotulo}),
        el('button', {class: 'btn btn-outline-secondary', type: 'button', texto: 'Cancelar', onclick: () => substituir(area)}));
}

iniciar().catch(() => {});
