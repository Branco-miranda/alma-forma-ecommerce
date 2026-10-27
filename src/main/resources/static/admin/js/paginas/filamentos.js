/** Filamentos: estoque em gramas, mínimo (aviso de compra) e preço por kg (custo do material). */
import {api} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, carregando, caixaErro, vazio, reais, gramas, badge, avisar, cartao} from '../dom.js';
import {campo, entrada, entradaDecimal, aoEnviar, texto, numeroDe, botaoAcao, limparErros} from '../formulario.js';

let tela;
let areaLista;
let areaFormulario;

async function iniciar() {
    tela = await montarLayout('filamentos', 'Filamentos');
    tela.titulo('Filamentos', 'Estoque de material e preço por kg');
    tela.acoes.append(el('button', {class: 'btn btn-primary', type: 'button', texto: 'Novo filamento',
        onclick: () => abrirFormulario(null)}));

    areaFormulario = el('div', {class: 'mb-3'});
    areaLista = el('div');
    substituir(tela.conteudo, areaFormulario, areaLista);
    await carregarLista();
}

async function carregarLista() {
    substituir(areaLista, carregando());
    try {
        const filamentos = await api.get('/api/admin/filamentos');
        substituir(areaLista, cartao(null, filamentos.length === 0
            ? vazio('Nenhum filamento cadastrado. Cadastre os rolos que você tem para calcular custos e controlar o estoque.')
            : tabela(filamentos)));
    } catch (erro) {
        if (!erro.redirecionou) {
            substituir(areaLista, caixaErro(erro, carregarLista));
        }
    }
}

function tabela(filamentos) {
    const corpo = el('tbody');
    for (const f of filamentos) {
        corpo.append(el('tr', {},
            el('td', {}, el('strong', {texto: f.nome}), el('div', {class: 'af-subtitulo', texto: `${f.material} · ${f.cor}`})),
            el('td', {class: 'af-tabular', texto: reais(f.precoKg) + '/kg'}),
            el('td', {class: 'af-tabular'}, gramas(f.estoqueGramas), ' ',
                f.abaixoDoMinimo ? badge('abaixo do mínimo', 'red') : null),
            el('td', {class: 'af-tabular af-subtitulo', texto: gramas(f.estoqueMinimoGramas)}),
            el('td', {class: 'text-end text-nowrap'},
                el('button', {class: 'btn btn-sm btn-outline-secondary me-1', type: 'button', texto: 'Editar',
                    onclick: () => abrirFormulario(f)}),
                botaoAcao('Excluir', 'btn-sm btn-outline-danger', async () => {
                    await api.delete(`/api/admin/filamentos/${f.id}`);
                    avisar('Filamento excluído.');
                    await carregarLista();
                }, `Excluir o filamento "${f.nome}"?`))));
    }
    return el('div', {class: 'table-responsive'},
        el('table', {class: 'table table-vcenter card-table'},
            el('thead', {}, el('tr', {},
                el('th', {texto: 'Filamento'}), el('th', {texto: 'Preço'}), el('th', {texto: 'Estoque'}),
                el('th', {texto: 'Mínimo'}), el('th'))),
            corpo));
}

function abrirFormulario(filamento) {
    const form = el('form', {},
        el('div', {class: 'row'},
            el('div', {class: 'col-md-6'}, campo('Nome', entrada('nome', {required: true, maxlength: 120,
                placeholder: 'Ex.: PLA Branco', value: filamento?.nome}))),
            el('div', {class: 'col-6 col-md-3'}, campo('Material', entrada('material', {required: true, maxlength: 40,
                placeholder: 'PLA', value: filamento?.material ?? 'PLA'}))),
            el('div', {class: 'col-6 col-md-3'}, campo('Cor', entrada('cor', {required: true, maxlength: 60,
                value: filamento?.cor}))),
            el('div', {class: 'col-6 col-md-4'}, campo('Preço por kg (R$)', entradaDecimal('precoKg', {required: true,
                min: 0, value: filamento?.precoKg}))),
            el('div', {class: 'col-6 col-md-4'}, campo('Estoque (g)', entradaDecimal('estoqueGramas', {required: true,
                min: 0, value: filamento?.estoqueGramas}), 'Substitui o valor atual. Pese o rolo para corrigir.')),
            el('div', {class: 'col-6 col-md-4'}, campo('Estoque mínimo (g)', entradaDecimal('estoqueMinimoGramas', {
                min: 0, value: filamento?.estoqueMinimoGramas ?? 250}), 'Abaixo disso, o Início avisa.'))),
        el('div', {class: 'd-flex gap-2'},
            el('button', {class: 'btn btn-primary', type: 'submit', texto: filamento ? 'Salvar' : 'Cadastrar'}),
            el('button', {class: 'btn btn-outline-secondary', type: 'button', texto: 'Cancelar',
                onclick: () => substituir(areaFormulario)})));

    aoEnviar(form, async () => {
        const corpo = {
            nome: texto(form, 'nome'),
            material: texto(form, 'material'),
            cor: texto(form, 'cor'),
            precoKg: numeroDe(form, 'precoKg'),
            estoqueGramas: numeroDe(form, 'estoqueGramas'),
            estoqueMinimoGramas: numeroDe(form, 'estoqueMinimoGramas'),
        };
        if (filamento) {
            await api.put(`/api/admin/filamentos/${filamento.id}`, corpo);
        } else {
            await api.post('/api/admin/filamentos', corpo);
        }
        limparErros(form);
        substituir(areaFormulario);
        avisar(filamento ? 'Filamento salvo.' : 'Filamento cadastrado.');
        await carregarLista();
    });

    substituir(areaFormulario, cartao(filamento ? `Editar ${filamento.nome}` : 'Novo filamento', form));
    form.elements.nome.focus();
}

iniciar().catch(() => {});
