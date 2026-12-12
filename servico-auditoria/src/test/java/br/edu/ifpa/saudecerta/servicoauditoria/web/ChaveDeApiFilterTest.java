package br.edu.ifpa.saudecerta.servicoauditoria.web;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ChaveDeApiFilterTest {

    @Test
    @DisplayName("sem chave configurada, o servico nao sobe")
    void recusaSubirSemChave() {
        assertThatThrownBy(() -> new ChaveDeApiFilter(""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("AUDITORIA_CHAVE_API");
        assertThatThrownBy(() -> new ChaveDeApiFilter(null)).isInstanceOf(IllegalStateException.class);
    }
}
