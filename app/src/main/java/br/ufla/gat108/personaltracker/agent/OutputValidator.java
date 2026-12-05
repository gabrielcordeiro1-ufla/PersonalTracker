package br.ufla.gat108.personaltracker.agent;

import java.util.Collections;
import java.util.Map;

/**
 * Valida a saída bruta de um motor. Modelos pequenos erram o formato (texto em volta do JSON, JSON
 * truncado, ferramenta inventada), então: extrai o trecho entre a primeira chave de abertura e a
 * última de fechamento, lê o JSON, exige {"tool": texto, "args": objeto} e valida contra o catálogo.
 * Qualquer falha vira InvalidToolCallException, que o agente conta e trata com recuo seguro.
 */
public final class OutputValidator {

    @SuppressWarnings("unchecked")
    public ToolCall validate(String raw, ToolRegistry registry) throws InvalidToolCallException {
        if (raw == null || raw.trim().isEmpty()) {
            throw new InvalidToolCallException("saída vazia");
        }
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        if (start < 0 || end < start) {
            throw new InvalidToolCallException("sem JSON na saída");
        }
        Object parsed;
        try {
            parsed = MiniJson.parse(raw.substring(start, end + 1));
        } catch (IllegalArgumentException e) {
            throw new InvalidToolCallException("JSON malformado: " + e.getMessage());
        }
        if (!(parsed instanceof Map)) {
            throw new InvalidToolCallException("o JSON não é um objeto");
        }
        Map<String, Object> root = (Map<String, Object>) parsed;
        for (String key : root.keySet()) {
            if (!key.equals("tool") && !key.equals("args")) {
                throw new InvalidToolCallException("campo não previsto: " + key);
            }
        }
        Object tool = root.get("tool");
        if (!(tool instanceof String)) {
            throw new InvalidToolCallException("campo 'tool' ausente ou não é texto");
        }
        Object args = root.get("args");
        Map<String, Object> argMap;
        if (args == null) {
            argMap = Collections.emptyMap();
        } else if (args instanceof Map) {
            argMap = (Map<String, Object>) args;
        } else {
            throw new InvalidToolCallException("campo 'args' não é um objeto");
        }
        return registry.validate((String) tool, argMap);
    }
}
