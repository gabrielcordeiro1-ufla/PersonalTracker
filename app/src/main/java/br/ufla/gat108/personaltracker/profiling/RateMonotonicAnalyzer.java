package br.ufla.gat108.personaltracker.profiling;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Análise de escalonabilidade por prioridade fixa, com prioridades Rate Monotonic (período menor =
 * prioridade maior; empate: vale a ordem da lista).
 *
 * Tempo de resposta (Burns e Wellings), por iteração até convergir:
 *   w = Ci + Bi + soma, para toda tarefa j de prioridade maior, de ceil((w + Jj) / Tj) * Cj
 *   Ri = w + Ji   ->   a tarefa cumpre o prazo se Ri <= Di.
 * O teste de utilização de Liu e Layland (U <= n (2^(1/n) - 1)) é só suficiente: um conjunto pode
 * passar na análise de tempo de resposta sem passar nele.
 */
public final class RateMonotonicAnalyzer {

    private static final int MAX_ITERATIONS = 100_000;

    /** Resultado de uma tarefa. */
    public static final class Row {
        public final String name;
        public final int priority;              // 1 = mais alta
        public final long periodNanos;
        public final long deadlineNanos;
        public final long computationNanos;
        public final long blockingNanos;
        public final long responseNanos;        // se não cumpre, é o valor em que a iteração passou do prazo
        public final boolean meetsDeadline;
        public final double utilization;

        Row(String name, int priority, long periodNanos, long deadlineNanos, long computationNanos,
            long blockingNanos, long responseNanos, boolean meetsDeadline, double utilization) {
            this.name = name;
            this.priority = priority;
            this.periodNanos = periodNanos;
            this.deadlineNanos = deadlineNanos;
            this.computationNanos = computationNanos;
            this.blockingNanos = blockingNanos;
            this.responseNanos = responseNanos;
            this.meetsDeadline = meetsDeadline;
            this.utilization = utilization;
        }
    }

    /** Resultado do conjunto. */
    public static final class Result {
        public final List<Row> rows;
        public final double utilization;
        public final double liuLaylandBound;
        public final boolean schedulable;
        public final String conclusion;

        Result(List<Row> rows, double utilization, double liuLaylandBound, boolean schedulable, String conclusion) {
            this.rows = rows;
            this.utilization = utilization;
            this.liuLaylandBound = liuLaylandBound;
            this.schedulable = schedulable;
            this.conclusion = conclusion;
        }
    }

    public Result analyze(List<TaskSpec> tasks) {
        if (tasks == null || tasks.isEmpty()) {
            throw new IllegalArgumentException("É preciso pelo menos uma tarefa.");
        }
        List<TaskSpec> ordered = new ArrayList<>(tasks);
        ordered.sort((a, b) -> Long.compare(a.periodNanos, b.periodNanos));   // ordenação estável

        List<Row> rows = new ArrayList<>();
        double totalU = 0.0;
        boolean allMeet = true;
        Row firstFailure = null;
        for (int i = 0; i < ordered.size(); i++) {
            TaskSpec t = ordered.get(i);
            long base = t.computationNanos + t.blockingNanos;
            long w = base;
            for (int iter = 0; iter < MAX_ITERATIONS; iter++) {
                long next = base;
                for (int j = 0; j < i; j++) {
                    TaskSpec h = ordered.get(j);
                    next += ceilDiv(w + h.jitterNanos, h.periodNanos) * h.computationNanos;
                }
                if (next == w) {
                    break;                       // convergiu
                }
                w = next;
                if (w + t.jitterNanos > t.deadlineNanos) {
                    break;                       // já passou do prazo: não precisa continuar
                }
            }
            long response = w + t.jitterNanos;
            boolean meets = response <= t.deadlineNanos;
            double u = (double) t.computationNanos / t.periodNanos;
            totalU += u;
            Row row = new Row(t.name, i + 1, t.periodNanos, t.deadlineNanos, t.computationNanos,
                    t.blockingNanos, response, meets, u);
            rows.add(row);
            if (!meets) {
                allMeet = false;
                if (firstFailure == null) {
                    firstFailure = row;
                }
            }
        }

        int n = ordered.size();
        double bound = n * (Math.pow(2.0, 1.0 / n) - 1.0);
        String conclusion;
        String subject = n == 1 ? "a tarefa tem" : "as " + n + " tarefas têm";
        String countText = n == 1 ? "1 tarefa" : n + " tarefas";
        if (allMeet) {
            conclusion = String.format(Locale.US,
                    "Conjunto ESCALONÁVEL por prioridade fixa (Rate Monotonic): %s tempo de resposta "
                  + "menor ou igual ao prazo. Utilização U = %.3f%% (limite de Liu e Layland para %s: %.1f%%). %s",
                    subject, 100.0 * totalU, countText, 100.0 * bound,
                    totalU <= bound ? "Também garantido pelo teste de utilização."
                            : "Garantido pela análise de tempo de resposta; o teste de utilização é apenas suficiente.");
        } else {
            conclusion = String.format(Locale.US,
                    "Conjunto NÃO escalonável: a tarefa '%s' tem tempo de resposta %s, maior que o prazo %s. "
                  + "Utilização U = %.3f%%.",
                    firstFailure.name, format(firstFailure.responseNanos), format(firstFailure.deadlineNanos),
                    100.0 * totalU);
        }
        return new Result(rows, totalU, bound, allMeet, conclusion);
    }

    private static long ceilDiv(long a, long b) {
        return (a + b - 1) / b;
    }

    /** Formata nanossegundos em µs ou ms, conforme o tamanho. */
    public static String format(long nanos) {
        if (nanos >= 1_000_000L) {
            return String.format(Locale.US, "%.3f ms", nanos / 1e6);
        }
        return String.format(Locale.US, "%.0f µs", nanos / 1e3);
    }
}
