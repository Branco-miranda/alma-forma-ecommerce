package br.com.loja.repository;

import br.com.loja.model.Encomenda;
import br.com.loja.model.StatusEncomenda;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;

public interface EncomendaRepository extends JpaRepository<Encomenda, Long> {

    Optional<Encomenda> findByToken(String token);

    /** Carrega travando a linha (SELECT ... FOR UPDATE): o admin e a confirmação do sinal não mudam a mesma encomenda juntos. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Encomenda e where e.id = :id")
    Optional<Encomenda> buscarComTrava(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Encomenda e where e.token = :token")
    Optional<Encomenda> buscarPorTokenComTrava(String token);

    Page<Encomenda> findByStatusIn(Collection<StatusEncomenda> status, Pageable pageable);

    /** Usado no limite de criação por e-mail. */
    long countByClienteEmailAndCriadoEmAfter(String clienteEmail, Instant desde);
}
