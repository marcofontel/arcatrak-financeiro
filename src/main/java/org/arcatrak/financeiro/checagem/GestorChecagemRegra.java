package org.arcatrak.financeiro.checagem;

import org.arcatrak.financeiro.integration.ClienteDto;
import org.arcatrak.financeiro.integration.VeiculoDto;
import org.arcatrak.financeiro.integration.gestor.GestorApiException;
import org.arcatrak.financeiro.integration.gestor.GestorContrato;
import org.arcatrak.financeiro.integration.gestor.GestorParcela;
import org.arcatrak.financeiro.integration.gestor.GestorVeiculo;
import org.arcatrak.financeiro.model.GestorChecagemItem;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Regra da checagem em lote do Gestor -- copia fiel de _checarCliente e
 * _agruparPorVeiculo do GestorLoteController (arcatrak-web), que continua
 * usando a mesma regra na Consulta unitaria. Diferenca: aqui veiculo de
 * contrato fora da vigencia que nao e do cliente nao e listado.
 */
public final class GestorChecagemRegra {

    /** As duas consultas ao Gestor que a regra faz (com o controle de ritmo de quem chama). */
    public interface ConsultaGestor {
        List<GestorContrato> contratos(String documento);

        /** Parcelas vencidas do contrato (?status=vencida). */
        List<GestorParcela> parcelasVencidas(String documento, long numeroContrato);
    }

    private static final Pattern NAO_ALFANUMERICO = Pattern.compile("[^A-Za-z0-9]");
    private static final Pattern NAO_DIGITO = Pattern.compile("\\D");

    private GestorChecagemRegra() {
    }

