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

// Controlador principal: coordena regras do jogo, loops automáticos e persistência via intermediariojogo
public class ExcogitandumController {

    // Contexto aritmético de alta precisão para evitar arredondamentos precoces em números grandes
    private static final MathContext MC = new MathContext(34, RoundingMode.HALF_UP);
    private static final BigDecimal CUSTO_MINIMO_PRESTIGIO = new BigDecimal("10000");
    private static final BigDecimal MULTIPLICADOR_CPS_OFFLINE = new BigDecimal("0.25"); // 25% de eficiência offline
    private static final long LIMITE_SEGUNDOS_OFFLINE = 3_600L; // Teto de 1 hora de progresso offline

    private final intermediariojogo intermediariojogo; // Camada de acesso ao banco de dados
    private EstadoJogo estado; // Estado em memória da sessão ativa
    private ScheduledExecutorService scheduler; // Agendador de tarefas periódicas (tick CPS e autosave)

    public ExcogitandumController(intermediariojogo intermediariojogo) {
        this.intermediariojogo = intermediariojogo;
    }

    public EstadoJogo getEstado() {
        return estado;
    }

    // Tela inicial: cria o save único se ainda não existir e carrega aplicando ganho offline
    public boolean iniciarJogoNaTelaInicial(String nomeJogador) throws SQLException {
        if (nomeJogador == null || nomeJogador.isBlank()) {
            return false;
        }
        if (!intermediariojogo.existeSaveUnico()) {
            intermediariojogo.criarNovoSave(nomeJogador.trim());
        }
        return carregarEProcessarOffline();
    }

    // Carrega o save do banco, calcula progresso offline e persiste o estado atualizado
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

