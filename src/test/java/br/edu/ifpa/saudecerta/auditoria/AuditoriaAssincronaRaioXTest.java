package br.edu.ifpa.saudecerta.auditoria;

import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;

/** Medicao DEPOIS (ADR 0010): a requisicao so publica o evento. */
@SpringBootTest(properties = {"saudecerta.auditoria.modo=assincrona", "saudecerta.raio-x.ativo=true",
        "spring.datasource.url=jdbc:h2:mem:auditoria_assincrona;DB_CLOSE_DELAY=-1"})
@AutoConfigureMockMvc
@EnabledIfSystemProperty(named = "saudecerta.benchmark", matches = "true")
class AuditoriaAssincronaRaioXTest extends MedicaoDaAuditoria {

    @Override
    protected String modo() {
        return "ASSINCRONA";
    }
}