    public static List<GestorChecagemItem> checarCliente(
            ClienteDto cliente, List<VeiculoDto> veiculosLocais, int diasAtraso, LocalDate hoje,
            ConsultaGestor gestor) {
        String documento = NAO_DIGITO.matcher(documentoCadastro(cliente)).replaceAll("");
        if (documento.isEmpty()) {
            return List.of(falha(cliente, GestorChecagemItem.REVISAR, "Cliente sem CPF/CNPJ no cadastro"));
        }
        try {
            List<GestorContrato> contratos;
            try {
                contratos = gestor.contratos(documento);
            } catch (GestorApiException e) {
                if (e.getHttpStatus() == 404) {
                    return List.of(falha(cliente, GestorChecagemItem.REVISAR, "Cliente não encontrado no Gestor"));
                }
                return List.of(falha(cliente, GestorChecagemItem.ERRO, e.getMessage()));
            }
            // Contrato cancelado ou fora da vigencia so entra com os veiculos
            // que sao do cliente aqui (placa/chassi); os outros nem sao
            // listados -- e sem nenhum, nem as parcelas sao buscadas.
            contratos = contratos.stream().filter(c -> c.getCanceledAt() == null).toList();

            List<GestorChecagemItem> resultado = new ArrayList<>();
            for (GestorContrato contrato : contratos) {
                boolean vigente = vigente(contrato, hoje);
                List<GestorVeiculo> veiculosContrato = contrato.getVehicles() == null
                        ? List.of() : contrato.getVehicles();
                if (!vigente) {
                    veiculosContrato = veiculosContrato.stream()
                            .filter(v -> veiculoLocalCorrespondente(v, veiculosLocais) != null)
                            .toList();
                    if (veiculosContrato.isEmpty()) {
                        continue;
                    }
                }
                List<GestorParcela> vencidas;
                try {
                    vencidas = gestor.parcelasVencidas(documento, contrato.getNumber()).stream()
                            .filter(p -> !p.isPaid() && "vencida".equals(p.getStatus()))
                            .toList();
                } catch (GestorApiException e) {
                    GestorChecagemItem erro = falha(cliente, GestorChecagemItem.ERRO, e.getMessage());
                    erro.setContratos(rotulo(contrato));
                    resultado.add(erro);
                    continue;
                }
                int maiorAtraso = 0;
                BigDecimal valorVencido = BigDecimal.ZERO;
                for (GestorParcela p : vencidas) {
                    if (p.getAmount() != null) {
                        valorVencido = valorVencido.add(p.getAmount());
                    }
                    if (p.getDueDate() != null) {
                        int dias = (int) ChronoUnit.DAYS.between(p.getDueDate(), hoje);
                        if (dias > maiorAtraso) {
                            maiorAtraso = dias;
                        }
                    }
                }
                boolean inadimplente = maiorAtraso > diasAtraso;

                if (veiculosContrato.isEmpty()) {
                    GestorChecagemItem item = base(cliente, contrato, vencidas.size(), maiorAtraso, valorVencido);
                    item.setSituacao(GestorChecagemItem.REVISAR);
                    item.setObservacao("Contrato sem veículo/placa no Gestor");
                    resultado.add(item);
                    continue;
                }

                for (GestorVeiculo veiculoGestor : veiculosContrato) {
                    String placa = veiculoGestor.getLicensePlate() == null
                            ? "" : veiculoGestor.getLicensePlate().trim();
                    VeiculoDto local = veiculoLocalCorrespondente(veiculoGestor, veiculosLocais);
                    boolean semPlaca = placa.isEmpty()
                            && (veiculoGestor.getChassis() == null || veiculoGestor.getChassis().trim().isEmpty());
                    String situacao;
                    String observacao = "";
                    if (semPlaca) {
                        situacao = GestorChecagemItem.REVISAR;
                        observacao = "Contrato sem placa no Gestor";
                    } else if (local == null) {
                        situacao = GestorChecagemItem.REVISAR;
                        observacao = "Placa não encontrada nos veículos do cliente";
                    } else if (!ativo(local)) {
                        situacao = inadimplente ? GestorChecagemItem.JA_BLOQUEADO : GestorChecagemItem.BLOQUEADO_EM_DIA;
                    } else {
                        situacao = inadimplente ? GestorChecagemItem.INADIMPLENTE : GestorChecagemItem.EM_DIA;
                    }
                    GestorChecagemItem item = base(cliente, contrato, vencidas.size(), maiorAtraso, valorVencido);
                    item.setSituacao(situacao);
                    item.setPlacaGestor(placa);
                    if (local != null) {
                        item.setVeiculoUid(local.getUid());
                        item.setVeiculoPlaca(local.getPlaca());
                    }
                    item.setObservacao(observacao);
                    resultado.add(item);
                }
            }
            return resultado;
        } catch (RuntimeException e) {
            return List.of(falha(cliente, GestorChecagemItem.ERRO,
                    e.getMessage() != null ? e.getMessage() : "Erro ao consultar o Gestor"));
        }
    }

    /**
     * O mesmo veiculo pode estar em mais de um contrato do Gestor; vira uma
     * linha so (o bloqueio e do veiculo): contratos juntos, vencidas e valor
     * somados, maior atraso o maior deles. Linhas sem veiculo local
     * (revisar/erro) ficam como estao.
     */
    /** Vigente = nao cancelado e sem data de fim ou fim hoje/no futuro. */
    public static boolean vigente(GestorContrato contrato, LocalDate hoje) {
        LocalDate fim = contrato.getDateEnd();
        return contrato.getCanceledAt() == null && (fim == null || !fim.isBefore(hoje));
    }

