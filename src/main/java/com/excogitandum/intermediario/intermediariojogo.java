package com.excogitandum.intermediario;

import com.excogitandum.conector.ExcogitandumConfig;
import com.excogitandum.model.Alvo;
import com.excogitandum.model.EstadoJogo;
import com.excogitandum.model.Gerador;
import com.excogitandum.model.Upgrade;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

// Camada de persistência (JDBC): lê e grava o estado do jogo no banco de dados
public class intermediariojogo {

    // Identificador fixo usado quando o jogo opera com um único slot de save
    private static final int SAVE_UNICO_ID = 1;

    // Verifica se já existe um save registrado no banco para o slot único
    public boolean existeSaveUnico() throws SQLException {
        String sql = "SELECT id_save FROM SLOT_SAVE WHERE id_save = ?";
        try (Connection conector = ExcogitandumConfig.getConnection();
             PreparedStatement receberParam = conector.prepareStatement(sql)) {
            receberParam.setInt(1, SAVE_UNICO_ID);
            try (ResultSet selec = receberParam.executeQuery()) {
                return selec.next();
            }
        }
    }

    // Cria um novo save do zero dentro de uma transação atômica
    public void criarNovoSave(String username) throws SQLException {
        String nomeLimpo = username.trim();

        try (Connection conector = ExcogitandumConfig.getConnection()) {
            conector.setAutoCommit(false); // Inicia transação manual
            try {
                int idUsuario = obterOuCriarUsuario(conector, nomeLimpo);

                // Garante limpeza de eventual registro anterior no mesmo slot
                String deleteSaveAntigo = "DELETE FROM SLOT_SAVE WHERE id_save = ?";
                try (PreparedStatement receberParam = conector.prepareStatement(deleteSaveAntigo)) {
                    receberParam.setInt(1, SAVE_UNICO_ID);
                    receberParam.executeUpdate();
                }

                // Insere estado inicial do jogador na fase 1
                String insertSave = """
                    INSERT INTO SLOT_SAVE (
                        id_save, id_usuario, numero_slot,
                        moedas_atuais, moedas_por_clique_base, fase_atual, nivel_prestigio
                    )
                    VALUES (?, ?, 1, '0', '1', 1, 0)
                """;
                try (PreparedStatement receberParam = conector.prepareStatement(insertSave)) {
                    receberParam.setInt(1, SAVE_UNICO_ID);
                    receberParam.setInt(2, idUsuario);
                    receberParam.executeUpdate();
                }

                inicializarGeradoresDoSave(conector);
                inicializarCombateFase1(conector);

                conector.commit(); // Confirma todas as alterações juntas
            } catch (SQLException e) {
                conector.rollback(); // Desfaz tudo em caso de erro
                throw e;
            } finally {
                conector.setAutoCommit(true);
            }
        }
    }

    // Reconstrói o objeto EstadoJogo completo a partir das tabelas do banco
    public EstadoJogo carregarEstadoCompleto() throws SQLException {
        String sql = """
            SELECT s.id_save,
                   s.id_usuario,
                   u.username,
                   s.moedas_atuais,
                   s.moedas_por_clique_base,
                   s.fase_atual,
                   s.nivel_prestigio,
                   UNIX_TIMESTAMP(s.ultimo_salvamento) AS ultimo_salvamento_epoch
            FROM SLOT_SAVE s
            JOIN USUARIO u ON u.id_usuario = s.id_usuario
            WHERE s.id_save = ?
        """;

        EstadoJogo estado = new EstadoJogo();
        try (Connection conector = ExcogitandumConfig.getConnection();
             PreparedStatement receberParam = conector.prepareStatement(sql)) {
            receberParam.setInt(1, SAVE_UNICO_ID);
            try (ResultSet selec = receberParam.executeQuery()) {
                if (!selec.next()) {
                    return null; // Nenhum save encontrado
                }
                estado.setIdSave(selec.getInt("id_save"));
                estado.setIdUsuario(selec.getInt("id_usuario"));
                estado.setNomeJogador(selec.getString("username"));
                estado.setMoedasAtuais(new BigDecimal(selec.getString("moedas_atuais")));
                estado.setMoedasPorCliqueBase(new BigDecimal(selec.getString("moedas_por_clique_base")));
                estado.setFaseAtual(selec.getInt("fase_atual"));
                estado.setNivelPrestigio(selec.getInt("nivel_prestigio"));

                // Converte timestamp UNIX em Instant para cálculo de progresso offline
                long ultimoSalvamentoEpoch = selec.getLong("ultimo_salvamento_epoch");
                estado.setUltimoSalvamento(selec.wasNull()
                        ? Instant.now()
                        : Instant.ofEpochSecond(ultimoSalvamentoEpoch));
            }

            // Carrega dados complementares usando a mesma conexão
            carregarCatalogoAlvos(conector, estado);
            estado.getGeradores().clear();
            estado.getGeradores().addAll(carregarGeradores(conector));
            estado.getUpgrades().clear();
            estado.getUpgrades().addAll(carregarUpgrades(conector));
            carregarCombateAtual(conector, estado);
        }
        return estado;
    }

