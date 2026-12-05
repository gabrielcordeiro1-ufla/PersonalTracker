package br.ufla.gat108.personaltracker.profiling;

/**
 * Uma tarefa periódica para a análise de escalonabilidade. Tempos em nanossegundos.
 * Ci = tempo de execução; B = bloqueio máximo (tempo que uma tarefa de menor prioridade pode
 * segurar um lock de que esta precisa); J = jitter de liberação.
 */
public final class TaskSpec {

    public final String name;
    public final long periodNanos;
    public final long deadlineNanos;
    public final long computationNanos;
    public final long blockingNanos;
    public final long jitterNanos;

    public TaskSpec(String name, long periodNanos, long deadlineNanos, long computationNanos,
                    long blockingNanos, long jitterNanos) {
        if (name == null || name.isEmpty()) {
            throw new IllegalArgumentException("Tarefa sem nome.");
        }
        if (periodNanos <= 0 || deadlineNanos <= 0) {
            throw new IllegalArgumentException("Período e prazo devem ser positivos.");
        }
        if (deadlineNanos > periodNanos) {
            throw new IllegalArgumentException(
                    "Este analisador supõe prazo menor ou igual ao período (tarefa " + name + ").");
        }
        if (computationNanos < 0 || blockingNanos < 0 || jitterNanos < 0) {
            throw new IllegalArgumentException("Ci, bloqueio e jitter não podem ser negativos.");
        }
        this.name = name;
        this.periodNanos = periodNanos;
        this.deadlineNanos = deadlineNanos;
        this.computationNanos = computationNanos;
        this.blockingNanos = blockingNanos;
        this.jitterNanos = jitterNanos;
    }

    /** Prazo igual ao período e sem jitter: o caso das tarefas deste projeto. */
    public static TaskSpec implicitDeadline(String name, long periodNanos, long computationNanos, long blockingNanos) {
        return new TaskSpec(name, periodNanos, periodNanos, computationNanos, blockingNanos, 0L);
    }
}
