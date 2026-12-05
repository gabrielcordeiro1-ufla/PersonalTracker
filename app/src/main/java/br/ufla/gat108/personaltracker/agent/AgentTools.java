package br.ufla.gat108.personaltracker.agent;

/** O catálogo de ferramentas do agente, com o esquema de cada uma. */
public final class AgentTools {

    public static final String ALERT = "emitir_alerta";
    public static final String THRESHOLD = "ajustar_limiar";
    public static final String PERIOD = "ajustar_periodo_amostragem";
    public static final String ABSTAIN = "declarar_evidencia_insuficiente";
    public static final String NOOP = "nenhuma_acao";

    public static final double MIN_THRESHOLD = 2.5;
    public static final double MAX_THRESHOLD = 6.0;
    public static final int MIN_PERIOD_MS = 500;
    public static final int MAX_PERIOD_MS = 5000;

    private AgentTools() {
    }

    public static ToolRegistry registry(AgentActions actions) {
        return new ToolRegistry()
                .register(ToolSpec.named(ALERT, "avisa o usuário de um problema nas leituras")
                                .param(ToolSpec.Param.enumOf("tipo", "ERRO_GROSSEIRO", "ACURACIA_DEGRADADA"))
                                .param(ToolSpec.Param.string("motivo", 120)),
                        args -> actions.emitAlert((String) args.get("tipo"), (String) args.get("motivo")))
                .register(ToolSpec.named(THRESHOLD, "reconfigura o limiar do detector de erro grosseiro")
                                .param(ToolSpec.Param.number("valor", MIN_THRESHOLD, MAX_THRESHOLD)),
                        args -> actions.setThreshold(((Number) args.get("valor")).doubleValue()))
                .register(ToolSpec.named(PERIOD, "reconfigura o período de amostragem da aquisição")
                                .param(ToolSpec.Param.integer("ms", MIN_PERIOD_MS, MAX_PERIOD_MS)),
                        args -> actions.setSamplingPeriodMs(((Number) args.get("ms")).intValue()))
                .register(ToolSpec.named(ABSTAIN, "declara que a evidência não basta para decidir (abstenção)")
                                .param(ToolSpec.Param.string("motivo", 120)),
                        args -> actions.abstain((String) args.get("motivo")))
                .register(ToolSpec.named(NOOP, "não fazer nada neste ciclo"), args -> { });
    }
}
