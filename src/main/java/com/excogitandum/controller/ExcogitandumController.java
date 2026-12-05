package com.excogitandum.controller;

import com.excogitandum.intermediario.intermediariojogo;
import com.excogitandum.model.Alvo;
import com.excogitandum.model.EstadoJogo;
import com.excogitandum.model.Gerador;
import com.excogitandum.model.Upgrade;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ExcogitandumController {

    private static final MathContext MC = new MathContext(34, RoundingMode.HALF_UP);
    private static final BigDecimal CUSTO_MINIMO_PRESTIGIO = new BigDecimal("10000");
    private static final BigDecimal MULTIPLICADOR_CPS_OFFLINE = new BigDecimal("0.25");
    private static final long LIMITE_SEGUNDOS_OFFLINE = 3_600L;

    private final intermediariojogo intermediariojogo;
    private EstadoJogo estado;
    private ScheduledExecutorService scheduler;

    public ExcogitandumController(intermediariojogo intermediariojogo) {
        this.intermediariojogo = intermediariojogo;
    }

    public EstadoJogo getEstado() {
        return estado;
    }

    // Tela inicial: cadastra/cria o save único se ainda não existir e carrega com ganho offline
    public boolean iniciarJogoNaTelaInicial(String nomeJogador) throws SQLException {
        if (nomeJogador == null || nomeJogador.isBlank()) {
            return false;
        }
        if (!intermediariojogo.existeSaveUnico()) {
            intermediariojogo.criarNovoSave(nomeJogador.trim());
        }
        return carregarEProcessarOffline();
    }

    // Carrega direto se já houver save único no MySQL
    public boolean carregarEProcessarOffline() throws SQLException {
        EstadoJogo carregado = intermediariojogo.carregarEstadoCompleto();
        if (carregado == null) {
            return false;
        }
        this.estado = carregado;
        processarOffline(Instant.now());
        intermediariojogo.salvarEstadoCompleto(this.estado);
        return true;
    }

    public void iniciarLoopsAutomaticos() {
        if (scheduler != null && !scheduler.isShutdown()) {
            return;
        }
        scheduler = Executors.newScheduledThreadPool(1);

        // Tick de CPS a cada 1 segundo (dano + moedas) e autosave a cada 15s
        final int[] ticksParaSalvar = {0};
        scheduler.scheduleAtFixedRate(() -> {
            try {
                if (estado != null) {
                    processarTickCps(BigDecimal.ONE);
                    ticksParaSalvar[0]++;
                    if (ticksParaSalvar[0] >= 15) {
                        ticksParaSalvar[0] = 0;
                        intermediariojogo.salvarEstadoCompleto(estado);
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, 1, 1, TimeUnit.SECONDS);
    }

    public void encerrarESalvar() {
        if (scheduler != null) {
            scheduler.shutdown();
        }
        if (estado != null) {
            try {
                intermediariojogo.salvarEstadoCompleto(estado);
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    public BigDecimal bonusPrestigio() {
        int nivel = (estado != null) ? estado.getNivelPrestigio() : 0;
        return BigDecimal.valueOf(2).pow(Math.max(0, nivel), MC);
    }

    public BigDecimal calcularDanoClique() {
        if (estado == null) {
            return BigDecimal.ONE;
        }
        BigDecimal multClique = BigDecimal.ONE;
        for (Upgrade up : estado.getUpgrades()) {
            if (up.isComprado() && ("DANO_CLIQUE".equalsIgnoreCase(up.getTipoEfeito())
                    || "CLIQUE".equalsIgnoreCase(up.getTipoEfeito()))) {
                multClique = multClique.multiply(up.getMultiplicador(), MC);
            }
        }
        return estado.getMoedasPorCliqueBase()
                .multiply(multClique, MC)
                .multiply(bonusPrestigio(), MC);
    }

    public BigDecimal calcularCpsTotal() {
        if (estado == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal cpsBruto = BigDecimal.ZERO;
        for (Gerador g : estado.getGeradores()) {
            BigDecimal contribuicao = g.getCpsBase()
                    .multiply(BigDecimal.valueOf(g.getQuantidadeAdquirida()), MC);
            cpsBruto = cpsBruto.add(contribuicao, MC);
        }

        return cpsBruto.multiply(calcularMultiplicadorCps(), MC)
                .multiply(bonusPrestigio(), MC);
    }

    public BigDecimal calcularCpsPorGerador(Gerador gerador) {
        if (gerador == null) {
            return BigDecimal.ZERO;
        }
        return gerador.getCpsBase()
                .multiply(calcularMultiplicadorCps(), MC)
                .multiply(bonusPrestigio(), MC);
    }

    private BigDecimal calcularMultiplicadorCps() {
        BigDecimal multCps = BigDecimal.ONE;
        if (estado != null) {
            for (Upgrade up : estado.getUpgrades()) {
                if (up.isComprado() && "CPS".equalsIgnoreCase(up.getTipoEfeito())) {
                    multCps = multCps.multiply(up.getMultiplicador(), MC);
                }
            }
        }
        return multCps;
    }

    // RF03: Clique manual -> dano + moedas equivalentes ao dano
    public void clicarInimigo() {
        if (estado == null) {
            return;
        }
        aplicarDanoEMoedas(calcularDanoClique());
    }

    // RF04: Ciclo do CPS -> dano + moedas a cada ciclo
    public void processarTickCps(BigDecimal segundos) {
        if (estado == null || segundos == null || segundos.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        BigDecimal danoCps = calcularCpsTotal().multiply(segundos, MC);
        aplicarDanoEMoedas(danoCps);
    }

    // RF08: Ganho e progresso offline ao carregar o save
    public void processarOffline(Instant agora) {
        if (estado == null) {
            return;
        }
        Instant ultimo = estado.getUltimoSalvamento();
        if (ultimo != null) {
            long segundos = Duration.between(ultimo, agora).getSeconds();
            if (segundos > 0) {
                long segundosEfetivos = Math.min(segundos, LIMITE_SEGUNDOS_OFFLINE);
                BigDecimal segundosComReducao = BigDecimal.valueOf(segundosEfetivos)
                        .multiply(MULTIPLICADOR_CPS_OFFLINE, MC);
                processarTickCps(segundosComReducao);
            }
        }
        estado.setUltimoSalvamento(agora);
    }

    // RF06: Compra de gerador e persistência imediata
    public boolean comprarGerador(int idGeradorBase) throws SQLException {
        if (estado == null) {
            return false;
        }
        for (Gerador g : estado.getGeradores()) {
            if (g.getIdGeradorBase() == idGeradorBase) {
                BigDecimal preco = g.calcularPrecoAtual();
                if (estado.getMoedasAtuais().compareTo(preco) < 0) {
                    return false;
                }
                estado.setMoedasAtuais(estado.getMoedasAtuais().subtract(preco, MC));
                g.setQuantidadeAdquirida(g.getQuantidadeAdquirida() + 1);
                intermediariojogo.salvarEstadoCompleto(estado);
                return true;
            }
        }
        return false;
    }

    // RF07: Compra de upgrade exclusivo e persistência imediata
    public boolean comprarUpgrade(int idUpgradeBase) throws SQLException {
        if (estado == null) {
            return false;
        }
        for (Upgrade up : estado.getUpgrades()) {
            if (up.getIdUpgradeBase() == idUpgradeBase) {
                if (up.isComprado() || estado.getMoedasAtuais().compareTo(up.getCusto()) < 0) {
                    return false;
                }
                estado.setMoedasAtuais(estado.getMoedasAtuais().subtract(up.getCusto(), MC));
                up.setComprado(true);
                intermediariojogo.salvarEstadoCompleto(estado);
                return true;
            }
        }
        return false;
    }

    // RF09: Prestígio
    public boolean realizarPrestigio() throws SQLException {
        if (estado == null || estado.getMoedasAtuais().compareTo(CUSTO_MINIMO_PRESTIGIO) < 0) {
            return false;
        }

        estado.setNivelPrestigio(estado.getNivelPrestigio() + 1);
        estado.setMoedasAtuais(BigDecimal.ZERO);
        estado.setMoedasPorCliqueBase(BigDecimal.ONE);
        estado.setFaseAtual(1);

        for (Gerador g : estado.getGeradores()) {
            g.setQuantidadeAdquirida(0);
        }
        for (Upgrade up : estado.getUpgrades()) {
            up.setComprado(false);
        }

        Alvo alvo1 = estado.getCatalogoAlvos().get(1);
        estado.setAlvoAtual(alvo1);
        BigDecimal vidaBase1 = (alvo1 != null) ? alvo1.getVidaBase() : new BigDecimal("50");
        estado.setVidaMaximaEscalonada(vidaBase1);
        estado.setVidaAtual(vidaBase1);

        intermediariojogo.salvarEstadoCompleto(estado);
        return true;
    }

    // RF03, RF04 e RF05: Aplica dano, converte em moedas e avança fase se vida <= 0
    private void aplicarDanoEMoedas(BigDecimal dano) {
        if (dano == null || dano.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        estado.setMoedasAtuais(estado.getMoedasAtuais().add(dano, MC));
        estado.setVidaAtual(estado.getVidaAtual().subtract(dano, MC));

        int passos = 0;
        while (estado.getVidaAtual().compareTo(BigDecimal.ZERO) <= 0 && passos < 500) {
            BigDecimal sobra = estado.getVidaAtual().abs();

            Alvo alvoAtual = estado.getAlvoAtual();
            BigDecimal recompensaBase = (alvoAtual != null)
                    ? alvoAtual.getRecompensaBaseMoedas()
                    : new BigDecimal("15");

            BigDecimal bonusVitoria = recompensaBase.multiply(
                    new BigDecimal("1.10").pow(Math.max(0, estado.getFaseAtual() - 1), MC),
                    MC
            );
            estado.setMoedasAtuais(estado.getMoedasAtuais().add(bonusVitoria, MC));

            int novaFase = estado.getFaseAtual() + 1;
            estado.setFaseAtual(novaFase);

            int proximoIdAlvo = ((novaFase - 1) % 6) + 1;
            Alvo proximoAlvo = estado.getCatalogoAlvos().get(proximoIdAlvo);
            estado.setAlvoAtual(proximoAlvo);

            BigDecimal vidaBase = (proximoAlvo != null) ? proximoAlvo.getVidaBase() : new BigDecimal("50");
            BigDecimal fatorEscalamento = new BigDecimal("1.15").pow(Math.max(0, novaFase - 1), MC);
            BigDecimal novaVidaMax = vidaBase.multiply(fatorEscalamento, MC).max(BigDecimal.ONE);

            estado.setVidaMaximaEscalonada(novaVidaMax);
            estado.setVidaAtual(novaVidaMax.subtract(sobra, MC));
            passos++;
        }

        if (estado.getVidaAtual().compareTo(BigDecimal.ZERO) < 0) {
            estado.setVidaAtual(BigDecimal.ONE);
        }
    }

    
public boolean temSaveExistente() throws SQLException {
    return intermediariojogo.existeSaveUnico();
}

public void apagarSave() throws SQLException {
    encerrarESalvar();
    intermediariojogo.excluirSaveUnico();
    this.estado = null;
}

public void criarSaveComNome(String nomeJogador) throws SQLException {
    intermediariojogo.criarNovoSave(nomeJogador.trim());
    carregarEProcessarOffline();
}

public void excluirSave() throws SQLException {
    if (scheduler != null) {
        scheduler.shutdownNow();
        scheduler = null;
    }
    this.estado = null;
    intermediariojogo.excluirSaveUnico();
}
}