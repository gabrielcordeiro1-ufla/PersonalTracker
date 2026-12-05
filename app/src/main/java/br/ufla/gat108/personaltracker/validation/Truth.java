package br.ufla.gat108.personaltracker.validation;

/**
 * Verdade de terreno de um ensaio, conhecida só pelo avaliador. O motor nunca a vê: ele recebe
 * apenas o AgentContext.
 */
public enum Truth {
    /** Janela real sem falha injetada: a decisão correta é não fazer nada. */
    LIMPO,
    /** Janela com salto de posição injetado: a decisão correta é emitir alerta de erro grosseiro. */
    SALTO
}
