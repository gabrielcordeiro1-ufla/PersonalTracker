package br.ufla.gat108.personaltracker.agent;

/** A saída do motor não é uma chamada de ferramenta válida: sem JSON, ferramenta desconhecida, argumento ausente, de tipo errado ou fora da faixa. */
public class InvalidToolCallException extends Exception {
    public InvalidToolCallException(String message) {
        super(message);
    }
}
