package org.arcatrak.financeiro.integration.gestor;

/**
 * Erro devolvido pela API do Gestor (corpo {"error":{"code","message"}}) ou
 * sintetizado por GestorClient quando a resposta nao bate com esse formato
 * (ver "Respostas fora do formato padrao" na documentacao: rota inexistente
 * devolve {"success":false,...}, falha antes de chegar na API devolve
 * {"Api":"Gestor Finance API","Error":"Access denied..."}).
 */
public class GestorApiException extends RuntimeException {

    private final int httpStatus;
    private final String code;

    public GestorApiException(int httpStatus, String code, String message) {
        super(message);
        this.httpStatus = httpStatus;
        this.code = code;
    }

    public int getHttpStatus() { return httpStatus; }
    public String getCode() { return code; }
}
