package br.com.loja.repository;

import br.com.loja.model.ConversaChat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;

public interface ConversaChatRepository extends JpaRepository<ConversaChat, Long> {

    Optional<ConversaChat> findByToken(String token);

    /** Apaga as conversas sem pergunta nova desde {@code limite}; as mensagens vão junto (ON DELETE CASCADE). */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from ConversaChat c where c.atualizadoEm < :limite")
    int apagarInativasDesde(Instant limite);
}
