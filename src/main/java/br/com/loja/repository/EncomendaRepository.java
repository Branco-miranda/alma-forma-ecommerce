package br.com.loja.repository;

import br.com.loja.model.Encomenda;
import br.com.loja.model.StatusEncomenda;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;

public interface EncomendaRepository extends JpaRepository<Encomenda, Long> {

    Optional<Encomenda> findByToken(String token);

    Page<Encomenda> findByStatusIn(Collection<StatusEncomenda> status, Pageable pageable);

    /** Usado no limite de criação por e-mail. */
    long countByClienteEmailAndCriadoEmAfter(String clienteEmail, Instant desde);
}
