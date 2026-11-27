package com.excogitandum.model;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

public class Gerador {

    private static final MathContext MC = new MathContext(34, RoundingMode.HALF_UP);

    private int idGeradorBase;
    private String nome;
    private BigDecimal custoInicial;
    private BigDecimal cpsBase;
    private int quantidadeAdquirida;

    public Gerador() {
    }

    public Gerador(int idGeradorBase, String nome, BigDecimal custoInicial, BigDecimal cpsBase, int quantidadeAdquirida) {
        this.idGeradorBase = idGeradorBase;
        this.nome = nome;
        this.custoInicial = custoInicial;
        this.cpsBase = cpsBase;
        this.quantidadeAdquirida = quantidadeAdquirida;
    }

    public BigDecimal calcularPrecoAtual() {
        BigDecimal base = (custoInicial != null) ? custoInicial : BigDecimal.ONE;
        BigDecimal fator = new BigDecimal("1.15").pow(Math.max(0, quantidadeAdquirida), MC);
        return base.multiply(fator, MC).setScale(0, RoundingMode.CEILING);
    }

    public int getIdGeradorBase() {
        return idGeradorBase;
    }

    public void setIdGeradorBase(int idGeradorBase) {
        this.idGeradorBase = idGeradorBase;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public BigDecimal getCustoInicial() {
        return custoInicial;
    }

    public void setCustoInicial(BigDecimal custoInicial) {
        this.custoInicial = custoInicial;
    }

    public BigDecimal getCpsBase() {
        return cpsBase;
    }

    public void setCpsBase(BigDecimal cpsBase) {
        this.cpsBase = cpsBase;
    }

    public int getQuantidadeAdquirida() {
        return quantidadeAdquirida;
    }

    public void setQuantidadeAdquirida(int quantidadeAdquirida) {
        this.quantidadeAdquirida = quantidadeAdquirida;
    }
}