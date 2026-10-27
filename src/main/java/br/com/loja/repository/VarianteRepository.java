package br.com.loja.repository;

import br.com.loja.model.Variante;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface VarianteRepository extends JpaRepository<Variante, Long> {

    Optional<Variante> findBySku(String sku);

    /**
     * Reserva peças prontas de forma atômica: só desconta se houver o suficiente. O banco trava a
     * linha durante o UPDATE, então dois pedidos simultâneos nunca levam a mesma última unidade.
     *
     * @return 1 se reservou, 0 se não havia estoque suficiente
     */
    @Modifying(flushAutomatically = true)
    @Query("update Variante v set v.estoque = v.estoque - :quantidade where v.id = :id and v.estoque >= :quantidade")
    int reservar(Long id, int quantidade);

    /** Devolve peças ao estoque (pedido cancelado). */
    @Modifying(flushAutomatically = true)
    @Query("update Variante v set v.estoque = v.estoque + :quantidade where v.id = :id")
    int devolver(Long id, int quantidade);

    boolean existsBySku(String sku);

    boolean existsBySkuAndIdNot(String sku, Long id);
}
