package br.com.loja.dto;

import br.com.loja.model.CustoProducao;
import br.com.loja.model.StatusEncomenda;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Encomenda completa, como o admin vê.
 *
 * @param linkAcompanhamento     caminho público para enviar ao cliente
 * @param proximosStatus         status para os quais a encomenda pode ir agora
 * @param variantesProdutoBase   custo e preço sugerido de cada variante do produto base (se houver)
 * @param percentualSinalPadrao  sinal sugerido pelas configurações, para preencher o orçamento
 */
public record EncomendaAdminResposta(
        Long id,
        String token,
        String linkAcompanhamento,
        StatusEncomenda status,
        Set<StatusEncomenda> proximosStatus,
        Cliente cliente,
        ProdutoBase produtoBase,
        List<VarianteCusto> variantesProdutoBase,
        String descricao,
        String personalizacao,
        String corDesejada,
        String medidasAproximadas,
        List<Imagem> imagens,
        Estimativa estimativa,
        Orcamento orcamento,
        List<CobrancaAdminResposta> cobrancas,
        BigDecimal percentualSinalPadrao,
        List<Historico> historico,
        List<Nota> notas,
        Instant criadoEm,
        Instant atualizadoEm
) {

    public record Cliente(String nome, String email, String whatsapp) {
    }

    public record ProdutoBase(Long id, String nome, String slug) {
    }

    public record VarianteCusto(Long id, String nome, String sku, CustoProducao custo) {
    }

    /** @param url rota com login para ver a imagem (as imagens de referência não são públicas) */
    public record Imagem(Long id, String url, String tipoConteudo, long tamanhoBytes) {
    }

    public record Estimativa(int tempoImpressaoMin, int tempoMontagemMin, BigDecimal custoEmbalagem,
                             BigDecimal custoComponentes, List<FilamentoPrevisto> filamentos, CustoProducao custo) {
    }

    public record FilamentoPrevisto(Long filamentoId, String filamento, BigDecimal gramas) {
    }

    public record Orcamento(BigDecimal valorTotal, BigDecimal percentualSinal, BigDecimal valorSinal,
                            int prazoDias, LocalDate validoAte, String observacao, Instant orcadoEm,
                            boolean vencido) {
    }

    public record Historico(StatusEncomenda status, String autor, String observacao, Instant data) {
    }

    public record Nota(Long id, String texto, String autor, Instant data) {
    }
}
