package br.edu.ifpa.saudecerta.painel.dominio;

import java.time.LocalDate;
import br.edu.ifpa.saudecerta.compartilhado.erro.RegraDeNegocioException;

/** As duas datas sao inclusivas; um ano significa um ano de calendario. */
public record PeriodoRelatorio(LocalDate de, LocalDate ate) {
    public PeriodoRelatorio {
        if (de == null || ate == null) {
            throw new RegraDeNegocioException("Informe as datas inicial e final do relatório.");
        }
        if (ate.isBefore(de)) {
            throw new RegraDeNegocioException("A data final não pode ser anterior à data inicial.");
        }
        // Mantem o limite de 1 ano de calendario e permite calcular o fim exclusivo.
        if (de.getYear() < 1 || ate.getYear() > 9999) {
            throw new RegraDeNegocioException("Informe datas entre os anos 1 e 9999.");
        }
        if (ate.isAfter(de.plusYears(1))) {
            throw new RegraDeNegocioException("O período do relatório não pode ser maior que 1 ano.");
        }
    }
}
