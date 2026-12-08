package br.edu.ifpa.saudecerta.painel.aplicacao;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import br.edu.ifpa.saudecerta.agenda.api.AgendaFachada;
import br.edu.ifpa.saudecerta.agenda.api.ConsultaInfo;
import br.edu.ifpa.saudecerta.cadastro.api.CadastroFachada;
import br.edu.ifpa.saudecerta.agenda.api.ContagemConsulta;
import br.edu.ifpa.saudecerta.cadastro.api.ProfissionalResumo;
import br.edu.ifpa.saudecerta.painel.dominio.PeriodoRelatorio;
import br.edu.ifpa.saudecerta.painel.dominio.RelatorioConsultas;
import br.edu.ifpa.saudecerta.seguranca.api.Perfil;
import br.edu.ifpa.saudecerta.seguranca.api.UsuarioLogado;

/**
 * Resumo do dia. Nao tem dados proprios: so compoe o que agenda e cadastro
 * publicam em suas fachadas (um modulo "de leitura").
 */
@Service
public class PainelService {

    private final AgendaFachada agenda;
    private final CadastroFachada cadastro;
    private final Clock relogio;

    public PainelService(AgendaFachada agenda, CadastroFachada cadastro, Clock relogio) {
        this.agenda = agenda;
        this.cadastro = cadastro;
        this.relogio = relogio;
    }

    /** Profissionais veem apenas a propria agenda; recepcao e administracao veem a clinica toda. */
    public PainelDoDia hoje(UsuarioLogado quem) {
        LocalDate hoje = LocalDate.now(relogio);
        Long filtro = quem.tem(Perfil.PROFISSIONAL) ? quem.profissionalId() : null;
        List<ConsultaInfo> consultas = agenda.consultasDoDia(hoje, filtro);
        return new PainelDoDia(hoje, consultas.size(), contar(consultas, "AGENDADA"),
                contar(consultas, "CONFIRMADA"), contar(consultas, "EM_ATENDIMENTO"),
                contar(consultas, "REALIZADA"), contar(consultas, "CANCELADA"),
                cadastro.totalDePacientesAtivos(), cadastro.profissionaisAtivos().size(), consultas);
    }

    /** Relatorio administrativo: usa somente os contratos publicos dos modulos. */
    public RelatorioConsultas relatorioDeConsultas(LocalDate de, LocalDate ate) {
        PeriodoRelatorio periodo = new PeriodoRelatorio(de, ate);
        List<ContagemConsulta> contagens = agenda.contarNoPeriodo(periodo.de(), periodo.ate());
        Map<Long, ProfissionalResumo> profissionais = contagens.isEmpty() ? Map.of()
                : cadastro.profissionais(contagens.stream().map(ContagemConsulta::profissionalId)
                        .collect(Collectors.toSet()));
        return RelatorioConsultas.consolidar(periodo, contagens.stream().map(c -> {
            ProfissionalResumo p = profissionais.get(c.profissionalId());
            return new RelatorioConsultas.Parcela(c.profissionalId(),
                    p == null ? "(profissional removido)" : p.nome(),
                    p == null || p.especialidade() == null ? "Sem especialidade" : p.especialidade(),
                    c.status(), c.total());
        }).toList());
    }

    private static int contar(List<ConsultaInfo> consultas, String status) {
        return (int) consultas.stream().filter(c -> c.status().equals(status)).count();
    }
}
