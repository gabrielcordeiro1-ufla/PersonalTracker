package br.ufla.gat108.personaltracker.agent;

/**
 * Motor de decisão atrás de uma interface: o agente é código nosso e o motor é peça substituível.
 * Devolve TEXTO (idealmente um JSON de chamada de ferramenta); quem valida é o OutputValidator,
 * tanto para o RuleEngine quanto para um modelo.
 */
public interface InferenceEngine {
    String name();

    String infer(AgentContext context) throws Exception;
}
