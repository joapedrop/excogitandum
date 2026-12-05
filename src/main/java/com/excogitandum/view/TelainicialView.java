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

public class TelainicialView extends JFrame {

    private final ExcogitandumController controller;
    private final JPanel painelBotoes;
    private final JLabel lblStatusSave;

    public TelainicialView(ExcogitandumController controller) {
        this.controller = controller;

        setTitle("EXCOGITANDUM");
        setSize(480, 280);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(15, 15));

        JLabel lblTitulo = new JLabel("EXCOGITANDUM", SwingConstants.CENTER);
        lblTitulo.setFont(new Font("Serif", Font.BOLD, 26));
        lblTitulo.setBorder(BorderFactory.createEmptyBorder(25, 10, 5, 10));
        add(lblTitulo, BorderLayout.NORTH);

        lblStatusSave = new JLabel("", SwingConstants.CENTER);
        lblStatusSave.setFont(new Font("SansSerif", Font.PLAIN, 14));
        add(lblStatusSave, BorderLayout.CENTER);

        painelBotoes = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 20));
        add(painelBotoes, BorderLayout.SOUTH);

        atualizarBotoesSave();
    }

    private void atualizarBotoesSave() {
        painelBotoes.removeAll();
        try {
            if (controller.temSaveExistente()) {
                lblStatusSave.setText("Save do jogador encontrado! Pronto para continuar sua jornada?");

                JButton btnContinuar = new JButton("Continuar Jogando");
                JButton btnApagar = new JButton("Apagar Save");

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
            lblStatusSave.setText("Erro ao consultar banco de dados.");
            JOptionPane.showMessageDialog(this, "Erro no banco: " + ex.getMessage(),
                    "Erro", JOptionPane.ERROR_MESSAGE);
        }

        painelBotoes.revalidate();
        painelBotoes.repaint();
    }

    private void criarNovoSaveComDialog() {
        String nome = JOptionPane.showInputDialog(
                this,
                "Digite o nome do seu herói:",
                "Novo Save",
                JOptionPane.QUESTION_MESSAGE
        );

        if (nome == null) {
            return; // Usuário cancelou
        }
        if (nome.isBlank()) {
            JOptionPane.showMessageDialog(this, "O nome não pode ficar em branco!",
                    "Aviso", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            if (controller.iniciarJogoNaTelaInicial(nome.trim())) {
                abrirTelaJogo();
            }
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Erro ao criar save: " + ex.getMessage(),
                    "Erro", JOptionPane.ERROR_MESSAGE);
        }
    }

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
                atualizarBotoesSave();
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "Erro ao apagar save: " + ex.getMessage(),
                        "Erro", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void abrirTelaJogo() {
        controller.iniciarLoopsAutomaticos();
        TelajogoView telaJogo = new TelajogoView(controller);
        telaJogo.setVisible(true);
        dispose();
    }
}