package br.com.loja.repository;

import br.com.loja.model.Produto;
import br.com.loja.model.StatusProduto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProdutoRepository extends JpaRepository<Produto, Long> {

    Page<Produto> findByStatus(StatusProduto status, Pageable pageable);

    Optional<Produto> findBySlugAndStatus(String slug, StatusProduto status);

    /** Exportação para o Bling: todos de um status, na ordem de cadastro. */
    List<Produto> findByStatusOrderByIdAsc(StatusProduto status);

    /**
     * Busca do painel: o termo (já em minúsculas e com % e _ escapados) é procurado no nome, no slug
     * e no SKU das variantes.
     */
    @Query(value = """
            select p from Produto p
             where lower(p.nome) like :termo escape '\\' or lower(p.slug) like :termo escape '\\'
                or exists (select v from Variante v where v.produto = p and lower(v.sku) like :termo escape '\\')""",
            countQuery = """
            select count(p) from Produto p
             where lower(p.nome) like :termo escape '\\' or lower(p.slug) like :termo escape '\\'
                or exists (select v from Variante v where v.produto = p and lower(v.sku) like :termo escape '\\')""")
    Page<Produto> buscar(String termo, Pageable pageable);

    @Query(value = """
            select p from Produto p
             where p.status = :status
               and (lower(p.nome) like :termo escape '\\' or lower(p.slug) like :termo escape '\\'
                or exists (select v from Variante v where v.produto = p and lower(v.sku) like :termo escape '\\'))""",
            countQuery = """
            select count(p) from Produto p
             where p.status = :status
               and (lower(p.nome) like :termo escape '\\' or lower(p.slug) like :termo escape '\\'
                or exists (select v from Variante v where v.produto = p and lower(v.sku) like :termo escape '\\'))""")
    Page<Produto> buscarPorStatus(StatusProduto status, String termo, Pageable pageable);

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
