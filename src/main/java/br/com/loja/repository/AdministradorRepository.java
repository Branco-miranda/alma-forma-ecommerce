package br.com.loja.repository;

import br.com.loja.model.Administrador;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** O Spring Data gera a implementação a partir dos nomes dos métodos. */
public interface AdministradorRepository extends JpaRepository<Administrador, Long> {

    Optional<Administrador> findByEmail(String email);
}
