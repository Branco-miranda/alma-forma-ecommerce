/**
 * Privacidade (LGPD): atender o pedido de um cliente para apagar os dados dele. Busca pelo e-mail o que a
 * loja guarda e, se nada estiver em andamento, anonimiza.
 */
import {api, query} from '../api.js';
import {montarLayout} from '../layout.js';
import {el, substituir, carregando, caixaErro, alerta, cartao, badge, reais, dataHora, vazio} from '../dom.js';
import {campo, entrada, aoEnviar, texto, botaoAcao} from '../formulario.js';

let tela;
let resultado;

async function iniciar() {
    tela = await montarLayout('privacidade', 'Privacidade');
    tela.titulo('Privacidade', 'Pedidos de clientes para apagar os dados (LGPD)');
    resultado = el('div');

    const form = el('form', {class: 'row g-2 align-items-end'},
        el('div', {class: 'col-sm-8'}, campo('E-mail do cliente', entrada('email', {type: 'email', required: true,
            maxlength: 254}), null, '')),
        el('div', {class: 'col-sm-4'}, el('button', {class: 'btn btn-primary w-100', type: 'submit', texto: 'Buscar'})));
    aoEnviar(form, async () => buscar(texto(form, 'email')));

    substituir(tela.conteudo, el('div', {class: 'row row-cards'},
        el('div', {class: 'col-lg-8'},
            cartao('Buscar dados de um cliente', el('div', {},
                el('p', {class: 'af-subtitulo', texto: 'Confirme que o pedido veio do próprio cliente (do mesmo e-mail '
                    + 'dos pedidos) antes de anonimizar. Pedidos e encomendas continuam no sistema, sem nome, '
                    + 'e-mail, WhatsApp, endereço e textos livres; as imagens enviadas por ele são apagadas.'}),
                form)),
            resultado)));
}

async function buscar(email) {
    substituir(resultado, carregando());
    try {
        mostrar(await api.get('/api/admin/privacidade' + query({email})));
    } catch (erro) {
        if (!erro.redirecionou) {
            substituir(resultado, caixaErro(erro, () => buscar(email)));
        }
    }
}

function mostrar(dados) {
    const nada = !dados.pedidos.length && !dados.encomendas.length && !dados.conversas;
    if (nada) {
        substituir(resultado, cartao(null, vazio('Nenhum dado encontrado para este e-mail (ou já foi anonimizado).'), null, 'mt-3'));
        return;
    }
    const acao = dados.podeAnonimizar
        ? botaoAcao('Anonimizar os dados deste cliente', 'btn-danger', async () => {
            const r = await api.post('/api/admin/privacidade/anonimizar', {email: dados.email});
            substituir(resultado, alerta('success', `Feito: ${r.pedidos} pedido(s) e ${r.encomendas} encomenda(s) `
                + `anonimizados, ${r.imagens} imagem(ns) e ${r.conversas} conversa(s) apagadas.`));
        }, 'Anonimizar os dados deste cliente? Isso não pode ser desfeito.')
        : alerta('warning', 'Há pedido ou encomenda em andamento. Conclua ou cancele antes de anonimizar: a entrega '
            + 'precisa do nome e do endereço.');

    substituir(resultado, cartao(`Dados ligados a ${dados.email}`, el('div', {},
        tabela('Pedidos', dados.pedidos, 'pedido.html'),
        tabela('Encomendas', dados.encomendas, 'encomenda.html'),
        el('p', {texto: `Imagens de referência: ${dados.imagens}. Conversas do chat com este e-mail escrito: ${dados.conversas}.`}),
        acao), null, 'mt-3'));
}

function tabela(titulo, itens, pagina) {
    if (!itens.length) {
        return el('p', {class: 'af-subtitulo', texto: `${titulo}: nenhum.`});
    }
    return el('div', {class: 'mb-3'},
        el('h4', {texto: titulo}),
        el('div', {class: 'table-responsive'}, el('table', {class: 'table table-vcenter'},
            el('thead', {}, el('tr', {}, el('th', {texto: 'Nº'}), el('th', {texto: 'Situação'}),
                el('th', {texto: 'Data'}), el('th', {texto: 'Valor'}))),
            el('tbody', {}, itens.map(item => el('tr', {},
                el('td', {}, el('a', {href: `${pagina}?id=${item.id}`, texto: `#${item.id}`})),
                el('td', {}, badge(item.status.replaceAll('_', ' ').toLowerCase(), item.emAndamento ? 'warning' : 'secondary')),
                el('td', {texto: dataHora(item.criadoEm)}),
                el('td', {texto: reais(item.valor)})))))));
}

iniciar().catch(() => {});
