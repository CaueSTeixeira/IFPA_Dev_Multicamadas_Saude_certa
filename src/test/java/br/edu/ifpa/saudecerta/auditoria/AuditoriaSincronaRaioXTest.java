package br.edu.ifpa.saudecerta.auditoria;

import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;

/** Medicao ANTES (ADR 0003): auditoria gravada dentro da requisicao. */
@SpringBootTest(properties = {"saudecerta.auditoria.modo=sincrona", "saudecerta.raio-x.ativo=true",
        "spring.datasource.url=jdbc:h2:mem:auditoria_sincrona;DB_CLOSE_DELAY=-1"})
@AutoConfigureMockMvc
@EnabledIfSystemProperty(named = "saudecerta.benchmark", matches = "true")
class AuditoriaSincronaRaioXTest extends MedicaoDaAuditoria {

    @Override
    protected String modo() {
        return "SINCRONA";
    }
}
