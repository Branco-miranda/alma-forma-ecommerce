package br.com.loja.repository;

import br.com.loja.model.Cobranca;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CobrancaRepository extends JpaRepository<Cobranca, Long> {

    Optional<Cobranca> findByReferencia(String referencia);

    /**
     * Só os IDs da cobrança e do pedido (ou encomenda): quem processa um pagamento trava primeiro o pedido e
     * depois a cobrança, e carregar as entidades antes das travas deixaria o estado delas desatualizado.
     */
    @Query("""
            select c.id as id, p.id as pedidoId, e.id as encomendaId
              from Cobranca c left join c.pedido p left join c.encomenda e
             where c.referencia = :referencia""")
    Optional<Alvo> alvoPorReferencia(String referencia);

    interface Alvo {
        Long getId();

        Long getPedidoId();

        Long getEncomendaId();
    }

    /** Trava a linha: notificações repetidas (ou a volta do cliente ao mesmo tempo) são aplicadas uma de cada vez. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cobranca c where c.id = :id")
    Optional<Cobranca> buscarComTrava(Long id);

    /**
     * Cobranças que pedem ação do admin (as mesmas regras dos alertas do {@code CobrancaMapeador}): valor
     * divergente, contestação, ou aprovada com o pedido/encomenda cancelado ou já paga por outra cobrança.
     */
    @Query("""
            select c from Cobranca c left join fetch c.pedido p left join fetch c.encomenda e
             where c.status in (br.com.loja.model.StatusCobranca.DIVERGENTE, br.com.loja.model.StatusCobranca.CONTESTADA)
                or (c.status = br.com.loja.model.StatusCobranca.APROVADA
                    and (p.status = br.com.loja.model.StatusPedido.CANCELADO
                         or e.status in (br.com.loja.model.StatusEncomenda.CANCELADA, br.com.loja.model.StatusEncomenda.RECUSADA)
                         or exists (select 1 from Cobranca o
                                     where o.status = br.com.loja.model.StatusCobranca.APROVADA and o.id < c.id
                                       and (o.pedido = c.pedido or o.encomenda = c.encomenda))))
             order by c.id desc""")
    List<Cobranca> comAlerta();

    List<Cobranca> findByPedidoIdOrderByIdAsc(Long pedidoId);

    List<Cobranca> findByEncomendaIdOrderByIdAsc(Long encomendaId);

    long countByPedidoId(Long pedidoId);

    long countByEncomendaId(Long encomendaId);
}
