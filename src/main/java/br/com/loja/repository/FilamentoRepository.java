package br.com.loja.repository;

import br.com.loja.model.Filamento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface FilamentoRepository extends JpaRepository<Filamento, Long> {

    List<Filamento> findAllByOrderByNomeAsc();

    boolean existsByNomeIgnoreCase(String nome);

    boolean existsByNomeIgnoreCaseAndIdNot(String nome, Long id);

    /** True se alguma variante usa este filamento em alguma peça. */
    @Query("select count(f) > 0 from FilamentoDaPeca f where f.filamento.id = :filamentoId")
    boolean estaEmUso(Long filamentoId);

    /** True se a estimativa de custo de alguma encomenda prevê este filamento. */
    @Query("select count(e) > 0 from FilamentoEstimado e where e.filamento.id = :filamentoId")
    boolean estaEmEstimativa(Long filamentoId);
}