    // Persiste o estado atual do jogo (save principal, geradores, upgrades e combate)
    public void salvarEstadoCompleto(EstadoJogo estado) throws SQLException {
        try (Connection conector = ExcogitandumConfig.getConnection()) {
            conector.setAutoCommit(false);
            try {
                String updateSave = """
                    UPDATE SLOT_SAVE
                    SET moedas_atuais = ?,
                        moedas_por_clique_base = ?,
                        fase_atual = ?,
                        nivel_prestigio = ?,
                        ultimo_salvamento = CURRENT_TIMESTAMP
                    WHERE id_save = ?
                """;
                try (PreparedStatement receberParam = conector.prepareStatement(updateSave)) {
                    receberParam.setString(1, estado.getMoedasAtuais().toPlainString());
                    receberParam.setString(2, estado.getMoedasPorCliqueBase().toPlainString());
                    receberParam.setInt(3, estado.getFaseAtual());
                    receberParam.setInt(4, estado.getNivelPrestigio());
                    receberParam.setInt(5, SAVE_UNICO_ID);
                    receberParam.executeUpdate();
                }

                // Atualiza quantidades de geradores em lote (upsert)
                String upsertGerador = """
                    INSERT INTO SAVE_GERADOR (id_save, id_gerador_base, quantidade_adquirida)
                    VALUES (?, ?, ?)
                    ON DUPLICATE KEY UPDATE quantidade_adquirida = VALUES(quantidade_adquirida)
                """;
                try (PreparedStatement receberParam = conector.prepareStatement(upsertGerador)) {
                    for (Gerador g : estado.getGeradores()) {
                        receberParam.setInt(1, SAVE_UNICO_ID);
                        receberParam.setInt(2, g.getIdGeradorBase());
                        receberParam.setInt(3, g.getQuantidadeAdquirida());
                        receberParam.addBatch();
                    }
                    receberParam.executeBatch();
                }

                // Sincroniza upgrades comprados: limpa os anteriores e reinsere os ativos
                String deleteUpgrades = "DELETE FROM SAVE_UPGRADE WHERE id_save = ?";
                try (PreparedStatement receberParam = conector.prepareStatement(deleteUpgrades)) {
                    receberParam.setInt(1, SAVE_UNICO_ID);
                    receberParam.executeUpdate();
                }

                String insertUpgrade = """
                    INSERT INTO SAVE_UPGRADE (id_save, id_upgrade_base)
                    VALUES (?, ?)
                """;
                try (PreparedStatement receberParam = conector.prepareStatement(insertUpgrade)) {
                    for (Upgrade up : estado.getUpgrades()) {
                        if (up.isComprado()) {
                            receberParam.setInt(1, SAVE_UNICO_ID);
                            receberParam.setInt(2, up.getIdUpgradeBase());
                            receberParam.addBatch();
                        }
                    }
                    receberParam.executeBatch();
                }

                // Salva a vida atual e escalonada do inimigo ativo
                if (estado.getAlvoAtual() != null) {
                    String upsertCombate = """
                        INSERT INTO STATUS_COMBATE (id_save, id_alvo_base, vida_atual, vida_maxima_escalonada)
                        VALUES (?, ?, ?, ?)
                        ON DUPLICATE KEY UPDATE
                            vida_atual = VALUES(vida_atual),
                            vida_maxima_escalonada = VALUES(vida_maxima_escalonada)
                    """;
                    try (PreparedStatement receberParam = conector.prepareStatement(upsertCombate)) {
                        receberParam.setInt(1, SAVE_UNICO_ID);
                        receberParam.setInt(2, estado.getAlvoAtual().getIdAlvoBase());
                        receberParam.setString(3, estado.getVidaAtual().toPlainString());
                        receberParam.setString(4, estado.getVidaMaximaEscalonada().toPlainString());
                        receberParam.executeUpdate();
                    }
                }

                conector.commit();
            } catch (SQLException e) {
                conector.rollback();
                throw e;
            } finally {
                conector.setAutoCommit(true);
            }
        }
    }

