package br.com.loja.repository;

import br.com.loja.model.MensagemChat;
import br.com.loja.model.StatusMensagemChat;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface MensagemChatRepository extends JpaRepository<MensagemChat, Long> {

    Optional<MensagemChat> findByCodigo(String codigo);

    /** Trava a linha: duas consultas ao mesmo tempo (duas abas) não aplicam o resultado do agente duas vezes. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MensagemChat m where m.id = :id")
    Optional<MensagemChat> buscarComTrava(Long id);

    /** Perguntas da conversa desde {@code desde}, sem contar as que o agente não chegou a aceitar. */
    long countByConversaIdAndCriadoEmAfterAndStatusNot(Long conversaId, Instant desde, StatusMensagemChat status);

    /** As mais recentes primeiro. */
    List<MensagemChat> findByConversaIdOrderByIdDesc(Long conversaId, Limit limite);

    /**
     * Trocas que valem como contexto para o agente: respondidas pela FAQ ou pelo Claude (a mensagem fixa
     * de indisponível não ajuda o modelo), mais recentes primeiro.
     */
    @Query("""
            select m from MensagemChat m
             where m.conversa.id = :conversaId
               and m.status = br.com.loja.model.StatusMensagemChat.RESPONDIDA
               and m.origem in (br.com.loja.model.OrigemRespostaChat.FAQ, br.com.loja.model.OrigemRespostaChat.CLAUDE)
             order by m.id desc""")
    List<MensagemChat> ultimasRespondidas(Long conversaId, Limit limite);

    /**
     * Estimativa de quantas perguntas estão na frente de uma que o agente aceitou em {@code enviadaEm}.
     * A fila do agente tem 1 worker e segue a ordem de chegada, então quando sabemos que uma pergunta
     * começou (PROCESSANDO) ou terminou passando pela fila (respondida sem ser pela FAQ, ou com erro), todas
     * as aceitas antes dela já saíram. Contam só as pendentes aceitas depois da última nessa situação. Uma
     * pergunta abandonada (ninguém mais consulta) pode contar a mais até alguma posterior ser conferida:
     * a estimativa erra para mais, nunca para menos. {@code desde} descarta as que já expiraram no agente.
     */
    @Query("""
            select count(m) from MensagemChat m
             where m.status in (br.com.loja.model.StatusMensagemChat.NA_FILA, br.com.loja.model.StatusMensagemChat.PROCESSANDO)
               and m.enviadaEm >= :desde and m.enviadaEm < :enviadaEm
               and not exists (
                   select 1 from MensagemChat p
                    where p.enviadaEm > m.enviadaEm and p.enviadaEm < :enviadaEm
                      and (p.status = br.com.loja.model.StatusMensagemChat.PROCESSANDO
                           or (p.status = br.com.loja.model.StatusMensagemChat.RESPONDIDA
                               and (p.origem is null or p.origem <> br.com.loja.model.OrigemRespostaChat.FAQ))
                           or (p.status = br.com.loja.model.StatusMensagemChat.FALHOU
                               and p.motivo = br.com.loja.model.MotivoFalhaChat.ERRO_NO_AGENTE)))""")
    long contarNaFrente(Instant enviadaEm, Instant desde);
}
