package br.ufla.gat108.personaltracker.agent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Esquema de uma ferramenta: nome, descrição e parâmetros tipados. Imutável depois de montado. */
public final class ToolSpec {

    public enum Type { STRING, NUMBER, INTEGER, ENUM }

    /** Um parâmetro obrigatório da ferramenta. */
    public static final class Param {
        public final String name;
        public final Type type;
        public final double min;              // NUMBER e INTEGER
        public final double max;
        public final int maxLength;           // STRING
        public final List<String> allowed;    // ENUM

        private Param(String name, Type type, double min, double max, int maxLength, List<String> allowed) {
            this.name = name;
            this.type = type;
            this.min = min;
            this.max = max;
            this.maxLength = maxLength;
            this.allowed = allowed;
        }

        public static Param string(String name, int maxLength) {
            return new Param(name, Type.STRING, 0, 0, maxLength, Collections.<String>emptyList());
        }

        public static Param number(String name, double min, double max) {
            return new Param(name, Type.NUMBER, min, max, 0, Collections.<String>emptyList());
        }

        public static Param integer(String name, int min, int max) {
            return new Param(name, Type.INTEGER, min, max, 0, Collections.<String>emptyList());
        }

        public static Param enumOf(String name, String... allowed) {
            return new Param(name, Type.ENUM, 0, 0, 0, Collections.unmodifiableList(Arrays.asList(allowed)));
        }

        String describe() {
            switch (type) {
                case STRING: return name + ": texto, até " + maxLength + " caracteres";
                case NUMBER: return String.format(Locale.US, "%s: número em [%s, %s]", name, MiniJson.number(min), MiniJson.number(max));
                case INTEGER: return String.format(Locale.US, "%s: inteiro em [%s, %s]", name, MiniJson.number(min), MiniJson.number(max));
                default: return name + ": um de " + allowed;
            }
        }
    }

    public final String name;
    public final String description;
    private final List<Param> params = new ArrayList<>();

    private ToolSpec(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public static ToolSpec named(String name, String description) {
        if (name == null || name.isEmpty()) {
            throw new IllegalArgumentException("Ferramenta sem nome.");
        }
        return new ToolSpec(name, description);
    }

    public ToolSpec param(Param p) {
        params.add(p);
        return this;
    }

    public List<Param> params() {
        return Collections.unmodifiableList(params);
    }

    /** Uma linha de catálogo com o esquema. */
    public String describe() {
        StringBuilder sb = new StringBuilder(name).append(": ").append(description);
        if (params.isEmpty()) {
            sb.append(" (sem argumentos)");
        } else {
            sb.append(" | argumentos: ");
            for (int i = 0; i < params.size(); i++) {
                sb.append(i > 0 ? "; " : "").append(params.get(i).describe());
            }
        }
        return sb.toString();
    }
}
