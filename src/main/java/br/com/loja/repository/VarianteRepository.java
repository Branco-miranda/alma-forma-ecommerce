package br.com.loja.repository;

import br.com.loja.model.Variante;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VarianteRepository extends JpaRepository<Variante, Long> {

    Optional<Variante> findBySku(String sku);

    boolean existsBySku(String sku);

    boolean existsBySkuAndIdNot(String sku, Long id);
}
