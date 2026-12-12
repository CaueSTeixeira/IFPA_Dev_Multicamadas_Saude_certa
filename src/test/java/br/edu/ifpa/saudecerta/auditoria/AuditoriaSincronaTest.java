package br.edu.ifpa.saudecerta.auditoria;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import br.edu.ifpa.saudecerta.auditoria.api.Auditoria;
import br.edu.ifpa.saudecerta.auditoria.api.EventoDeAuditoria;
import br.edu.ifpa.saudecerta.auditoria.aplicacao.AuditoriaSincrona;
import br.edu.ifpa.saudecerta.auditoria.aplicacao.OuvinteDeAuditoria;
import br.edu.ifpa.saudecerta.auditoria.persistencia.RegistroDeAuditoriaRepository;

/** O modo antigo (ADR 0003) continua disponivel por configuracao, para comparacao. */
@SpringBootTest(properties = "saudecerta.auditoria.modo=sincrona")
class AuditoriaSincronaTest {

    private static final long PACIENTE = 990_002L;

    @Autowired
    private Auditoria auditoria;

    @Autowired
    private RegistroDeAuditoriaRepository registros;

    @Autowired
    private ApplicationContext contexto;

    @Test
    @DisplayName("no modo sincrono, o registro ja esta gravado quando registrar() retorna")
    void gravaAntesDeResponder() {
        assertThat(auditoria).isInstanceOf(AuditoriaSincrona.class);
        assertThat(contexto.getBeansOfType(OuvinteDeAuditoria.class)).isEmpty();

        auditoria.registrar(new EventoDeAuditoria("ana", "PROFISSIONAL", "PRONTUARIO_LIDO", "Prontuário",
                PACIENTE, PACIENTE, "Leitura de teste"));

        assertThat(registros.findTop200ByPacienteIdOrderByQuandoDescIdDesc(PACIENTE))
                .extracting("acao").containsExactly("PRONTUARIO_LIDO");
    }
}
