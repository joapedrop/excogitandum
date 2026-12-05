package com.excogitandum.view;

import com.excogitandum.controller.ExcogitandumController;
import com.excogitandum.model.Alvo;
import com.excogitandum.model.EstadoJogo;
import com.excogitandum.model.Gerador;
import com.excogitandum.model.Upgrade;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URL;
import java.sql.SQLException;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingConstants;
import javax.swing.Timer;

public class TelajogoView extends JFrame {

    private final ExcogitandumController controller;

    // Cabeçalho
    private JLabel lblCabecalhoStats;

    // Aba Batalha
    private JLabel lblNomeRaridadeAlvo;
    private JProgressBar barraVidaAlvo;
    private JButton btnInimigoSprite;
    private String spriteCarregadoAtual = "";

    // Aba Melhorias
    private JPanel painelListaLoja;

    // Aba Prestígio
    private JLabel lblInfoPrestigio;
    private JButton btnFazerPrestigio;

    // Timer visual da UI (atualiza barra de vida e moedas na tela a cada 200ms)
    private Timer timerInterface;

    public TelajogoView(ExcogitandumController controller) {
        this.controller = controller;

        setTitle("");
        setSize(760, 560);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        // Salva automaticamente se fechar no "X" da janela
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                controller.encerrarESalvar();
                dispose();
                System.exit(0);
            }
        });

        // Topo com status gerais
        lblCabecalhoStats = new JLabel("", SwingConstants.CENTER);
        lblCabecalhoStats.setFont(new Font("SansSerif", Font.BOLD, 14));
        lblCabecalhoStats.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        add(lblCabecalhoStats, BorderLayout.NORTH);

        // Abas principais
        JTabbedPane abas = new JTabbedPane();
        abas.addTab("Batalha", criarAbaBatalha());
        abas.addTab("Upgrades & Geradores", criarAbaLoja());
        abas.addTab("Prestígio", criarAbaPrestigio());
        abas.addTab("Voltar ao Início", criarAbaVoltar());

        add(abas, BorderLayout.CENTER);

        reconstruirLoja();
        atualizarTela();

        timerInterface = new Timer(200, e -> atualizarTela());
        timerInterface.start();
    }

    private JPanel criarAbaBatalha() {
        JPanel painel = new JPanel(new BorderLayout(10, 15));
        painel.setBorder(BorderFactory.createEmptyBorder(20, 40, 20, 40));

        // Topo do inimigo: Nome + Raridade em cima, Barra de vida logo abaixo
        JPanel painelTopoInimigo = new JPanel();
        painelTopoInimigo.setLayout(new BoxLayout(painelTopoInimigo, BoxLayout.Y_AXIS));

        lblNomeRaridadeAlvo = new JLabel("Inimigo [COMUM]");
        lblNomeRaridadeAlvo.setFont(new Font("Serif", Font.BOLD, 20));
        lblNomeRaridadeAlvo.setAlignmentX(CENTER_ALIGNMENT);

        barraVidaAlvo = new JProgressBar(0, 1000);
        barraVidaAlvo.setStringPainted(true);
        barraVidaAlvo.setForeground(new Color(180, 35, 35));
        barraVidaAlvo.setPreferredSize(new Dimension(450, 28));
        barraVidaAlvo.setMaximumSize(new Dimension(500, 28));
        barraVidaAlvo.setAlignmentX(CENTER_ALIGNMENT);

        painelTopoInimigo.add(lblNomeRaridadeAlvo);
        painelTopoInimigo.add(Box.createVerticalStrut(8));
        painelTopoInimigo.add(barraVidaAlvo);

        painel.add(painelTopoInimigo, BorderLayout.NORTH);

        // Centro: Botão com o sprite do inimigo
        JPanel painelCentroSprite = new JPanel(new GridBagLayout());
        btnInimigoSprite = new JButton("CLIQUE PARA ATACAR!");
        btnInimigoSprite.setPreferredSize(new Dimension(260, 260));
        btnInimigoSprite.setFocusPainted(false);
        btnInimigoSprite.setHorizontalTextPosition(SwingConstants.CENTER);
        btnInimigoSprite.setVerticalTextPosition(SwingConstants.BOTTOM);

        btnInimigoSprite.addActionListener(e -> {
            controller.clicarInimigo();
            atualizarTela();
        });

        painelCentroSprite.add(btnInimigoSprite);
        painel.add(painelCentroSprite, BorderLayout.CENTER);

        return painel;
    }

    private JScrollPane criarAbaLoja() {
        painelListaLoja = new JPanel();
        painelListaLoja.setLayout(new BoxLayout(painelListaLoja, BoxLayout.Y_AXIS));
        painelListaLoja.setBorder(BorderFactory.createEmptyBorder(10, 15, 10, 15));
        return new JScrollPane(painelListaLoja);
    }

    private JPanel criarAbaPrestigio() {
        JPanel painel = new JPanel();
        painel.setLayout(new BoxLayout(painel, BoxLayout.Y_AXIS));
        painel.setBorder(BorderFactory.createEmptyBorder(40, 30, 40, 30));

        lblInfoPrestigio = new JLabel("", SwingConstants.CENTER);
        lblInfoPrestigio.setFont(new Font("SansSerif", Font.PLAIN, 16));
        lblInfoPrestigio.setAlignmentX(CENTER_ALIGNMENT);

        btnFazerPrestigio = new JButton("Ascender (Requer 10.000 moedas)");
        btnFazerPrestigio.setAlignmentX(CENTER_ALIGNMENT);
        btnFazerPrestigio.addActionListener(e -> {
            try {
                if (controller.realizarPrestigio()) {
                    JOptionPane.showMessageDialog(this,
                            "Ascensão concluída! Seu multiplicador permanente aumentou.");
                    reconstruirLoja();
                    atualizarTela();
                } else {
                    JOptionPane.showMessageDialog(this,
                            "Moedas insuficientes para realizar o Prestígio (mínimo: 10.000).",
                            "Aviso", JOptionPane.WARNING_MESSAGE);
                }
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "Erro ao salvar prestígio: " + ex.getMessage(),
                        "Erro", JOptionPane.ERROR_MESSAGE);
            }
        });

        painel.add(lblInfoPrestigio);
        painel.add(Box.createVerticalStrut(25));
        painel.add(btnFazerPrestigio);
        return painel;
    }

    private JPanel criarAbaVoltar() {
        // Aba contendo exclusivamente o botão de voltar à tela inicial
        JPanel painel = new JPanel(new GridBagLayout());
        JButton btnVoltarInicio = new JButton("Salvar e Voltar para Tela Inicial");
        btnVoltarInicio.setPreferredSize(new Dimension(260, 45));

        btnVoltarInicio.addActionListener(e -> {
            if (timerInterface != null) {
                timerInterface.stop();
            }
            // Verifica/executa o último salvamento no banco antes de voltar
            controller.encerrarESalvar();

            TelainicialView telaInicial = new TelainicialView(controller);
            telaInicial.setVisible(true);
            dispose();
        });

        painel.add(btnVoltarInicio);
        return painel;
    }

    private void reconstruirLoja() {
        painelListaLoja.removeAll();
        EstadoJogo estado = controller.getEstado();
        if (estado == null) {
            return;
        }

        JLabel tituloGeradores = new JLabel("=== GERADORES DE CPS ===");
        tituloGeradores.setFont(new Font("SansSerif", Font.BOLD, 14));
        painelListaLoja.add(tituloGeradores);
        painelListaLoja.add(Box.createVerticalStrut(8));

        for (Gerador g : estado.getGeradores()) {
            JPanel linha = new JPanel(new BorderLayout(10, 5));
            linha.setMaximumSize(new Dimension(680, 45));
            linha.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));

            JLabel info = new JLabel(String.format("%s (Qtd: %d | +%s CPS cada)",
                    g.getNome(), g.getQuantidadeAdquirida(),
                    controller.calcularCpsPorGerador(g).stripTrailingZeros().toPlainString()));
            JButton btnComprar = new JButton("Comprar (" + g.calcularPrecoAtual().toPlainString() + " moedas)");

            btnComprar.addActionListener(e -> {
                try {
                    if (controller.comprarGerador(g.getIdGeradorBase())) {
                        reconstruirLoja();
                        atualizarTela();
                    } else {
                        JOptionPane.showMessageDialog(this, "Moedas insuficientes!");
                    }
                } catch (SQLException ex) {
                    JOptionPane.showMessageDialog(this, "Erro ao comprar gerador: " + ex.getMessage());
                }
            });

            linha.add(info, BorderLayout.CENTER);
            linha.add(btnComprar, BorderLayout.EAST);
            painelListaLoja.add(linha);
        }

        painelListaLoja.add(Box.createVerticalStrut(18));
        JLabel tituloUpgrades = new JLabel("=== UPGRADES EXCLUSIVOS ===");
        tituloUpgrades.setFont(new Font("SansSerif", Font.BOLD, 14));
        painelListaLoja.add(tituloUpgrades);
        painelListaLoja.add(Box.createVerticalStrut(8));

        for (Upgrade up : estado.getUpgrades()) {
            JPanel linha = new JPanel(new BorderLayout(10, 5));
            linha.setMaximumSize(new Dimension(680, 45));
            linha.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));

            JLabel info = new JLabel(String.format("%s - %s (x%s %s)",
                    up.getNome(), up.getDescricao(),
                    up.getMultiplicador().toPlainString(), up.getTipoEfeito()));

            JButton btnComprar = new JButton(up.isComprado()
                    ? "COMPRADO"
                    : "Comprar (" + up.getCusto().toPlainString() + " moedas)");
            btnComprar.setEnabled(!up.isComprado());

            btnComprar.addActionListener(e -> {
                try {
                    if (controller.comprarUpgrade(up.getIdUpgradeBase())) {
                        reconstruirLoja();
                        atualizarTela();
                    } else {
                        JOptionPane.showMessageDialog(this, "Moedas insuficientes!");
                    }
                } catch (SQLException ex) {
                    JOptionPane.showMessageDialog(this, "Erro ao comprar upgrade: " + ex.getMessage());
                }
            });

            linha.add(info, BorderLayout.CENTER);
            linha.add(btnComprar, BorderLayout.EAST);
            painelListaLoja.add(linha);
        }

        painelListaLoja.revalidate();
        painelListaLoja.repaint();
    }

    private void atualizarTela() {
        EstadoJogo estado = controller.getEstado();
        if (estado == null) {
            return;
        }

        String moedasFmt = estado.getMoedasAtuais().setScale(1, RoundingMode.DOWN).toPlainString();
        String cliqueFmt = controller.calcularDanoClique().setScale(1, RoundingMode.DOWN).toPlainString();
        String cpsFmt = controller.calcularCpsTotal().setScale(1, RoundingMode.DOWN).toPlainString();

        lblCabecalhoStats.setText(String.format(
                "Herói: %s  |  Moedas: %s  |  Dano/Clique: %s  |  CPS: %s  |  Fase: %d",
                estado.getNomeJogador(), moedasFmt, cliqueFmt, cpsFmt, estado.getFaseAtual()
        ));

        // Atualiza nome, raridade, barra de vida e sprite do inimigo
        Alvo alvo = estado.getAlvoAtual();
        String nomeAlvo = (alvo != null) ? alvo.getNome() : "Inimigo";
        String raridadeAlvo = (alvo != null) ? alvo.getTipoAlvo() : "COMUM";
        lblNomeRaridadeAlvo.setText(nomeAlvo + " [" + raridadeAlvo + "]");

        BigDecimal vidaAtual = estado.getVidaAtual().max(BigDecimal.ZERO);
        BigDecimal vidaMax = estado.getVidaMaximaEscalonada().max(BigDecimal.ONE);

        int permil = vidaAtual
                .multiply(new BigDecimal("1000"))
                .divide(vidaMax, 0, RoundingMode.DOWN)
                .intValue();
        barraVidaAlvo.setValue(Math.max(0, Math.min(1000, permil)));
        barraVidaAlvo.setString(
                vidaAtual.setScale(0, RoundingMode.CEILING).toPlainString()
                + " / "
                + vidaMax.setScale(0, RoundingMode.CEILING).toPlainString()
                + " HP"
        );

        atualizarSpriteInimigo(alvo);

        // Atualiza aba de Prestígio
        String multPrestigioFmt = controller.bonusPrestigio().setScale(2, RoundingMode.HALF_UP).toPlainString();
        lblInfoPrestigio.setText(String.format(
                "<html><center>Prestígios realizados: <b>%d</b><br><br>"
                + "Multiplicador permanente atual: <b>%sx</b></center></html>",
                estado.getNivelPrestigio(), multPrestigioFmt
        ));
    }

    private void atualizarSpriteInimigo(Alvo alvo) {
        String caminho = (alvo != null && alvo.getCaminhoSprite() != null)
                ? alvo.getCaminhoSprite()
                : "";

        if (caminho.equals(spriteCarregadoAtual)) {
            return;
        }
        spriteCarregadoAtual = caminho;

        if (!caminho.isBlank()) {
            String pathNormalizado = caminho.startsWith("/") ? caminho : "/" + caminho;
            URL urlImagem = getClass().getResource(pathNormalizado);
            if (urlImagem != null) {
                ImageIcon iconOriginal = new ImageIcon(urlImagem);
                Image imgRedimensionada = iconOriginal.getImage()
                        .getScaledInstance(190, 190, Image.SCALE_SMOOTH);
                btnInimigoSprite.setIcon(new ImageIcon(imgRedimensionada));
                btnInimigoSprite.setText("");
                return;
            }
        }

        // Fallback visual quando o caminho da imagem estiver vazio ou não existir.
        btnInimigoSprite.setIcon(null);
        btnInimigoSprite.setText(alvo != null ? "Atacar " + alvo.getNome() : "Atacar Inimigo");
    }
}