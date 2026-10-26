package br.com.loja.service;

import br.com.loja.model.Componente;
import br.com.loja.model.Configuracao;
import br.com.loja.model.CustoProducao;
import br.com.loja.model.EstimativaCusto;
import br.com.loja.model.Filamento;
import br.com.loja.model.FilamentoEstimado;
import br.com.loja.model.Peca;
import br.com.loja.model.Produto;
import br.com.loja.model.Variante;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

/**
 * Custo de uma unidade de uma variante (ou de uma encomenda, a partir da estimativa):
 * <pre>
 * energia      = horas de impressão × potência (kW) × preço do kWh
 * material     = Σ gramas × preço do kg do filamento / 1000
 * hora-máquina = horas de impressão × valor da hora-máquina
 * mão de obra  = horas de montagem × valor da hora de mão de obra
 * embalagem    = custo de embalagem
 * componentes  = custo dos componentes comprados
 * falhas       = (energia + material + hora-máquina) × % de falhas   ← só o que se perde numa impressão falha
 * total        = soma de tudo
 * preço sugerido = total / (1 - (margem alvo + imposto + taxa) / 100)
 * </pre>
 * Cada item é arredondado para centavos e o total é a soma dos itens arredondados, para que o
 * detalhamento exibido sempre feche com o total.
 */
@Component
public class CalculadoraDeCusto {

    private static final BigDecimal SESSENTA = BigDecimal.valueOf(60);
    private static final BigDecimal MIL = BigDecimal.valueOf(1000);
    private static final BigDecimal CEM = BigDecimal.valueOf(100);
    private static final int ESCALA_INTERMEDIARIA = 6;

    /** Custo de uma unidade de uma variante do catálogo, a partir das peças e componentes do produto. */
    public CustoProducao calcular(Produto produto, Variante variante, Configuracao configuracao) {
        BigDecimal material = BigDecimal.ZERO;
        boolean completo = true;
        for (Peca peca : produto.getPecas()) {
            Optional<Filamento> filamento = variante.filamentoDa(peca);
            if (filamento.isEmpty()) {
                completo = false;
                continue;
            }
            material = material.add(custoMaterial(
                    peca.getGramas().multiply(BigDecimal.valueOf(peca.getQuantidade())), filamento.get()));
        }
        BigDecimal componentes = produto.getComponentes().stream()
                .map(Componente::getCustoTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return calcular(produto.getTempoImpressaoTotalMin(), produto.getTempoMontagemMin(), material,
                produto.getCustoEmbalagem(), componentes, completo, configuracao);
    }

    /** Custo de uma encomenda personalizada, a partir da estimativa informada no orçamento. */
    public CustoProducao calcular(EstimativaCusto estimativa, List<FilamentoEstimado> filamentos,
                                  Configuracao configuracao) {
        BigDecimal material = filamentos.stream()
                .map(f -> custoMaterial(f.getGramas(), f.getFilamento()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return calcular(estimativa.getTempoImpressaoMin(), estimativa.getTempoMontagemMin(), material,
                estimativa.getCustoEmbalagem(), estimativa.getCustoComponentes(), true, configuracao);
    }

    private CustoProducao calcular(int minutosImpressao, int minutosMontagem, BigDecimal materialSemArredondar,
                                   BigDecimal custoEmbalagem, BigDecimal custoComponentes, boolean completo,
                                   Configuracao configuracao) {
        BigDecimal horasImpressao = horas(minutosImpressao);

        BigDecimal energia = centavos(horasImpressao
                .multiply(configuracao.getPotenciaMediaW())
                .divide(MIL, ESCALA_INTERMEDIARIA, RoundingMode.HALF_UP)
                .multiply(configuracao.getPrecoKwh()));
        BigDecimal material = centavos(materialSemArredondar);
        BigDecimal horaMaquina = centavos(horasImpressao.multiply(configuracao.getValorHoraMaquina()));
        BigDecimal maoDeObra = centavos(horas(minutosMontagem).multiply(configuracao.getValorHoraMaoDeObra()));
        BigDecimal embalagem = centavos(custoEmbalagem);
        BigDecimal componentes = centavos(custoComponentes);
        BigDecimal falhas = centavos(energia.add(material).add(horaMaquina)
                .multiply(configuracao.getPercentualFalhas())
                .divide(CEM, ESCALA_INTERMEDIARIA, RoundingMode.HALF_UP));

        BigDecimal total = energia.add(material).add(horaMaquina).add(maoDeObra)
                .add(embalagem).add(componentes).add(falhas);

        return new CustoProducao(energia, material, horaMaquina, maoDeObra, embalagem, componentes, falhas,
                total, precoSugerido(total, configuracao), completo);
    }

    /** Null se margem + imposto + taxa chegar a 100% (o banco e a validação já impedem isso). */
    static BigDecimal precoSugerido(BigDecimal custo, Configuracao configuracao) {
        BigDecimal percentuais = configuracao.getMargemAlvo()
                .add(configuracao.getPercentualImposto())
                .add(configuracao.getPercentualTaxa());
        BigDecimal divisor = BigDecimal.ONE.subtract(percentuais.divide(CEM, ESCALA_INTERMEDIARIA, RoundingMode.HALF_UP));
        if (divisor.signum() <= 0) {
            return null;
        }
        return custo.divide(divisor, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal custoMaterial(BigDecimal gramas, Filamento filamento) {
        return gramas.multiply(filamento.getPrecoKg()).divide(MIL, ESCALA_INTERMEDIARIA, RoundingMode.HALF_UP);
    }

    private static BigDecimal horas(int minutos) {
        return BigDecimal.valueOf(minutos).divide(SESSENTA, ESCALA_INTERMEDIARIA, RoundingMode.HALF_UP);
    }

    private static BigDecimal centavos(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }
}