    // Cria entradas com quantidade 0 para todos os geradores cadastrados em GERADOR_BASE
    private void inicializarGeradoresDoSave(Connection conector) throws SQLException {
        String sql = """
            INSERT INTO SAVE_GERADOR (id_save, id_gerador_base, quantidade_adquirida)
            SELECT ?, id_gerador_base, 0 FROM GERADOR_BASE
        """;
        try (PreparedStatement receberParam = conector.prepareStatement(sql)) {
            receberParam.setInt(1, SAVE_UNICO_ID);
            receberParam.executeUpdate();
        }
    }

    // Configura o combate inicial contra o alvo de ID 1 na fase 1
    private void inicializarCombateFase1(Connection conector) throws SQLException {
        String vidaSql = "SELECT vida_base FROM ALVO_BASE WHERE id_alvo_base = 1";
        String vidaBase = "50"; // Valor padrão caso o alvo 1 não exista na tabela
        try (PreparedStatement receberParam = conector.prepareStatement(vidaSql);
             ResultSet selec = receberParam.executeQuery()) {
            if (selec.next()) {
                vidaBase = selec.getString("vida_base");
            }
        }

        String insertCombate = """
            INSERT INTO STATUS_COMBATE (id_save, id_alvo_base, vida_atual, vida_maxima_escalonada)
            VALUES (?, 1, ?, ?)
            ON DUPLICATE KEY UPDATE
                vida_atual = VALUES(vida_atual),
                vida_maxima_escalonada = VALUES(vida_maxima_escalonada)
        """;
        try (PreparedStatement receberParam = conector.prepareStatement(insertCombate)) {
            receberParam.setInt(1, SAVE_UNICO_ID);
            receberParam.setString(2, vidaBase);
            receberParam.setString(3, vidaBase);
            receberParam.executeUpdate();
        }
    }

    // Carrega todos os inimigos/alvos base e indexa por id_alvo_base no mapa do EstadoJogo
    private void carregarCatalogoAlvos(Connection conector, EstadoJogo estado) throws SQLException {
        estado.getCatalogoAlvos().clear();
        String sql = """
            SELECT id_alvo_base, nome, tipo_alvo, vida_base, recompensa_base_moedas, caminho_sprite
            FROM ALVO_BASE
            ORDER BY id_alvo_base
        """;
        try (PreparedStatement receberParam = conector.prepareStatement(sql);
             ResultSet selec = receberParam.executeQuery()) {
            while (selec.next()) {
                Alvo alvo = new Alvo(
                        selec.getInt("id_alvo_base"),
                        selec.getString("nome"),
                        selec.getString("tipo_alvo"),
                        new BigDecimal(selec.getString("vida_base")),
                        new BigDecimal(selec.getString("recompensa_base_moedas")),
                        selec.getString("caminho_sprite")
                );
                estado.getCatalogoAlvos().put(alvo.getIdAlvoBase(), alvo);
            }
        }
    }

    // Mescla o catálogo de geradores com as quantidades adquiridas no save atual
    private List<Gerador> carregarGeradores(Connection conector) throws SQLException {
        List<Gerador> lista = new ArrayList<>();
        String sql = """
            SELECT gb.id_gerador_base,
                   gb.nome,
                   gb.custo_inicial,
                   gb.cps_base,
                   COALESCE(sg.quantidade_adquirida, 0) AS quantidade_adquirida
            FROM GERADOR_BASE gb
            LEFT JOIN SAVE_GERADOR sg
                   ON sg.id_gerador_base = gb.id_gerador_base
                  AND sg.id_save = ?
            ORDER BY gb.id_gerador_base
        """;
        try (PreparedStatement receberParam = conector.prepareStatement(sql)) {
            receberParam.setInt(1, SAVE_UNICO_ID);
            try (ResultSet selec = receberParam.executeQuery()) {
                while (selec.next()) {
                    lista.add(new Gerador(
                            selec.getInt("id_gerador_base"),
                            selec.getString("nome"),
                            new BigDecimal(selec.getString("custo_inicial")),
                            new BigDecimal(selec.getString("cps_base")),
                            selec.getInt("quantidade_adquirida")
                    ));
                }
            }
        }
        return lista;
    }

