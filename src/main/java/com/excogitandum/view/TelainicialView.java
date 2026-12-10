package com.excogitandum.view;

import com.excogitandum.controller.ExcogitandumController;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.sql.SQLException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

// Tela inicial do jogo (menu de save/novo jogo) usando Java Swing
public class TelainicialView extends JFrame {

    private final ExcogitandumController controller; // Intermediário entre a interface (View) e as regras/banco
    private final JPanel painelBotoes; // Contêiner onde os botões de ação são adicionados dinamicamente
    private final JLabel lblStatusSave; // Exibe o status atual do save ou mensagens de consulta

    public TelainicialView(ExcogitandumController controller) {
        this.controller = controller;

        // Configurações básicas da janela principal
        setTitle("EXCOGITANDUM");
        setSize(480, 280);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE); // Encerra a JVM ao fechar a janela
        setLocationRelativeTo(null); // Centraliza na tela
        setLayout(new BorderLayout(15, 15)); // Divide a tela em Norte, Sul, Leste, Oeste e Centro com espaçamento de 15px

        // Título no topo da janela
        JLabel lblTitulo = new JLabel("EXCOGITANDUM", SwingConstants.CENTER);
        lblTitulo.setFont(new Font("Serif", Font.BOLD, 26));
        lblTitulo.setBorder(BorderFactory.createEmptyBorder(25, 10, 5, 10));
        add(lblTitulo, BorderLayout.NORTH);

        // Mensagem de status do save no centro
        lblStatusSave = new JLabel("", SwingConstants.CENTER);
        lblStatusSave.setFont(new Font("SansSerif", Font.PLAIN, 14));
        add(lblStatusSave, BorderLayout.CENTER);

        // Painel inferior para os botões
        painelBotoes = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 20));
        add(painelBotoes, BorderLayout.SOUTH);

        // Carrega os botões conforme exista ou não um save no banco
        atualizarBotoesSave();
    }

    // Consulta se há save existente e monta os botões correspondentes
    private void atualizarBotoesSave() {
        painelBotoes.removeAll(); // Remove botões antigos antes de recriar
        try {
            if (controller.temSaveExistente()) {
                lblStatusSave.setText("Save do jogador encontrado! Pronto para continuar sua jornada?");

                JButton btnContinuar = new JButton("Continuar Jogando");
                JButton btnApagar = new JButton("Apagar Save");

                // Registra as ações de clique usando expressões lambda
                btnContinuar.addActionListener(e -> continuarJogo());
                btnApagar.addActionListener(e -> confirmarExclusaoSave());

                painelBotoes.add(btnContinuar);
                painelBotoes.add(btnApagar);
            } else {
                lblStatusSave.setText("Nenhum save ativo encontrado.");

                JButton btnNovoSave = new JButton("Criar Novo Save");
                btnNovoSave.addActionListener(e -> criarNovoSaveComDialog());
                painelBotoes.add(btnNovoSave);
            }
        } catch (SQLException ex) {
            // Falha ao consultar o banco de dados
            lblStatusSave.setText("Erro ao consultar banco de dados.");
            JOptionPane.showMessageDialog(this, "Erro no banco: " + ex.getMessage(),
                    "Erro", JOptionPane.ERROR_MESSAGE);
        }

        // Atualiza o layout e redesenha o painel após alterar os componentes
        painelBotoes.revalidate();
        painelBotoes.repaint();
    }

    // Solicita o nome do herói e inicia um novo save
    private void criarNovoSaveComDialog() {
        String nome = JOptionPane.showInputDialog(
                this,
                "Digite o nome do seu herói:",
                "Novo Save",
                JOptionPane.QUESTION_MESSAGE
        );

        if (nome == null) {
            return; // Usuário clicou em Cancelar ou fechou o diálogo
        }
        if (nome.isBlank()) {
            // Impede nomes vazios ou apenas com espaços
            JOptionPane.showMessageDialog(this, "O nome não pode ficar em branco!",
                    "Aviso", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            // Envia o nome sem espaços nas extremidades para criar o save e iniciar
            if (controller.iniciarJogoNaTelaInicial(nome.trim())) {
                abrirTelaJogo();
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Erro ao criar save: " + ex.getMessage(),
                    "Erro", JOptionPane.ERROR_MESSAGE);
        }
    }

    // Carrega o save existente e abre a tela principal do jogo
    private void continuarJogo() {
        try {
            if (controller.carregarEProcessarOffline()) {
                abrirTelaJogo();
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Erro ao carregar save: " + ex.getMessage(),
                    "Erro", JOptionPane.ERROR_MESSAGE);
        }
    }

    // Pede confirmação antes de excluir o save permanentemente
    private void confirmarExclusaoSave() {
        int opcao = JOptionPane.showConfirmDialog(
                this,
                "Tem certeza que deseja excluir permanentemente seu save?",
                "Confirmar Exclusão",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (opcao == JOptionPane.YES_OPTION) {
            try {
                controller.apagarSave();
                JOptionPane.showMessageDialog(this, "Save apagado com sucesso.");
                atualizarBotoesSave(); // Atualiza a tela para o estado sem save
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "Erro ao apagar save: " + ex.getMessage(),
                        "Erro", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    // Inicia os loops do jogo, abre TelajogoView e fecha a tela inicial
    private void abrirTelaJogo() {
        controller.iniciarLoopsAutomaticos();
        TelajogoView telaJogo = new TelajogoView(controller);
        telaJogo.setVisible(true);
        dispose(); // Libera esta janela da memória/tela
    }
}
