package org.arcatrak.financeiro.model;

import java.time.Instant;

/**
 * Uma checagem em lote do Gestor (manual pela tela ou automatica pela
 * agenda) -- ver GestorChecagemService. As contagens por situacao ficam
 * gravadas aqui no fim, pra o historico continuar mostrando o resumo
 * depois que os itens antigos forem limpos.
 */
public class GestorChecagem {

    public static final String ORIGEM_MANUAL = "manual";
    public static final String ORIGEM_AUTOMATICA = "automatica";

    public static final String STATUS_RODANDO = "rodando";
    public static final String STATUS_CONCLUIDA = "concluida";
    public static final String STATUS_CANCELADA = "cancelada";
    public static final String STATUS_INTERROMPIDA = "interrompida";
    public static final String STATUS_ERRO = "erro";

    private long id;
    private String origem;
    private String status;
    private String empresaId;
    private String usuario;
    private int diasAtraso;
    private int totalClientes;
    private int consultados;
    private int chamadasGestor;
    private int qtdInadimplente;
    private int qtdEmDia;
    private int qtdJaBloqueado;
    private int qtdBloqueadoEmDia;
    private int qtdRevisar;
    private int qtdSemContrato;
    private int qtdErro;
    private Instant iniciadaEm;
    private Instant terminadaEm;
    private String mensagem;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getOrigem() { return origem; }
    public void setOrigem(String origem) { this.origem = origem; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getEmpresaId() { return empresaId; }
    public void setEmpresaId(String empresaId) { this.empresaId = empresaId; }

    public String getUsuario() { return usuario; }
    public void setUsuario(String usuario) { this.usuario = usuario; }

    public int getDiasAtraso() { return diasAtraso; }
    public void setDiasAtraso(int diasAtraso) { this.diasAtraso = diasAtraso; }

    public int getTotalClientes() { return totalClientes; }
    public void setTotalClientes(int totalClientes) { this.totalClientes = totalClientes; }

    public int getConsultados() { return consultados; }
    public void setConsultados(int consultados) { this.consultados = consultados; }

    public int getChamadasGestor() { return chamadasGestor; }
    public void setChamadasGestor(int chamadasGestor) { this.chamadasGestor = chamadasGestor; }

    public int getQtdInadimplente() { return qtdInadimplente; }
    public void setQtdInadimplente(int qtdInadimplente) { this.qtdInadimplente = qtdInadimplente; }

    public int getQtdEmDia() { return qtdEmDia; }
    public void setQtdEmDia(int qtdEmDia) { this.qtdEmDia = qtdEmDia; }

    public int getQtdJaBloqueado() { return qtdJaBloqueado; }
    public void setQtdJaBloqueado(int qtdJaBloqueado) { this.qtdJaBloqueado = qtdJaBloqueado; }

    public int getQtdBloqueadoEmDia() { return qtdBloqueadoEmDia; }
    public void setQtdBloqueadoEmDia(int qtdBloqueadoEmDia) { this.qtdBloqueadoEmDia = qtdBloqueadoEmDia; }

    public int getQtdRevisar() { return qtdRevisar; }
    public void setQtdRevisar(int qtdRevisar) { this.qtdRevisar = qtdRevisar; }

    public int getQtdSemContrato() { return qtdSemContrato; }
    public void setQtdSemContrato(int qtdSemContrato) { this.qtdSemContrato = qtdSemContrato; }

    public int getQtdErro() { return qtdErro; }
    public void setQtdErro(int qtdErro) { this.qtdErro = qtdErro; }

    public Instant getIniciadaEm() { return iniciadaEm; }
    public void setIniciadaEm(Instant iniciadaEm) { this.iniciadaEm = iniciadaEm; }

    public Instant getTerminadaEm() { return terminadaEm; }
    public void setTerminadaEm(Instant terminadaEm) { this.terminadaEm = terminadaEm; }

    public String getMensagem() { return mensagem; }
    public void setMensagem(String mensagem) { this.mensagem = mensagem; }
}
