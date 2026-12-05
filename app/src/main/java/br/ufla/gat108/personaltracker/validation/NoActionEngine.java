package br.ufla.gat108.personaltracker.validation;

import br.ufla.gat108.personaltracker.agent.AgentContext;
import br.ufla.gat108.personaltracker.agent.AgentTools;
import br.ufla.gat108.personaltracker.agent.InferenceEngine;

/**
 * CONTROLE NEGATIVO do ensaio cego: um motor que sempre responde "nenhuma_acao". Serve para
 * provar que o protocolo consegue distinguir um motor ruim de um bom. Não é candidato a nada.
 */
public final class NoActionEngine implements InferenceEngine {
    @Override
    public String name() {
        return "controle (sempre nenhuma_acao)";
    }

    @Override
    public String infer(AgentContext context) {
        return "{\"tool\":\"" + AgentTools.NOOP + "\",\"args\":{}}";
    }
}