    public static List<GestorChecagemItem> agruparPorVeiculo(List<GestorChecagemItem> todas) {
        List<GestorChecagemItem> resultado = new ArrayList<>();
        Map<String, List<GestorChecagemItem>> porVeiculo = new LinkedHashMap<>();
        for (GestorChecagemItem l : todas) {
            if (l.getVeiculoUid() == null) {
                resultado.add(l);
            } else {
                porVeiculo.computeIfAbsent(l.getVeiculoUid(), k -> new ArrayList<>()).add(l);
            }
        }
        for (List<GestorChecagemItem> grupo : porVeiculo.values()) {
            if (grupo.size() == 1) {
                resultado.add(grupo.get(0));
                continue;
            }
            Set<String> situacoes = grupo.stream().map(GestorChecagemItem::getSituacao).collect(Collectors.toSet());
            GestorChecagemItem primeiro = grupo.get(0);
            GestorChecagemItem junto = new GestorChecagemItem();
            junto.setClienteUid(primeiro.getClienteUid());
            junto.setClienteNome(primeiro.getClienteNome());
            junto.setDocumento(primeiro.getDocumento());
            junto.setSituacao(situacoes.contains(GestorChecagemItem.JA_BLOQUEADO)
                    ? GestorChecagemItem.JA_BLOQUEADO
                    : situacoes.contains(GestorChecagemItem.INADIMPLENTE)
                            ? GestorChecagemItem.INADIMPLENTE
                            : situacoes.contains(GestorChecagemItem.BLOQUEADO_EM_DIA)
                                    ? GestorChecagemItem.BLOQUEADO_EM_DIA
                                    : GestorChecagemItem.EM_DIA);
            junto.setContratos(grupo.stream().map(GestorChecagemItem::getContratos).collect(Collectors.joining(", ")));
            junto.setPlacaGestor(primeiro.getPlacaGestor());
            junto.setVeiculoUid(primeiro.getVeiculoUid());
            junto.setVeiculoPlaca(primeiro.getVeiculoPlaca());
            junto.setParcelasVencidas(grupo.stream().mapToInt(GestorChecagemItem::getParcelasVencidas).sum());
            junto.setMaiorAtraso(grupo.stream().mapToInt(GestorChecagemItem::getMaiorAtraso).max().orElse(0));
            junto.setValorVencido(grupo.stream().map(GestorChecagemItem::getValorVencido)
                    .reduce(BigDecimal.ZERO, BigDecimal::add));
            junto.setObservacao("");
            resultado.add(junto);
        }
        return resultado;
    }

    /**
     * Veiculo local cuja placa ou chassi batam com o veiculo do Gestor (so
     * letras e numeros, maiusculo) -- mesma regra do
     * GestorOrigemContratoAdapter e do veiculoLocalCorrespondente do web.
     */
    static VeiculoDto veiculoLocalCorrespondente(GestorVeiculo veiculoGestor, List<VeiculoDto> veiculosLocais) {
        String placaGestor = normalizar(veiculoGestor.getLicensePlate());
        String chassiGestor = normalizar(veiculoGestor.getChassis());
        for (VeiculoDto local : veiculosLocais) {
            if (!placaGestor.isEmpty() && placaGestor.equals(normalizar(local.getPlaca()))) {
                return local;
            }
            if (!chassiGestor.isEmpty() && chassiGestor.equals(normalizar(local.getChassi()))) {
                return local;
            }
        }
        return null;
    }

    /** Sem o campo, o web considera o veiculo ativo (json['ativo'] ?? true). */
    private static boolean ativo(VeiculoDto v) {
        return v.getAtivo() == null || v.getAtivo();
    }

    static String documentoCadastro(ClienteDto c) {
        if (c.getCpf() != null && !c.getCpf().isEmpty()) {
            return c.getCpf();
        }
        return c.getCnpj() != null ? c.getCnpj() : "";
    }

    private static String normalizar(String valor) {
        return valor == null ? "" : NAO_ALFANUMERICO.matcher(valor).replaceAll("").toUpperCase();
    }

    private static String rotulo(GestorContrato c) {
        return c.getNumberFormatted() != null ? c.getNumberFormatted() : String.valueOf(c.getNumber());
    }

    private static GestorChecagemItem falha(ClienteDto cliente, String situacao, String observacao) {
        GestorChecagemItem item = new GestorChecagemItem();
        item.setClienteUid(cliente.getUid());
        item.setClienteNome(cliente.getNome());
        item.setDocumento(documentoCadastro(cliente));
        item.setSituacao(situacao);
        item.setObservacao(observacao);
        return item;
    }

    private static GestorChecagemItem base(
            ClienteDto cliente, GestorContrato contrato, int vencidas, int maiorAtraso, BigDecimal valorVencido) {
        GestorChecagemItem item = falha(cliente, null, "");
        item.setContratos(rotulo(contrato));
        item.setParcelasVencidas(vencidas);
        item.setMaiorAtraso(maiorAtraso);
        item.setValorVencido(valorVencido);
        return item;
    }
}
