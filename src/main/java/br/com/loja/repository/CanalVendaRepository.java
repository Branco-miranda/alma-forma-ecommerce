package br.com.loja.repository;

import br.com.loja.model.Canal;
import br.com.loja.model.CanalVenda;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CanalVendaRepository extends JpaRepository<CanalVenda, Canal> {
}
