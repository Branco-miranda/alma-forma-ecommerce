/**
 * Partes comuns de todas as páginas da vitrine: faixa de avisos, cabeçalho (marca, busca, menu,
 * carrinho) e rodapé (FAQ, cuidados com o PLA, políticas). Montadas por JavaScript para não
 * repetir HTML em cada página. Os TEXTOS são provisórios: revise antes de abrir a loja.
 */
import {dadosDaLoja} from './api.js';
import {el} from './dom.js';
import {totalDeItens, aoAlterar} from './carrinho.js';
import {montarChat} from './chat.js';

const MENU = [
    ['inicio', 'Início', '/'],
    ['produtos', 'Produtos', '/produtos.html'],
    ['encomenda', 'Encomenda personalizada', '/encomenda.html'],
    ['acompanhar', 'Acompanhar encomenda', '/acompanhar.html'],
];

const AVISOS = [
    'Pronta entrega ou sob encomenda',
    'Peças impressas em 3D, uma a uma',
    'Acabamento conferido antes do envio',
];

const PERGUNTAS = [
    ['As linhas finas na peça são normais?',
        'Sim. Na impressão 3D a peça é construída camada por camada, e linhas sutis fazem parte do acabamento. Elas não afetam a resistência.'],
    ['A peça pode ficar no sol ou perto de calor?',
        'Evite. O PLA amolece a partir de cerca de 55 °C: não deixe a peça dentro do carro, no sol forte por muito tempo, perto de fogão ou na lava-louças.'],
    ['Posso pintar a peça?',
        'Pode. Uma lixa fina e um primer para plástico ajudam a tinta a aderir.'],
    ['Como limpar?',
        'Com pano úmido e sabão neutro. Não use água quente nem produtos abrasivos.'],
    ['As peças coloridas são pintadas?',
        'Não. Cada parte é impressa na sua própria cor e as partes são encaixadas.'],
];

/**
 * Monta faixa, cabeçalho e rodapé ao redor do <main id="conteudo">, mais a janela de chat de atendimento,
 * e devolve o nome da loja.
 */
export async function montarLayout(paginaAtiva) {
    const main = document.getElementById('conteudo');
    const loja = await dadosDaLoja();

    main.before(
        el('a', {class: 'pular-conteudo', href: '#conteudo', texto: 'Pular para o conteúdo'}),
        faixaAvisos(),
        cabecalho(loja.nome, paginaAtiva));
    main.after(rodape(loja));
    montarChat();
    return loja.nome;
}

function faixaAvisos() {
    return el('aside', {class: 'faixa-avisos', 'aria-label': 'Avisos da loja'},
        el('ul', {}, AVISOS.map(texto => el('li', {texto}))));
}

function cabecalho(nomeLoja, paginaAtiva) {
    const contador = el('span', {class: 'contador-carrinho', 'aria-live': 'polite'});
    const atualizarContador = () => {
        const total = totalDeItens();
        contador.textContent = total > 0 ? ` (${total})` : '';
        linkCarrinho.setAttribute('aria-label', total > 0 ? `Carrinho, ${total} item(ns)` : 'Carrinho vazio');
    };
    const linkCarrinho = el('a', {class: 'link-carrinho', href: '/carrinho.html',
        'aria-current': paginaAtiva === 'carrinho' ? 'page' : null}, 'Carrinho', contador);
    aoAlterar(atualizarContador);
    atualizarContador();

    const termo = paginaAtiva === 'produtos' ? (new URLSearchParams(location.search).get('busca') || '') : '';
    return el('header', {class: 'cabecalho'},
        el('div', {class: 'conteiner'},
            el('a', {class: 'marca', href: '/'},
                el('span', {class: 'marca-nome', texto: nomeLoja}),
                el('span', {class: 'marca-slogan', texto: 'Peças impressas em 3D'})),
            el('form', {class: 'busca', role: 'search', action: '/produtos.html', method: 'get'},
                el('label', {class: 'visualmente-oculto', for: 'busca-topo', texto: 'Buscar produtos'}),
                el('input', {id: 'busca-topo', type: 'search', name: 'busca', placeholder: 'Buscar produtos',
                    maxlength: 100, value: termo})),
            el('nav', {class: 'menu', 'aria-label': 'Principal'},
                el('ul', {}, MENU.map(([chave, rotulo, href]) => el('li', {},
                    el('a', {href, 'aria-current': chave === paginaAtiva ? 'page' : null, texto: rotulo}))))),
            linkCarrinho));
}

