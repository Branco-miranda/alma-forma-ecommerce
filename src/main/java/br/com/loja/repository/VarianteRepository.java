package br.com.loja.repository;

import br.com.loja.model.StatusProduto;
import br.com.loja.model.Variante;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface VarianteRepository extends JpaRepository<Variante, Long> {

    Optional<Variante> findBySku(String sku);

    /**
     * Estoque por SKU (painel): todas as variantes com o produto, em ordem de SKU. O termo (já em minúsculas
     * e com % e _ escapados) é procurado no SKU, no nome da variante e no nome do produto.
     */
    @Query("""
            select v from Variante v join fetch v.produto p
             where (:status is null or p.status = :status)
               and (:termo is null or lower(v.sku) like :termo escape '\\' or lower(v.nome) like :termo escape '\\'
                    or lower(p.nome) like :termo escape '\\')
             order by v.sku""")
    List<Variante> listarEstoque(StatusProduto status, String termo);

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
