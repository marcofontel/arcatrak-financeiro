package org.arcatrak.financeiro.integration.gestor;

/** "company" do contrato no Gestor -- loja/empresa interna dele, nada a ver com Contrato.empresaId local. */
public class GestorEmpresaRef {
    private Long id;
    private String name;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
