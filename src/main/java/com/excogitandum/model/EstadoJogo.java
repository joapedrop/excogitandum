package com.excogitandum.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EstadoJogo {

    private int idSave = 1;
    private int idUsuario;
    private String nomeJogador;
    private BigDecimal moedasAtuais = BigDecimal.ZERO;
    private BigDecimal moedasPorCliqueBase = BigDecimal.ONE;
    private int faseAtual = 1;
    private int nivelPrestigio = 0;
    private Instant ultimoSalvamento = Instant.now();

    private Alvo alvoAtual;
    private BigDecimal vidaAtual = new BigDecimal("50");
    private BigDecimal vidaMaximaEscalonada = new BigDecimal("50");

    private final List<Gerador> geradores = new ArrayList<>();
    private final List<Upgrade> upgrades = new ArrayList<>();
    private final Map<Integer, Alvo> catalogoAlvos = new HashMap<>();

    public int getIdSave() {
        return idSave;
    }

    public void setIdSave(int idSave) {
        this.idSave = idSave;
    }

    public int getIdUsuario() {
        return idUsuario;
    }

    public void setIdUsuario(int idUsuario) {
        this.idUsuario = idUsuario;
    }

    public String getNomeJogador() {
        return nomeJogador;
    }

    public void setNomeJogador(String nomeJogador) {
        this.nomeJogador = nomeJogador;
    }

    public BigDecimal getMoedasAtuais() {
        return moedasAtuais;
    }

    public void setMoedasAtuais(BigDecimal moedasAtuais) {
        this.moedasAtuais = moedasAtuais;
    }

    public BigDecimal getMoedasPorCliqueBase() {
        return moedasPorCliqueBase;
    }

    public void setMoedasPorCliqueBase(BigDecimal moedasPorCliqueBase) {
        this.moedasPorCliqueBase = moedasPorCliqueBase;
    }

    public int getFaseAtual() {
        return faseAtual;
    }

    public void setFaseAtual(int faseAtual) {
        this.faseAtual = faseAtual;
    }

    public int getNivelPrestigio() {
        return nivelPrestigio;
    }

    public void setNivelPrestigio(int nivelPrestigio) {
        this.nivelPrestigio = nivelPrestigio;
    }

    public Instant getUltimoSalvamento() {
        return ultimoSalvamento;
    }

    public void setUltimoSalvamento(Instant ultimoSalvamento) {
        this.ultimoSalvamento = ultimoSalvamento;
    }

    public Alvo getAlvoAtual() {
        return alvoAtual;
    }

    public void setAlvoAtual(Alvo alvoAtual) {
        this.alvoAtual = alvoAtual;
    }

    public BigDecimal getVidaAtual() {
        return vidaAtual;
    }

    public void setVidaAtual(BigDecimal vidaAtual) {
        this.vidaAtual = vidaAtual;
    }

    public BigDecimal getVidaMaximaEscalonada() {
        return vidaMaximaEscalonada;
    }

    public void setVidaMaximaEscalonada(BigDecimal vidaMaximaEscalonada) {
        this.vidaMaximaEscalonada = vidaMaximaEscalonada;
    }

    public List<Gerador> getGeradores() {
        return geradores;
    }

    public List<Upgrade> getUpgrades() {
        return upgrades;
    }

    public Map<Integer, Alvo> getCatalogoAlvos() {
        return catalogoAlvos;
    }
}