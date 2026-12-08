package br.edu.ifpa.saudecerta.compartilhado.raiox;

import java.util.function.Supplier;

/** Abre um rastro real para uma operação de teste, sem depender de HTTP. */
public final class MedicaoRaioX {
    private MedicaoRaioX() {}
    public record Medida<T>(T resultado, Rastro rastro) {}
    public static <T> Medida<T> medir(String nome, Supplier<T> operacao) {
        Rastro rastro = new Rastro(nome, "TESTE", nome);
        RaioXContexto.iniciar(rastro);
        long inicio = System.nanoTime();
        try {
            T resultado = operacao.get();
            rastro.concluir(200, System.nanoTime() - inicio);
            return new Medida<>(resultado, rastro);
        } finally {
            RaioXContexto.limpar();
        }
    }
}
