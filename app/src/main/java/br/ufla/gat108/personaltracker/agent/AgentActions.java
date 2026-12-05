package br.ufla.gat108.personaltracker.agent;

/** O que as ferramentas do agente fazem no sistema. Implementada por AgentState e, no app, pelos componentes da camada 1. */
public interface AgentActions {
    void emitAlert(String type, String reason);

    /** Reconfigura a camada 1: limiar do detector de erro grosseiro. */
    void setThreshold(double value);

    /** Reconfigura a camada 1: período de amostragem, em milissegundos. */
    void setSamplingPeriodMs(int ms);

    void abstain(String reason);
}
