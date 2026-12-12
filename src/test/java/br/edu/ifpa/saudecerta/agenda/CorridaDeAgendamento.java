package br.edu.ifpa.saudecerta.agenda;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import br.edu.ifpa.saudecerta.agenda.aplicacao.AgendaService;
import br.edu.ifpa.saudecerta.agenda.aplicacao.ConsultaRepositorio;
import br.edu.ifpa.saudecerta.agenda.aplicacao.NovaConsulta;
import br.edu.ifpa.saudecerta.compartilhado.erro.ConflitoException;
import br.edu.ifpa.saudecerta.seguranca.api.Perfil;
import br.edu.ifpa.saudecerta.seguranca.api.UsuarioLogado;

/**
 * Coloca duas recepcionistas marcando ao mesmo tempo (missao E3-5).
 *
 * Para a corrida nao depender da sorte, uma "porteira" segura cada requisicao
 * logo antes de ela ler os horarios ocupados, ate a outra chegar no mesmo
 * ponto (ou ate 1 segundo passar). Sem trava, as duas chegam juntas, leem a
 * agenda ainda vazia e gravam. Com a trava, a segunda fica parada na trava e
 * so chega a porteira depois do commit da primeira.
 */
final class CorridaDeAgendamento {

    static final UsuarioLogado RECEPCAO = new UsuarioLogado("recepcao", "Recepção", Perfil.RECEPCAO, null, null);

    private CorridaDeAgendamento() {
    }

    /** Instala a porteira no spy do repositorio. */
    static void instalarPorteira(ConsultaRepositorio spy) {
        CountDownLatch porteira = new CountDownLatch(2);
        doAnswer(chamada -> {
            porteira.countDown();
            porteira.await(1, TimeUnit.SECONDS);
            return chamada.callRealMethod();
        }).when(spy).doProfissionalNoDia(any(), any());
    }

    /** Dispara os dois pedidos ao mesmo tempo e devolve "OK" ou o nome da excecao de cada um. */
    static List<String> correr(AgendaService agenda, NovaConsulta primeiro, NovaConsulta segundo) throws Exception {
        ExecutorService duas = Executors.newFixedThreadPool(2);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            List<Future<String>> resultados = new ArrayList<>();
            for (NovaConsulta pedido : List.of(primeiro, segundo)) {
                resultados.add(duas.submit(() -> {
                    largada.await();
                    try {
                        agenda.agendar(pedido, RECEPCAO);
                        return "OK";
                    } catch (ConflitoException e) {
                        return "CONFLITO";
                    } catch (RuntimeException e) {
                        return e.getClass().getSimpleName();
                    }
                }));
            }
            largada.countDown();
            List<String> saida = new ArrayList<>();
            for (Future<String> r : resultados) {
                saida.add(r.get(20, TimeUnit.SECONDS));
            }
            return saida;
        } finally {
            duas.shutdownNow();
        }
    }

    static NovaConsulta pedido(long pacienteId, long profissionalId, LocalDateTime inicio) {
        return new NovaConsulta(pacienteId, profissionalId, inicio, "teste de concorrência");
    }
}