/** Link do WhatsApp (wa.me) a partir dos números cadastrados no painel; sem o 55, acrescenta. */
export function linkWhatsapp(numero) {
    if (!numero) {
        return null;
    }
    const digitos = String(numero).replace(/\D/g, '');
    return 'https://wa.me/' + (digitos.length <= 11 ? '55' + digitos : digitos);
}

const PAGINAS_LEGAIS = [
    ['/privacidade.html', 'Política de privacidade'],
    ['/termos.html', 'Termos de uso'],
    ['/trocas.html', 'Trocas e devoluções'],
    ['/encomendas-e-prazos.html', 'Encomendas e prazos'],
];

/** Razão social, CNPJ, endereço e contato (Configurações do painel), exigidos em loja virtual. */
function dadosDaEmpresa(loja) {
    const partes = [
        loja.razaoSocial,
        loja.cnpj && `CNPJ ${loja.cnpj}`,
        loja.endereco,
    ].filter(Boolean);
    const contatos = [
        loja.email && el('a', {href: `mailto:${loja.email}`, texto: loja.email}),
        loja.whatsapp && el('a', {href: linkWhatsapp(loja.whatsapp), rel: 'noopener', texto: 'WhatsApp'}),
    ].filter(Boolean);
    if (!partes.length && !contatos.length) {
        return null;
    }
    return el('p', {class: 'rodape-empresa'},
        partes.join(' · '),
        contatos.length && partes.length ? ' · ' : '',
        contatos.flatMap((contato, i) => i ? [' · ', contato] : [contato]));
}

function rodape(loja) {
    const nomeLoja = loja.nome;
    return el('footer', {class: 'rodape'},
        el('div', {class: 'conteiner'},
            el('div', {class: 'rodape-grade'},
                el('section', {'aria-labelledby': 'rodape-sobre'},
                    el('h2', {id: 'rodape-sobre', texto: nomeLoja}),
                    el('p', {class: 'suave', texto: 'Peças decorativas e utilitárias impressas em 3D, feitas uma a uma.'}),
                    el('p', {}, el('a', {href: '/encomenda.html', texto: 'Quer algo sob medida? Peça uma encomenda.'})),
                    el('p', {}, el('a', {href: '/pedido.html', texto: 'Acompanhar um pedido'}))),
                el('section', {'aria-labelledby': 'rodape-faq'},
                    el('h2', {id: 'rodape-faq', texto: 'Perguntas frequentes'}),
                    PERGUNTAS.map(([pergunta, resposta]) => el('details', {},
                        el('summary', {texto: pergunta}), el('p', {texto: resposta})))),
                el('section', {'aria-labelledby': 'rodape-envio'},
                    el('h2', {id: 'rodape-envio', texto: 'Envio e cuidados'}),
                    el('p', {class: 'suave', texto: 'As peças são embaladas com proteção. Como o PLA é sensível ao calor, evitamos deixá-las expostas ao sol no transporte.'}),
                    el('p', {class: 'suave', texto: 'Prazos, frete e trocas aparecem no fechamento do pedido.'}),
                    el('ul', {class: 'rodape-links', 'aria-label': 'Informações legais'},
                        PAGINAS_LEGAIS.map(([href, texto]) => el('li', {}, el('a', {href, texto})))))),
            dadosDaEmpresa(loja),
            el('p', {class: 'rodape-final', texto: `© ${new Date().getFullYear()} ${nomeLoja}`})));
}
