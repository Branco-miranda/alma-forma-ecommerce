package br.com.loja.repository;

import br.com.loja.model.ItemFila;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ItemFilaRepository extends JpaRepository<ItemFila, Long> {

    List<ItemFila> findAllByOrderByPosicaoAscIdAsc();

    Optional<ItemFila> findByEncomendaId(Long encomendaId);

    List<ItemFila> findByPedidoId(Long pedidoId);
}
