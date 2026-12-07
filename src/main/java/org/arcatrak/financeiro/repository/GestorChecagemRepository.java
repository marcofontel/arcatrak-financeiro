package org.arcatrak.financeiro.repository;

import org.arcatrak.financeiro.model.GestorChecagem;
import org.arcatrak.financeiro.model.GestorChecagemItem;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Checagens em lote do Gestor e os itens do resultado de cada uma (ver
 * GestorChecagemService). SQL comum a H2 e MySQL. empresaId vazio = todas
 * as empresas (admin geral).
 */
public class GestorChecagemRepository {

    private final DataSource dataSource;

    public GestorChecagemRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public long criar(GestorChecagem checagem) {
        String sql = "INSERT INTO gestor_checagem (origem, status, empresa_id, usuario, dias_atraso, iniciada_em) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, checagem.getOrigem());
            statement.setString(2, checagem.getStatus());
            statement.setString(3, checagem.getEmpresaId());
            statement.setString(4, checagem.getUsuario());
            statement.setInt(5, checagem.getDiasAtraso());
            statement.setTimestamp(6, Timestamp.from(checagem.getIniciadaEm()));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao criar checagem do Gestor", e);
        }
    }

    public void atualizarProgresso(long id, int totalClientes, int consultados, int chamadasGestor) {
        executar("UPDATE gestor_checagem SET total_clientes = ?, consultados = ?, chamadas_gestor = ? WHERE id = ?",
                totalClientes, consultados, chamadasGestor, id);
    }

    /** Fecha a checagem e grava as contagens por situacao a partir dos itens. */
    public void finalizar(long id, String status, String mensagem) {
        GestorChecagem contagens = new GestorChecagem();
        preencherContagens(id, contagens);
        executar("UPDATE gestor_checagem SET status = ?, mensagem = ?, terminada_em = ?, "
                        + "qtd_inadimplente = ?, qtd_em_dia = ?, qtd_ja_bloqueado = ?, qtd_bloqueado_em_dia = ?, "
                        + "qtd_revisar = ?, qtd_sem_contrato = ?, qtd_erro = ? WHERE id = ?",
                status, mensagem, Timestamp.from(Instant.now()),
                contagens.getQtdInadimplente(), contagens.getQtdEmDia(), contagens.getQtdJaBloqueado(),
                contagens.getQtdBloqueadoEmDia(), contagens.getQtdRevisar(), contagens.getQtdSemContrato(),
                contagens.getQtdErro(), id);
    }

    /** Checagens que estavam rodando quando o servico caiu/reiniciou. */
    public int marcarInterrompidas() {
        List<Long> ids = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT id FROM gestor_checagem WHERE status = ?")) {
            statement.setString(1, GestorChecagem.STATUS_RODANDO);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getLong(1));
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao buscar checagens em andamento", e);
        }
        for (long id : ids) {
            finalizar(id, GestorChecagem.STATUS_INTERROMPIDA, "Serviço reiniciado durante a checagem");
        }
        return ids.size();
    }

    public GestorChecagem buscar(long id) {
        List<GestorChecagem> lista = consultar("SELECT * FROM gestor_checagem WHERE id = ?", id);
        return lista.isEmpty() ? null : comContagens(lista.get(0));
    }

    /** A checagem mais recente da empresa (rodando ou nao). */
    public GestorChecagem ultima(String empresaId) {
        List<GestorChecagem> lista = listar(empresaId, 1);
        return lista.isEmpty() ? null : comContagens(lista.get(0));
    }

    public List<GestorChecagem> listar(String empresaId, int limite) {
        List<GestorChecagem> lista = empresaId.isEmpty()
                ? consultar("SELECT * FROM gestor_checagem ORDER BY id DESC LIMIT ?", limite)
                : consultar("SELECT * FROM gestor_checagem WHERE empresa_id = ? ORDER BY id DESC LIMIT ?",
                        empresaId, limite);
        lista.replaceAll(this::comContagens);
        return lista;
    }

    public void inserirItens(long checagemId, List<GestorChecagemItem> itens) {
        if (itens.isEmpty()) {
            return;
        }
        String sql = "INSERT INTO gestor_checagem_item (checagem_id, cliente_uid, cliente_nome, documento, "
                + "veiculo_uid, veiculo_placa, placa_gestor, contratos, situacao, parcelas_vencidas, "
                + "maior_atraso, valor_vencido, observacao) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (GestorChecagemItem item : itens) {
                statement.setLong(1, checagemId);
                statement.setString(2, item.getClienteUid());
                statement.setString(3, cortar(item.getClienteNome(), 255));
                statement.setString(4, cortar(item.getDocumento(), 32));
                statement.setString(5, item.getVeiculoUid());
                statement.setString(6, cortar(item.getVeiculoPlaca(), 32));
                statement.setString(7, cortar(item.getPlacaGestor(), 32));
                statement.setString(8, cortar(item.getContratos(), 500));
                statement.setString(9, item.getSituacao());
                statement.setInt(10, item.getParcelasVencidas());
                statement.setInt(11, item.getMaiorAtraso());
                statement.setBigDecimal(12, item.getValorVencido());
                statement.setString(13, cortar(item.getObservacao(), 500));
                statement.addBatch();
            }
            statement.executeBatch();
        } catch (Exception e) {
            throw new RuntimeException("Falha ao gravar itens da checagem do Gestor", e);
        }
    }

    /** Itens da checagem com id maior que [desdeId] (0 = todos), na ordem em que foram gravados. */
    public List<GestorChecagemItem> listarItens(long checagemId, long desdeId) {
        List<GestorChecagemItem> itens = new ArrayList<>();
        String sql = "SELECT * FROM gestor_checagem_item WHERE checagem_id = ? AND id > ? ORDER BY id";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, checagemId);
            statement.setLong(2, desdeId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    itens.add(mapItem(rs));
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao listar itens da checagem do Gestor", e);
        }
        return itens;
    }

    /** Grava o bloqueio/desbloqueio feito pela tela nos itens do veiculo. */
    public int registrarAcao(long checagemId, String veiculoUid, String acao, String usuario) {
        return executar("UPDATE gestor_checagem_item SET acao = ?, acao_usuario = ?, acao_em = ? "
                        + "WHERE checagem_id = ? AND veiculo_uid = ?",
                acao, usuario, Timestamp.from(Instant.now()), checagemId, veiculoUid);
    }

    /** Apaga os itens das checagens iniciadas antes de [limite]; o resumo de cada uma fica. */
    public int limparItensAntigos(Instant limite) {
        return executar("DELETE FROM gestor_checagem_item WHERE checagem_id IN "
                + "(SELECT id FROM gestor_checagem WHERE iniciada_em < ?)", Timestamp.from(limite));
    }

    /**
     * Enquanto roda, as contagens ainda nao foram gravadas na checagem --
     * calcula a partir dos itens.
     */
    private GestorChecagem comContagens(GestorChecagem checagem) {
        if (GestorChecagem.STATUS_RODANDO.equals(checagem.getStatus())) {
            preencherContagens(checagem.getId(), checagem);
        }
        return checagem;
    }

    private void preencherContagens(long checagemId, GestorChecagem destino) {
        String sql = "SELECT situacao, COUNT(*) FROM gestor_checagem_item WHERE checagem_id = ? GROUP BY situacao";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, checagemId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    int qtd = rs.getInt(2);
                    switch (rs.getString(1)) {
                        case GestorChecagemItem.INADIMPLENTE -> destino.setQtdInadimplente(qtd);
                        case GestorChecagemItem.EM_DIA -> destino.setQtdEmDia(qtd);
                        case GestorChecagemItem.JA_BLOQUEADO -> destino.setQtdJaBloqueado(qtd);
                        case GestorChecagemItem.BLOQUEADO_EM_DIA -> destino.setQtdBloqueadoEmDia(qtd);
                        case GestorChecagemItem.REVISAR -> destino.setQtdRevisar(qtd);
                        case GestorChecagemItem.SEM_CONTRATO -> destino.setQtdSemContrato(qtd);
                        case GestorChecagemItem.ERRO -> destino.setQtdErro(qtd);
                        default -> { }
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao contar itens da checagem do Gestor", e);
        }
    }

    private List<GestorChecagem> consultar(String sql, Object... parametros) {
        List<GestorChecagem> lista = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            preencher(statement, parametros);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    lista.add(map(rs));
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao consultar checagens do Gestor", e);
        }
        return lista;
    }

    private int executar(String sql, Object... parametros) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            preencher(statement, parametros);
            return statement.executeUpdate();
        } catch (Exception e) {
            throw new RuntimeException("Falha ao gravar checagem do Gestor", e);
        }
    }

    private void preencher(PreparedStatement statement, Object... parametros) throws Exception {
        for (int i = 0; i < parametros.length; i++) {
            statement.setObject(i + 1, parametros[i]);
        }
    }

    private String cortar(String valor, int max) {
        return valor == null || valor.length() <= max ? valor : valor.substring(0, max);
    }

    private GestorChecagem map(ResultSet rs) throws Exception {
        GestorChecagem c = new GestorChecagem();
        c.setId(rs.getLong("id"));
        c.setOrigem(rs.getString("origem"));
        c.setStatus(rs.getString("status"));
        c.setEmpresaId(rs.getString("empresa_id"));
        c.setUsuario(rs.getString("usuario"));
        c.setDiasAtraso(rs.getInt("dias_atraso"));
        c.setTotalClientes(rs.getInt("total_clientes"));
        c.setConsultados(rs.getInt("consultados"));
        c.setChamadasGestor(rs.getInt("chamadas_gestor"));
        c.setQtdInadimplente(rs.getInt("qtd_inadimplente"));
        c.setQtdEmDia(rs.getInt("qtd_em_dia"));
        c.setQtdJaBloqueado(rs.getInt("qtd_ja_bloqueado"));
        c.setQtdBloqueadoEmDia(rs.getInt("qtd_bloqueado_em_dia"));
        c.setQtdRevisar(rs.getInt("qtd_revisar"));
        c.setQtdSemContrato(rs.getInt("qtd_sem_contrato"));
        c.setQtdErro(rs.getInt("qtd_erro"));
        c.setIniciadaEm(instante(rs.getTimestamp("iniciada_em")));
        c.setTerminadaEm(instante(rs.getTimestamp("terminada_em")));
        c.setMensagem(rs.getString("mensagem"));
        return c;
    }

    private GestorChecagemItem mapItem(ResultSet rs) throws Exception {
        GestorChecagemItem i = new GestorChecagemItem();
        i.setId(rs.getLong("id"));
        i.setChecagemId(rs.getLong("checagem_id"));
        i.setClienteUid(rs.getString("cliente_uid"));
        i.setClienteNome(rs.getString("cliente_nome"));
        i.setDocumento(rs.getString("documento"));
        i.setVeiculoUid(rs.getString("veiculo_uid"));
        i.setVeiculoPlaca(rs.getString("veiculo_placa"));
        i.setPlacaGestor(rs.getString("placa_gestor"));
        i.setContratos(rs.getString("contratos"));
        i.setSituacao(rs.getString("situacao"));
        i.setParcelasVencidas(rs.getInt("parcelas_vencidas"));
        i.setMaiorAtraso(rs.getInt("maior_atraso"));
        BigDecimal valor = rs.getBigDecimal("valor_vencido");
        i.setValorVencido(valor != null ? valor : BigDecimal.ZERO);
        i.setObservacao(rs.getString("observacao"));
        i.setAcao(rs.getString("acao"));
        i.setAcaoUsuario(rs.getString("acao_usuario"));
        i.setAcaoEm(instante(rs.getTimestamp("acao_em")));
        return i;
    }

    private Instant instante(Timestamp t) {
        return t != null ? t.toInstant() : null;
    }
}
