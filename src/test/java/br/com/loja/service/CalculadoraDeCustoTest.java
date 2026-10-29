package br.com.loja.service;

import br.com.loja.model.Canal;
import br.com.loja.model.CanalVenda;
import br.com.loja.model.Componente;
import br.com.loja.model.Configuracao;
import br.com.loja.model.CustoProducao;
import br.com.loja.model.Filamento;
import br.com.loja.model.MargemCanal;
import br.com.loja.model.Peca;
import br.com.loja.model.Produto;
import br.com.loja.model.Variante;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** Teste de unidade puro (sem Spring nem banco) do cálculo de custo com valores fixos. */
class CalculadoraDeCustoTest {

    private final CalculadoraDeCusto calculadora = new CalculadoraDeCusto();

    private Configuracao configuracao;
    private CanalVenda site;
    private Produto produto;
    private Peca pecaA;
    private Peca pecaB;
    private Filamento branco;
    private Filamento marrom;

    /**
     * Cenário:
     * - peça A: 2 unidades × 45 min × 10 g (PLA Branco, R$ 100/kg)
     * - peça B: 1 unidade  × 30 min × 20 g (PLA Marrom, R$ 120/kg)
     * - montagem 20 min, embalagem R$ 3,00, 4 ímãs × R$ 0,50
     * - 80 W, kWh R$ 0,90, hora-máquina R$ 2,00, mão de obra R$ 30,00/h,
     *   falhas 10%, imposto 6%, comissão do site 4% (sem taxa fixa), margem alvo 30%
     */
    @BeforeEach
    void montarCenario() {
        configuracao = new Configuracao();
        configuracao.setPotenciaMediaW(new BigDecimal("80"));
        configuracao.setPrecoKwh(new BigDecimal("0.90"));
        configuracao.setValorHoraMaquina(new BigDecimal("2.00"));
        configuracao.setValorHoraMaoDeObra(new BigDecimal("30.00"));
        configuracao.setPercentualFalhas(new BigDecimal("10"));
        configuracao.setPercentualImposto(new BigDecimal("6"));
        configuracao.setMargemAlvo(new BigDecimal("30"));
        site = new CanalVenda(Canal.SITE, new BigDecimal("4"), BigDecimal.ZERO);

        produto = new Produto("Produto de teste", "produto-de-teste");
        produto.setPrecoVenda(new BigDecimal("50.00"));
        produto.setTempoMontagemMin(20);
        produto.setCustoEmbalagem(new BigDecimal("3.00"));
        pecaA = new Peca(produto, "A", 2, 45, new BigDecimal("10"), BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN);
        pecaB = new Peca(produto, "B", 1, 30, new BigDecimal("20"), BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN);
        produto.adicionarPeca(pecaA);
        produto.adicionarPeca(pecaB);
        produto.adicionarComponente(new Componente(produto, "Ímã", new BigDecimal("4"), new BigDecimal("0.50")));

        branco = new Filamento("PLA Branco", "PLA", "Branco", new BigDecimal("100.00"), new BigDecimal("1000"));
        marrom = new Filamento("PLA Marrom", "PLA", "Marrom", new BigDecimal("120.00"), new BigDecimal("1000"));
    }

    @Test
    void calculaCadaItemDoCustoEOPrecoSugerido() {
        Variante variante = new Variante(produto, "Branco e marrom", "SKU-1");
        variante.definirFilamento(pecaA, branco);
        variante.definirFilamento(pecaB, marrom);

        CustoProducao custo = calculadora.calcular(produto, variante, configuracao, site);

        // Impressão: 2 × 45 + 30 = 120 min = 2 h
        assertThat(custo.energia()).isEqualByComparingTo("0.14");      // 2 h × 0,08 kW × 0,90 = 0,144
        assertThat(custo.material()).isEqualByComparingTo("4.40");     // 20 g × 0,10 + 20 g × 0,12
        assertThat(custo.horaMaquina()).isEqualByComparingTo("4.00");  // 2 h × 2,00
        assertThat(custo.maoDeObra()).isEqualByComparingTo("10.00");   // 20 min × 30,00/h
        assertThat(custo.embalagem()).isEqualByComparingTo("3.00");
        assertThat(custo.componentes()).isEqualByComparingTo("2.00");  // 4 × 0,50
        assertThat(custo.falhas()).isEqualByComparingTo("0.85");       // (0,14 + 4,40 + 4,00) × 10%
        assertThat(custo.total()).isEqualByComparingTo("24.39");
        assertThat(custo.precoSugerido()).isEqualByComparingTo("40.65"); // 24,39 / (1 - 0,30 - 0,06 - 0,04)
        assertThat(custo.completo()).isTrue();
    }

