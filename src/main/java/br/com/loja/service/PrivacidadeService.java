package br.com.loja.service;

import br.com.loja.armazenamento.ArmazenamentoImagens;
import br.com.loja.dto.PrivacidadeResposta;
import br.com.loja.dto.PrivacidadeResposta.Item;
import br.com.loja.service.excecao.ConflitoException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.sql.Timestamp;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

/**
 * Pedidos de titulares de dados (LGPD): o admin busca pelo e-mail do cliente o que a loja guarda e, a pedido
 * dele, anonimiza.
 * <ul>
 *   <li><b>Pedidos e encomendas ficam</b> (valores, itens, datas, pagamentos), porque a contabilidade costuma
 *       ter de guardar as vendas; saem nome, e-mail, WhatsApp, endereço (ficam cidade e UF), rastreio, textos
 *       livres (descrição, personalização, observações) e notas internas. O token muda: o link antigo para.</li>
 *   <li><b>Imagens de referência das encomendas são apagadas</b> (banco e armazenamento, depois do commit).</li>
 *   <li><b>Conversas do chat</b> são anônimas; são apagadas as que têm o e-mail escrito em alguma pergunta.</li>
 *   <li>Só com tudo terminado: pedido ou encomenda em andamento precisa ser concluído ou cancelado antes.</li>
 *   <li>O atendimento fica registrado (quando, quem e quanto), sem o e-mail.</li>
 * </ul>
 * SQL direto, e não as entidades: são atualizações em lote de campos que as entidades protegem de propósito
 * (o token, por exemplo, não muda por elas).
 */
@Service
public class PrivacidadeService {

    private static final Logger log = LoggerFactory.getLogger(PrivacidadeService.class);
    private static final String NOME_ANONIMO = "Cliente anonimizado";
    private static final String TEXTO_REMOVIDO = "[removido a pedido do cliente]";
    private static final String PEDIDO_FINAL = "('ENTREGUE', 'CANCELADO')";
    private static final String ENCOMENDA_FINAL = "('CONCLUIDA', 'RECUSADA', 'CANCELADA')";

    private final SecureRandom aleatorio = new SecureRandom();
    private final JdbcTemplate jdbc;
    private final ArmazenamentoImagens armazenamento;

    public PrivacidadeService(JdbcTemplate jdbc, ArmazenamentoImagens armazenamento) {
        this.jdbc = jdbc;
        this.armazenamento = armazenamento;
    }

    @Transactional(readOnly = true)
    public PrivacidadeResposta buscar(String email) {
        String e = normalizar(email);
        List<Item> pedidos = jdbc.query("""
                SELECT id, status, criado_em, total, status NOT IN %s AS em_andamento FROM pedidos
                 WHERE lower(cliente_email) = ? AND anonimizado_em IS NULL ORDER BY id""".formatted(PEDIDO_FINAL),
                (rs, i) -> new Item(rs.getLong("id"), rs.getString("status"), instante(rs.getTimestamp("criado_em")),
                        rs.getBigDecimal("total"), rs.getBoolean("em_andamento")), e);
        List<Item> encomendas = jdbc.query("""
                SELECT id, status, criado_em, orcamento_valor_total, status NOT IN %s AS em_andamento FROM encomendas
                 WHERE lower(cliente_email) = ? AND anonimizado_em IS NULL ORDER BY id""".formatted(ENCOMENDA_FINAL),
                (rs, i) -> new Item(rs.getLong("id"), rs.getString("status"), instante(rs.getTimestamp("criado_em")),
                        rs.getBigDecimal("orcamento_valor_total"), rs.getBoolean("em_andamento")), e);
        Integer imagens = jdbc.queryForObject("""
                SELECT count(*) FROM encomendas_imagens i JOIN encomendas e ON e.id = i.encomenda_id
                 WHERE lower(e.cliente_email) = ?""", Integer.class, e);
        Integer conversas = jdbc.queryForObject(
                "SELECT count(*) FROM chat_conversas c WHERE " + CONVERSA_COM_EMAIL, Integer.class, padraoLike(e));
        boolean podeAnonimizar = pedidos.stream().noneMatch(Item::emAndamento)
                && encomendas.stream().noneMatch(Item::emAndamento);
        return new PrivacidadeResposta(e, pedidos, encomendas, imagens == null ? 0 : imagens,
                conversas == null ? 0 : conversas, podeAnonimizar);
    }

