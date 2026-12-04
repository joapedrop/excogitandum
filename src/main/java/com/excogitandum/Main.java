package com.excogitandum;

import com.excogitandum.controller.ExcogitandumController;
import com.excogitandum.intermediario.intermediariojogo;
import com.excogitandum.view.TelainicialView;
import javax.swing.SwingUtilities;

public class Main {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            intermediariojogo intermediario = new intermediariojogo();
            ExcogitandumController controller = new ExcogitandumController(intermediario);
            TelainicialView telaInicial = new TelainicialView(controller);
            telaInicial.setVisible(true);
        });
    }
}