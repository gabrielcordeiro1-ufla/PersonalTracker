package br.ufla.gat108.personaltracker.agent;

import java.util.Map;

/** O que fazer quando uma ferramenta é chamada, com os argumentos já validados. */
public interface ToolHandler {
    void handle(Map<String, Object> args);
}
