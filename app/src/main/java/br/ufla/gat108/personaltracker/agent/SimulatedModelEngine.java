package br.ufla.gat108.personaltracker.agent;

import java.util.Random;

/**
 * SIMULAÇÃO de um modelo de linguagem pequeno, para exercitar o agente enquanto o LocalEngine real
 * não existe. Decide como o RuleEngine, mas com o comportamento típico de um modelo compacto:
 * envolve o JSON em texto solto e, com uma probabilidade dada e semente fixa, erra o formato
 * (sem JSON, JSON truncado, ferramenta inventada, argumento fora da faixa, de tipo errado ou ausente).
 * NÃO é um modelo: os números que ele produz não valem como resultado de modelo no relatório.
 */
public final class SimulatedModelEngine implements InferenceEngine {

    private final RuleEngine base = new RuleEngine();
    private final Random random;
    private final double invalidProbability;
    private final long delayMillis;

    public SimulatedModelEngine(long seed, double invalidProbability, long delayMillis) {
        if (!(invalidProbability >= 0.0 && invalidProbability <= 1.0) || delayMillis < 0) {
            throw new IllegalArgumentException("Probabilidade em [0, 1] e atraso não negativo.");
        }
        this.random = new Random(seed);
        this.invalidProbability = invalidProbability;
        this.delayMillis = delayMillis;
    }

    @Override
    public String name() {
        return "modelo (simulado)";
    }

    @Override
    public synchronized String infer(AgentContext context) throws Exception {
        if (delayMillis > 0) {
            Thread.sleep(delayMillis);
        }
        String good = base.infer(context);
        if (random.nextDouble() >= invalidProbability) {
            return "Claro! Segue a decisão:\n```json\n" + good + "\n```";
        }
        switch (random.nextInt(6)) {
            case 0: return "Não tenho certeza do que fazer com esses dados.";
            case 1: return good.substring(0, Math.max(1, (int) (good.length() * 0.6)));
            case 2: return "{\"tool\":\"reiniciar_aparelho\",\"args\":{}}";
            case 3: return "{\"tool\":\"" + AgentTools.THRESHOLD + "\",\"args\":{\"valor\":99}}";
            case 4: return "{\"tool\":\"" + AgentTools.THRESHOLD + "\",\"args\":{\"valor\":\"alto\"}}";
            default: return "{\"tool\":\"" + AgentTools.ALERT + "\",\"args\":{\"tipo\":\"ERRO_GROSSEIRO\"}}";
        }
    }
}
