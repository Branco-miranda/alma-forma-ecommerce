package br.com.loja.repository;

import br.com.loja.model.ItemFila;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ItemFilaRepository extends JpaRepository<ItemFila, Long> {

    List<ItemFila> findAllByOrderByPosicaoAscIdAsc();
}
