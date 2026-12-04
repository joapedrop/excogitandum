package com.excogitandum;

import com.excogitandum.controller.ExcogitandumController;
import com.excogitandum.conector.ExcogitandumConfig;
import com.excogitandum.view.TelaInicialView;
import javax.swing.SwingUtilities;

public class Main {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            ExcogitandumConfig config = new ExcogitandumConfig();
            ExcogitandumController controller = new ExcogitandumController(config);
            TelaInicialView telaInicial = new TelaInicialView(controller);
            telaInicial.setVisible(true);
        });
    }
}