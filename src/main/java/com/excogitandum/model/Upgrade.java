package com.excogitandum.model;

import java.math.BigDecimal;

public class Upgrade {

    private int idUpgradeBase;
    private String nome;
    private String descricao;
    private BigDecimal custo;
    private String tipoEfeito;
    private BigDecimal multiplicador;
    private boolean comprado;

    public Upgrade() {
    }

    public Upgrade(int idUpgradeBase, String nome, String descricao, BigDecimal custo,
                   String tipoEfeito, BigDecimal multiplicador, boolean comprado) {
        this.idUpgradeBase = idUpgradeBase;
        this.nome = nome;
        this.descricao = descricao;
        this.custo = custo;
        this.tipoEfeito = tipoEfeito;
        this.multiplicador = multiplicador;
        this.comprado = comprado;
    }

    public int getIdUpgradeBase() {
        return idUpgradeBase;
    }

    public void setIdUpgradeBase(int idUpgradeBase) {
        this.idUpgradeBase = idUpgradeBase;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public BigDecimal getCusto() {
        return custo;
    }

    public void setCusto(BigDecimal custo) {
        this.custo = custo;
    }

    public String getTipoEfeito() {
        return tipoEfeito;
    }

    public void setTipoEfeito(String tipoEfeito) {
        this.tipoEfeito = tipoEfeito;
    }

    public BigDecimal getMultiplicador() {
        return multiplicador;
    }

    public void setMultiplicador(BigDecimal multiplicador) {
        this.multiplicador = multiplicador;
    }

    public boolean isComprado() {
        return comprado;
    }

    public void setComprado(boolean comprado) {
        this.comprado = comprado;
    }
}