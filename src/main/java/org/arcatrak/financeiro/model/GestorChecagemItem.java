package org.arcatrak.financeiro.model;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Uma linha do resultado de uma checagem em lote: um veiculo local (somando
 * os contratos do Gestor em que ele aparece) ou o cliente/contrato quando
 * nao deu pra chegar num veiculo local -- mesma linha que a tela mostrava
 * (LinhaLoteGestor no arcatrak-web). situacao usa os mesmos nomes do enum
 * SituacaoLote do web (inadimplente, emDia, jaBloqueado, ...).
 */
public class GestorChecagemItem {

    public static final String INADIMPLENTE = "inadimplente";
    public static final String EM_DIA = "emDia";
    public static final String JA_BLOQUEADO = "jaBloqueado";
    public static final String BLOQUEADO_EM_DIA = "bloqueadoEmDia";
    public static final String REVISAR = "revisar";
    public static final String SEM_CONTRATO = "semContrato";
    public static final String ERRO = "erro";

    private long id;
    private long checagemId;
    private String clienteUid;
    private String clienteNome;
    private String documento;
    private String veiculoUid;
    private String veiculoPlaca;
    private String placaGestor;
    private String contratos;
    private String situacao;
    private int parcelasVencidas;
    private int maiorAtraso;
    private BigDecimal valorVencido = BigDecimal.ZERO;
    private String observacao;
    private String acao;
    private String acaoUsuario;
    private Instant acaoEm;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getChecagemId() { return checagemId; }
    public void setChecagemId(long checagemId) { this.checagemId = checagemId; }

    public String getClienteUid() { return clienteUid; }
    public void setClienteUid(String clienteUid) { this.clienteUid = clienteUid; }

    public String getClienteNome() { return clienteNome; }
    public void setClienteNome(String clienteNome) { this.clienteNome = clienteNome; }

    public String getDocumento() { return documento; }
    public void setDocumento(String documento) { this.documento = documento; }

    public String getVeiculoUid() { return veiculoUid; }
    public void setVeiculoUid(String veiculoUid) { this.veiculoUid = veiculoUid; }

    public String getVeiculoPlaca() { return veiculoPlaca; }
    public void setVeiculoPlaca(String veiculoPlaca) { this.veiculoPlaca = veiculoPlaca; }

    public String getPlacaGestor() { return placaGestor; }
    public void setPlacaGestor(String placaGestor) { this.placaGestor = placaGestor; }

    public String getContratos() { return contratos; }
    public void setContratos(String contratos) { this.contratos = contratos; }

    public String getSituacao() { return situacao; }
    public void setSituacao(String situacao) { this.situacao = situacao; }

    public int getParcelasVencidas() { return parcelasVencidas; }
    public void setParcelasVencidas(int parcelasVencidas) { this.parcelasVencidas = parcelasVencidas; }

    public int getMaiorAtraso() { return maiorAtraso; }
    public void setMaiorAtraso(int maiorAtraso) { this.maiorAtraso = maiorAtraso; }

    public BigDecimal getValorVencido() { return valorVencido; }
    public void setValorVencido(BigDecimal valorVencido) { this.valorVencido = valorVencido; }

    public String getObservacao() { return observacao; }
    public void setObservacao(String observacao) { this.observacao = observacao; }

    public String getAcao() { return acao; }
    public void setAcao(String acao) { this.acao = acao; }

    public String getAcaoUsuario() { return acaoUsuario; }
    public void setAcaoUsuario(String acaoUsuario) { this.acaoUsuario = acaoUsuario; }

    public Instant getAcaoEm() { return acaoEm; }
    public void setAcaoEm(Instant acaoEm) { this.acaoEm = acaoEm; }
}