    // Inicia o loop de 1s para CPS e salva no banco a cada 15 segundos
    public void iniciarLoopsAutomaticos() {
        if (scheduler != null && !scheduler.isShutdown()) {
            return; // Evita criar múltiplos schedulers duplicados
        }
        scheduler = Executors.newScheduledThreadPool(1);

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

    // Para o agendador de tarefas e salva o estado atual antes de encerrar ou voltar ao menu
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

    // Multiplicador permanente de prestígio: 2^nivelPrestigio
    public BigDecimal bonusPrestigio() {
        int nivel = (estado != null) ? estado.getNivelPrestigio() : 0;
        return BigDecimal.valueOf(2).pow(Math.max(0, nivel), MC);
    }

    // Calcula o dano por clique somando multiplicadores de upgrades de clique e prestígio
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

    // Calcula o CPS total de todos os geradores com multiplicadores de CPS e prestígio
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

    // Calcula o CPS efetivo de uma única unidade do gerador informado
    public BigDecimal calcularCpsPorGerador(Gerador gerador) {
        if (gerador == null) {
            return BigDecimal.ZERO;
        }
        return gerador.getCpsBase()
                .multiply(calcularMultiplicadorCps(), MC)
                .multiply(bonusPrestigio(), MC);
    }

    // Multiplica os efeitos de todos os upgrades comprados do tipo CPS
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

    // RF03: Clique manual causa dano e gera moedas equivalentes ao dano
    public void clicarInimigo() {
        if (estado == null) {
            return;
        }
        aplicarDanoEMoedas(calcularDanoClique());
    }

    // RF04: Processa um intervalo de tempo (em segundos) de produção automática por CPS
    public void processarTickCps(BigDecimal segundos) {
        if (estado == null || segundos == null || segundos.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        BigDecimal danoCps = calcularCpsTotal().multiply(segundos, MC);
        aplicarDanoEMoedas(danoCps);
    }

    // RF08: Concede ganho e avanço reduzidos pelo tempo decorrido desde o último salvamento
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

    // RF06: Compra +1 unidade do gerador se houver moedas suficientes e salva no banco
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

    // RF07: Compra upgrade único se ainda não comprado e houver moedas suficientes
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

    // RF09: Reseta progresso atual em troca de +1 nível de prestígio permanente
    public boolean realizarPrestigio() throws SQLException {
        if (estado == null || estado.getMoedasAtuais().compareTo(CUSTO_MINIMO_PRESTIGIO) < 0) {
            return false;
        }

        estado.setNivelPrestigio(estado.getNivelPrestigio() + 1);
        estado.setMoedasAtuais(BigDecimal.ZERO);
        estado.setMoedasPorCliqueBase(BigDecimal.ONE);
        estado.setFaseAtual(1);

        // Zera quantidades de geradores e compras de upgrades
        for (Gerador g : estado.getGeradores()) {
            g.setQuantidadeAdquirida(0);
        }
        for (Upgrade up : estado.getUpgrades()) {
            up.setComprado(false);
        }

        // Reinicia o combate no alvo 1 com sua vida base
        Alvo alvo1 = estado.getCatalogoAlvos().get(1);
        estado.setAlvoAtual(alvo1);
        BigDecimal vidaBase1 = (alvo1 != null) ? alvo1.getVidaBase() : new BigDecimal("50");
        estado.setVidaMaximaEscalonada(vidaBase1);
        estado.setVidaAtual(vidaBase1);

        intermediariojogo.salvarEstadoCompleto(estado);
        return true;
    }

    // RF03, RF04 e RF05: Aplica dano, gera moedas e avança fases quando o alvo é derrotado
    private void aplicarDanoEMoedas(BigDecimal dano) {
        if (dano == null || dano.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        estado.setMoedasAtuais(estado.getMoedasAtuais().add(dano, MC));
        estado.setVidaAtual(estado.getVidaAtual().subtract(dano, MC));

        int passos = 0;
        // Limite de 500 fases por chamada evita loop infinito em picos extremos de dano
        while (estado.getVidaAtual().compareTo(BigDecimal.ZERO) <= 0 && passos < 500) {
            BigDecimal sobra = estado.getVidaAtual().abs(); // Dano excedente carrega para o próximo inimigo

            Alvo alvoAtual = estado.getAlvoAtual();
            BigDecimal recompensaBase = (alvoAtual != null)
                    ? alvoAtual.getRecompensaBaseMoedas()
                    : new BigDecimal("15");

            // Bônus de vitória escala 1.10x por fase concluída
            BigDecimal bonusVitoria = recompensaBase.multiply(
                    new BigDecimal("1.10").pow(Math.max(0, estado.getFaseAtual() - 1), MC),
                    MC
            );
            estado.setMoedasAtuais(estado.getMoedasAtuais().add(bonusVitoria, MC));

            int novaFase = estado.getFaseAtual() + 1;
            estado.setFaseAtual(novaFase);

            // Cicla entre os 6 alvos cadastrados no catálogo
            int proximoIdAlvo = ((novaFase - 1) % 6) + 1;
            Alvo proximoAlvo = estado.getCatalogoAlvos().get(proximoIdAlvo);
            estado.setAlvoAtual(proximoAlvo);

            // Vida máxima do novo alvo escala 1.15x por fase
            BigDecimal vidaBase = (proximoAlvo != null) ? proximoAlvo.getVidaBase() : new BigDecimal("50");
            BigDecimal fatorEscalamento = new BigDecimal("1.15").pow(Math.max(0, novaFase - 1), MC);
            BigDecimal novaVidaMax = vidaBase.multiply(fatorEscalamento, MC).max(BigDecimal.ONE);

            estado.setVidaMaximaEscalonada(novaVidaMax);
            estado.setVidaAtual(novaVidaMax.subtract(sobra, MC));
            passos++;
        }

        // Garante que a vida exibida não fique negativa após múltiplas derrotas rápidas
        if (estado.getVidaAtual().compareTo(BigDecimal.ZERO) < 0) {
            estado.setVidaAtual(BigDecimal.ONE);
        }
    }

    // Consulta se existe save no banco
    public boolean temSaveExistente() throws SQLException {
        return intermediariojogo.existeSaveUnico();
    }

    // Salva pendências, apaga o save no banco e limpa o estado em memória
    public void apagarSave() throws SQLException {
        encerrarESalvar();
        intermediariojogo.excluirSaveUnico();
        this.estado = null;
    }

    // Cria um novo save com o nome informado e já o carrega em memória
    public void criarSaveComNome(String nomeJogador) throws SQLException {
        intermediariojogo.criarNovoSave(nomeJogador.trim());
        carregarEProcessarOffline();
    }

    // Interrompe imediatamente os loops, limpa o estado em memória e apaga o save no banco
    public void excluirSave() throws SQLException {
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
        this.estado = null;
        intermediariojogo.excluirSaveUnico();
    }
}