    /**
     * Anonimiza tudo que está ligado ao e-mail.
     *
     * @throws ConflitoException se houver pedido ou encomenda em andamento (nada é alterado)
     */
    @Transactional
    public PrivacidadeResposta.Resultado anonimizar(String email, String admin) {
        String e = normalizar(email);
        PrivacidadeResposta atual = buscar(e);
        if (!atual.podeAnonimizar()) {
            throw new ConflitoException("Há pedido ou encomenda em andamento para este e-mail. Conclua ou cancele "
                    + "antes de anonimizar (a entrega precisa do nome e do endereço).");
        }

        for (Item pedido : atual.pedidos()) {
            jdbc.update("""
                    UPDATE pedidos SET cliente_nome = ?, cliente_email = ?, cliente_whatsapp = '', cep = '00000000',
                           logradouro = '-', numero = '-', complemento = NULL, bairro = '-', codigo_rastreio = NULL,
                           token = ?, anonimizado_em = now()
                     WHERE id = ?""", NOME_ANONIMO, emailAnonimo("pedido", pedido.id()), gerarToken(), pedido.id());
            jdbc.update("UPDATE pedidos_historico SET observacao = NULL WHERE pedido_id = ?", pedido.id());
        }

        List<String> chaves = jdbc.queryForList("""
                SELECT i.chave FROM encomendas_imagens i JOIN encomendas e ON e.id = i.encomenda_id
                 WHERE lower(e.cliente_email) = ?""", String.class, e);
        for (Item encomenda : atual.encomendas()) {
            jdbc.update("""
                    UPDATE encomendas SET cliente_nome = ?, cliente_email = ?, cliente_whatsapp = '', descricao = ?,
                           personalizacao = NULL, cor_desejada = NULL, medidas_aproximadas = NULL,
                           orcamento_observacao = NULL, token = ?, anonimizado_em = now()
                     WHERE id = ?""", NOME_ANONIMO, emailAnonimo("encomenda", encomenda.id()), TEXTO_REMOVIDO,
                    gerarToken(), encomenda.id());
            jdbc.update("UPDATE encomendas_historico SET observacao = NULL WHERE encomenda_id = ?", encomenda.id());
            jdbc.update("DELETE FROM encomendas_notas WHERE encomenda_id = ?", encomenda.id());
            jdbc.update("DELETE FROM encomendas_imagens WHERE encomenda_id = ?", encomenda.id());
        }
        // Os arquivos só saem depois do commit: se o banco falhar, as imagens continuam valendo.
        Transacoes.aposCommit(() -> chaves.forEach(armazenamento::remover));

        int conversas = jdbc.update("DELETE FROM chat_conversas c WHERE " + CONVERSA_COM_EMAIL, padraoLike(e));

        PrivacidadeResposta.Resultado resultado = new PrivacidadeResposta.Resultado(atual.pedidos().size(),
                atual.encomendas().size(), chaves.size(), conversas);
        jdbc.update("""
                INSERT INTO solicitacoes_privacidade (atendida_por, pedidos, encomendas, imagens, conversas)
                VALUES (?, ?, ?, ?, ?)""", admin, resultado.pedidos(), resultado.encomendas(), resultado.imagens(),
                resultado.conversas());
        // Sem o e-mail no log.
        log.info("Privacidade: dados anonimizados por {} ({} pedido(s), {} encomenda(s), {} imagem(ns), {} conversa(s)).",
                admin, resultado.pedidos(), resultado.encomendas(), resultado.imagens(), resultado.conversas());
        return resultado;
    }

    private static final String CONVERSA_COM_EMAIL = """
            EXISTS (SELECT 1 FROM chat_mensagens m WHERE m.conversa_id = c.id AND lower(m.pergunta) LIKE ? ESCAPE '\\')""";

    /** O e-mail como texto literal dentro do LIKE (% e _ não viram curinga). */
    private static String padraoLike(String email) {
        return "%" + email.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    /** Único por linha: os limites por e-mail (pedidos e encomendas por dia) não juntam os anonimizados. */
    private static String emailAnonimo(String tipo, Long id) {
        return "anonimizado-" + tipo + "-" + id + "@anonimizado.invalid";
    }

    private static String normalizar(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static java.time.Instant instante(Timestamp t) {
        return t == null ? null : t.toInstant();
    }

    /** 32 bytes aleatórios (256 bits) em Base64 de URL, como os tokens originais. */
    private String gerarToken() {
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
