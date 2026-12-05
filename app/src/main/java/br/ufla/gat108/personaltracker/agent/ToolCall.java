package br.ufla.gat108.personaltracker.agent;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Chamada de ferramenta JÁ validada contra o esquema. Imutável. */
public final class ToolCall {
    public final String name;
    private final Map<String, Object> args;

    ToolCall(String name, Map<String, Object> args) {
        this.name = name;
        this.args = Collections.unmodifiableMap(new LinkedHashMap<>(args));
    }

    public Map<String, Object> args() {
        return args;
    }

    /** JSON canônico da chamada: {"tool":"...","args":{...}}. */
    public String toJson() {
        StringBuilder sb = new StringBuilder("{\"tool\":").append(MiniJson.quote(name)).append(",\"args\":{");
        boolean first = true;
        for (Map.Entry<String, Object> e : args.entrySet()) {
            sb.append(first ? "" : ",").append(MiniJson.quote(e.getKey())).append(':');
            Object v = e.getValue();
            sb.append(v instanceof Number ? MiniJson.number(((Number) v).doubleValue()) : MiniJson.quote(String.valueOf(v)));
            first = false;
        }
        return sb.append("}}").toString();
    }
}
