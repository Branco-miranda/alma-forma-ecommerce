package br.com.loja.repository;

import br.com.loja.model.Pedido;
import br.com.loja.model.StatusPedido;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    Optional<Pedido> findByToken(String token);

    /**
     * Peças prontas reservadas por variante em pedidos do site que ainda não saíram (aguardando pagamento,
     * pagos, em produção ou prontos para envio). Já foram descontadas do estoque, mas continuam na prateleira.
     *
     * @return pares [ID da variante, quantidade reservada]
     */
    @Query("""
            select i.variante.id, sum(i.estoqueReservado) from ItemPedido i
             where i.estoqueReservado > 0 and i.variante is not null
               and i.pedido.status in (br.com.loja.model.StatusPedido.AGUARDANDO_PAGAMENTO,
                   br.com.loja.model.StatusPedido.PAGO, br.com.loja.model.StatusPedido.EM_PRODUCAO,
                   br.com.loja.model.StatusPedido.PRONTO_PARA_ENVIO)
             group by i.variante.id""")
    List<Object[]> reservadoPorVariante();

    /**
     * Carrega o pedido travando a linha (SELECT ... FOR UPDATE). Usado em toda mudança de status,
     * para o admin e a rotina de expiração não mudarem o mesmo pedido ao mesmo tempo.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p where p.id = :id")
    Optional<Pedido> buscarComTrava(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p where p.token = :token")
    Optional<Pedido> buscarPorTokenComTrava(String token);

    /** IDs dos pedidos ainda não pagos cujo prazo para pagar já passou. */
    @Query("select p.id from Pedido p where p.status = br.com.loja.model.StatusPedido.AGUARDANDO_PAGAMENTO and p.pagarAte < :agora")
    List<Long> idsVencidos(Instant agora);

    long countByClienteEmailAndCriadoEmAfter(String clienteEmail, Instant desde);

    /**
     * Lista do painel. Quem chama passa sempre algum status (todos, se não houver filtro) e um termo
     * já em minúsculas e escapado ("%" quando não há busca), para a consulta não depender de nulos.
     */
    @Query(value = """
            select p from Pedido p
             where p.status in :status
               and (lower(p.clienteNome) like :termo escape '\\' or lower(p.clienteEmail) like :termo escape '\\')""",
            countQuery = """
            select count(p) from Pedido p
             where p.status in :status
               and (lower(p.clienteNome) like :termo escape '\\' or lower(p.clienteEmail) like :termo escape '\\')""")
    Page<Pedido> buscarParaPainel(Collection<StatusPedido> status, String termo, Pageable pageable);
}