    @Test
    void pecaSemFilamentoDeixaCustoIncompleto() {
        Variante variante = new Variante(produto, "Só branco", "SKU-2");
        variante.definirFilamento(pecaA, branco);

        CustoProducao custo = calculadora.calcular(produto, variante, configuracao, site);

        assertThat(custo.completo()).isFalse();
        assertThat(custo.material()).isEqualByComparingTo("2.00"); // só a peça A entra
    }

    @Test
    void semPrecoSugeridoQuandoPercentuaisChegamA100() {
        configuracao.setMargemAlvo(new BigDecimal("90"));

        assertThat(CalculadoraDeCusto.precoSugerido(new BigDecimal("10.00"), site, configuracao)).isNull();
    }

    @Test
    void taxaFixaDoCanalEntraNoPrecoSugerido() {
        CanalVenda mercadoLivre = new CanalVenda(Canal.MERCADO_LIVRE, new BigDecimal("14"), new BigDecimal("6.50"));

        // (24,39 + 6,50) / (1 - 0,30 - 0,06 - 0,14) = 30,89 / 0,50
        assertThat(CalculadoraDeCusto.precoSugerido(new BigDecimal("24.39"), mercadoLivre, configuracao))
                .isEqualByComparingTo("61.78");
    }

    @Test
    void margemRealDescontaComissaoTaxaFixaImpostoECusto() {
        CanalVenda mercadoLivre = new CanalVenda(Canal.MERCADO_LIVRE, new BigDecimal("14"), new BigDecimal("6.50"));

        MargemCanal margem = calculadora.margemNoCanal(new BigDecimal("60.00"), true, new BigDecimal("24.39"),
                mercadoLivre, configuracao);

        assertThat(margem.comissao()).isEqualByComparingTo("8.40");   // 60 × 14%
        assertThat(margem.taxaFixa()).isEqualByComparingTo("6.50");
        assertThat(margem.imposto()).isEqualByComparingTo("3.60");    // 60 × 6%
        assertThat(margem.recebido()).isEqualByComparingTo("41.50");  // 60 - 8,40 - 6,50 - 3,60
        assertThat(margem.margem().valor()).isEqualByComparingTo("17.11");      // 41,50 - 24,39
        assertThat(margem.margem().percentual()).isEqualByComparingTo("28.52"); // 17,11 / 60
        assertThat(margem.precoSugerido()).isEqualByComparingTo("61.78");
        assertThat(margem.precoDigitado()).isTrue();
    }

    @Test
    void comPrecoSugeridoAMargemRealFicaNaMargemAlvo() {
        CanalVenda shopee = new CanalVenda(Canal.SHOPEE, new BigDecimal("20"), new BigDecimal("4.00"));
        BigDecimal sugerido = CalculadoraDeCusto.precoSugerido(new BigDecimal("24.39"), shopee, configuracao);

        MargemCanal margem = calculadora.margemNoCanal(sugerido, false, new BigDecimal("24.39"), shopee, configuracao);

        assertThat(sugerido).isEqualByComparingTo("64.52"); // 28,39 / 0,44
        // A diferença para os 30% é só o arredondamento dos centavos.
        assertThat(margem.margem().percentual()).isEqualByComparingTo("30.01");
    }
}
