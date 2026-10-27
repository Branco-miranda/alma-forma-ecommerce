package br.com.loja.repository;

import br.com.loja.model.FreteReserva;
import br.com.loja.model.RegiaoFrete;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FreteReservaRepository extends JpaRepository<FreteReserva, RegiaoFrete> {
}