    // Mescla o catálogo de upgrades com o status de compra do save atual
    private List<Upgrade> carregarUpgrades(Connection conector) throws SQLException {
        List<Upgrade> lista = new ArrayList<>();
        String sql = """
            SELECT ub.id_upgrade_base,
                   ub.nome,
                   ub.descricao,
                   ub.custo,
                   ub.tipo_efeito,
                   ub.multiplicador,
                   CASE WHEN su.id_upgrade_base IS NOT NULL THEN 1 ELSE 0 END AS comprado
            FROM UPGRADE_BASE ub
            LEFT JOIN SAVE_UPGRADE su
                   ON su.id_upgrade_base = ub.id_upgrade_base
                  AND su.id_save = ?
            ORDER BY ub.id_upgrade_base
        """;
        try (PreparedStatement receberParam = conector.prepareStatement(sql)) {
            receberParam.setInt(1, SAVE_UNICO_ID);
            try (ResultSet selec = receberParam.executeQuery()) {
                while (selec.next()) {
                    lista.add(new Upgrade(
                            selec.getInt("id_upgrade_base"),
                            selec.getString("nome"),
                            selec.getString("descricao"),
                            new BigDecimal(selec.getString("custo")),
                            selec.getString("tipo_efeito"),
                            selec.getBigDecimal("multiplicador"),
                            selec.getInt("comprado") == 1
                    ));
                }
            }
        }
        return lista;
    }

    // Seleciona o alvo da fase atual (ciclo de 6 alvos) e carrega ou inicializa sua vida
    private void carregarCombateAtual(Connection conector, EstadoJogo estado) throws SQLException {
        int idAlvo = ((estado.getFaseAtual() - 1) % 6) + 1;
        Alvo alvo = estado.getCatalogoAlvos().get(idAlvo);
        estado.setAlvoAtual(alvo);

        BigDecimal vidaPadrao = (alvo != null) ? alvo.getVidaBase() : new BigDecimal("50");

        String sql = """
            SELECT vida_atual, vida_maxima_escalonada
            FROM STATUS_COMBATE
            WHERE id_save = ? AND id_alvo_base = ?
        """;
        try (PreparedStatement receberParam = conector.prepareStatement(sql)) {
            receberParam.setInt(1, SAVE_UNICO_ID);
            receberParam.setInt(2, idAlvo);
            try (ResultSet selec = receberParam.executeQuery()) {
                if (selec.next()) {
                    estado.setVidaAtual(new BigDecimal(selec.getString("vida_atual")));
                    estado.setVidaMaximaEscalonada(new BigDecimal(selec.getString("vida_maxima_escalonada")));
                    return;
                }
            }
        }

        // Caso ainda não haja registro de combate para esse alvo, usa a vida base padrão
        estado.setVidaMaximaEscalonada(vidaPadrao);
        estado.setVidaAtual(vidaPadrao);
    }

    // Retorna o id_usuario existente para o username ou insere um novo e devolve a chave gerada
    private int obterOuCriarUsuario(Connection conector, String username) throws SQLException {
        String selectSql = "SELECT id_usuario FROM USUARIO WHERE username = ?";
        try (PreparedStatement receberParam = conector.prepareStatement(selectSql)) {
            receberParam.setString(1, username);
            try (ResultSet selec = receberParam.executeQuery()) {
                if (selec.next()) {
                    return selec.getInt("id_usuario");
                }
            }
        }

        String insertSql = "INSERT INTO USUARIO (username) VALUES (?)";
        try (PreparedStatement receberParam = conector.prepareStatement(insertSql, PreparedStatement.RETURN_GENERATED_KEYS)) {
            receberParam.setString(1, username);
            receberParam.executeUpdate();
            try (ResultSet keys = receberParam.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("Não foi possível criar o usuário.");
    }

    // Remove o save único e todas as tabelas filhas vinculadas a ele em ordem segura
    public void excluirSaveUnico() throws SQLException {
        try (Connection conector = ExcogitandumConfig.getConnection()) {
            conector.setAutoCommit(false);
            try {
                String[] deletes = {
                    "DELETE FROM STATUS_COMBATE WHERE id_save = ?",
                    "DELETE FROM SAVE_GERADOR WHERE id_save = ?",
                    "DELETE FROM SAVE_UPGRADE WHERE id_save = ?",
                    "DELETE FROM SLOT_SAVE WHERE id_save = ?"
                };
                for (String sql : deletes) {
                    try (PreparedStatement receberParam = conector.prepareStatement(sql)) {
                        receberParam.setInt(1, SAVE_UNICO_ID);
                        receberParam.executeUpdate();
                    }
                }
                conector.commit();
            } catch (SQLException e) {
                conector.rollback();
                throw e;
            } finally {
                conector.setAutoCommit(true);
            }
        }
    }
}
