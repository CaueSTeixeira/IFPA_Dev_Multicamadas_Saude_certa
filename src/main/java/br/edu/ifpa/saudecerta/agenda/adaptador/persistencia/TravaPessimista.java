package br.edu.ifpa.saudecerta.agenda.adaptador.persistencia;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import br.edu.ifpa.saudecerta.agenda.aplicacao.TravaDaAgenda;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

/**
 * ADAPTADOR DE SAIDA (ADR 0013): bloqueio pessimista no banco.
 *
 * Para cada agenda (profissional e paciente) faz SELECT ... FOR UPDATE na
 * linha correspondente de agenda_trava. Quem chega depois ESPERA o commit de
 * quem chegou antes e, quando entra, ja enxerga a consulta gravada.
 *
 * As chaves sao travadas sempre em ordem alfabetica ("paciente:..." antes de
 * "profissional:..."), para duas transacoes nunca esperarem uma pela outra
 * em ordem trocada (deadlock).
 */
@Component
public class TravaPessimista implements TravaDaAgenda {

    private final EntityManager em;

    private final TransactionTemplate transacaoSeparada;

    public TravaPessimista(EntityManager em, PlatformTransactionManager transacoes) {
        this.em = em;
        this.transacaoSeparada = new TransactionTemplate(transacoes);
        this.transacaoSeparada.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public void travar(Long profissionalId, Long pacienteId) {
        for (String chave : List.of("paciente:" + pacienteId, "profissional:" + profissionalId)) {
            TravaJpa linha = em.find(TravaJpa.class, chave, LockModeType.PESSIMISTIC_WRITE);
            if (linha == null) {
                criar(chave);
                em.find(TravaJpa.class, chave, LockModeType.PESSIMISTIC_WRITE);
            }
        }
    }

    /**
     * Primeira vez desta agenda: cria a linha numa transacao propria e curta,
     * para que ela fique visivel (e travavel) para todas as outras. Se outra
     * transacao criou no mesmo instante, a chave primaria recusa a segunda
     * insercao, e tudo bem: a linha ja existe.
     */
    private void criar(String chave) {
        try {
            transacaoSeparada.executeWithoutResult(status -> {
                if (em.find(TravaJpa.class, chave) == null) {
                    em.persist(new TravaJpa(chave));
                }
            });
        } catch (DataIntegrityViolationException jaCriadaPorOutra) {
            // a linha ja existe: segue para o FOR UPDATE
        }
    }
}
