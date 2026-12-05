package br.ufla.gat108.personaltracker.agent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Catálogo de ferramentas: é o ÚNICO caminho pelo qual um motor (regras ou modelo) influencia o
 * sistema. Valida o nome e os argumentos contra o esquema antes de qualquer execução.
 */
public final class ToolRegistry {

    private static final class Entry {
        final ToolSpec spec;
        final ToolHandler handler;

        Entry(ToolSpec spec, ToolHandler handler) {
            this.spec = spec;
            this.handler = handler;
        }
    }

    private final Map<String, Entry> tools = new LinkedHashMap<>();

    public ToolRegistry register(ToolSpec spec, ToolHandler handler) {
        if (tools.containsKey(spec.name)) {
            throw new IllegalArgumentException("Ferramenta já registrada: " + spec.name);
        }
        tools.put(spec.name, new Entry(spec, handler));
        return this;
    }

    public boolean has(String name) {
        return tools.containsKey(name);
    }

    public List<ToolSpec> catalog() {
        List<ToolSpec> list = new ArrayList<>();
        for (Entry e : tools.values()) {
            list.add(e.spec);
        }
        return list;
    }

    /** Catálogo em texto, uma ferramenta por linha, com o esquema dos argumentos. */
    public String describe() {
        StringBuilder sb = new StringBuilder();
        for (Entry e : tools.values()) {
            sb.append(e.spec.describe()).append('\n');
        }
        return sb.toString();
    }

    /** Valida nome e argumentos. Não aceita argumento ausente, a mais, de tipo errado ou fora da faixa. */
    public ToolCall validate(String toolName, Map<String, Object> args) throws InvalidToolCallException {
        Entry entry = tools.get(toolName);
        if (entry == null) {
            throw new InvalidToolCallException("ferramenta desconhecida: " + toolName);
        }
        Map<String, Object> clean = new LinkedHashMap<>();
        for (ToolSpec.Param p : entry.spec.params()) {
            if (!args.containsKey(p.name) || args.get(p.name) == null) {
                throw new InvalidToolCallException("argumento ausente: " + p.name);
            }
            clean.put(p.name, check(p, args.get(p.name)));
        }
        for (String given : args.keySet()) {
            if (!clean.containsKey(given)) {
                throw new InvalidToolCallException("argumento não previsto: " + given);
            }
        }
        return new ToolCall(toolName, clean);
    }

    /** Executa uma chamada já validada. Exceções do tratador sobem para quem chamou. */
    public void execute(ToolCall call) {
        Entry entry = tools.get(call.name);
        if (entry == null) {
            throw new IllegalArgumentException("Ferramenta desconhecida: " + call.name);
        }
        entry.handler.handle(call.args());
    }

    private static Object check(ToolSpec.Param p, Object value) throws InvalidToolCallException {
        switch (p.type) {
            case STRING:
                if (!(value instanceof String)) {
                    throw new InvalidToolCallException("tipo errado em " + p.name + ": esperava texto");
                }
                String s = (String) value;
                if (s.isEmpty() || s.length() > p.maxLength) {
                    throw new InvalidToolCallException(p.name + " com tamanho inválido (1 a " + p.maxLength + ")");
                }
                return s;
            case NUMBER:
            case INTEGER:
                if (!(value instanceof Number)) {
                    throw new InvalidToolCallException("tipo errado em " + p.name + ": esperava número");
                }
                double d = ((Number) value).doubleValue();
                if (p.type == ToolSpec.Type.INTEGER && d != Math.rint(d)) {
                    throw new InvalidToolCallException(p.name + " deveria ser inteiro");
                }
                if (d < p.min || d > p.max) {
                    throw new InvalidToolCallException(p.name + " fora da faixa [" + MiniJson.number(p.min) + ", "
                            + MiniJson.number(p.max) + "]: " + MiniJson.number(d));
                }
                return p.type == ToolSpec.Type.INTEGER ? (Object) Integer.valueOf((int) d) : (Object) Double.valueOf(d);
            default:
                if (!(value instanceof String) || !p.allowed.contains(value)) {
                    throw new InvalidToolCallException(p.name + " deve ser um de " + p.allowed);
                }
                return value;
        }
    }
}
