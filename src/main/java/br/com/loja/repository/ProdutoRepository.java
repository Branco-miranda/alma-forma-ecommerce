package br.com.loja.repository;

import br.com.loja.model.Produto;
import br.com.loja.model.StatusProduto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface ProdutoRepository extends JpaRepository<Produto, Long> {

    Page<Produto> findByStatus(StatusProduto status, Pageable pageable);

    Optional<Produto> findBySlugAndStatus(String slug, StatusProduto status);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, Long id);

    /**
     * Exclusão direta no banco: imagens, peças, variantes, componentes e itens da fila saem pelo
     * ON DELETE CASCADE das tabelas. Evita depender da ordem em que o Hibernate apagaria cada filho
     * (peças e variantes se referenciam pela tabela variantes_filamentos).
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Produto p where p.id = :id")
    void excluirPorId(Long id);
}
