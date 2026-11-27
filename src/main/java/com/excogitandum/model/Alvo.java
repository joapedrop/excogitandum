package com.excogitandum.model;

import java.math.BigDecimal;

public class Alvo {

    private int idAlvoBase;
    private String nome;
    private String tipoAlvo;
    private BigDecimal vidaBase;
    private BigDecimal recompensaBaseMoedas;
    private String caminhoSprite;

    public Alvo() {
    }

    public Alvo(int idAlvoBase, String nome, String tipoAlvo, BigDecimal vidaBase,
                BigDecimal recompensaBaseMoedas, String caminhoSprite) {
        this.idAlvoBase = idAlvoBase;
        this.nome = nome;
        this.tipoAlvo = tipoAlvo;
        this.vidaBase = vidaBase;
        this.recompensaBaseMoedas = recompensaBaseMoedas;
        this.caminhoSprite = caminhoSprite;
    }

    public int getIdAlvoBase() {
        return idAlvoBase;
    }

    public void setIdAlvoBase(int idAlvoBase) {
        this.idAlvoBase = idAlvoBase;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getTipoAlvo() {
        return tipoAlvo;
    }

    public void setTipoAlvo(String tipoAlvo) {
        this.tipoAlvo = tipoAlvo;
    }

    public BigDecimal getVidaBase() {
        return vidaBase;
    }

    public void setVidaBase(BigDecimal vidaBase) {
        this.vidaBase = vidaBase;
    }

    public BigDecimal getRecompensaBaseMoedas() {
        return recompensaBaseMoedas;
    }

    public void setRecompensaBaseMoedas(BigDecimal recompensaBaseMoedas) {
        this.recompensaBaseMoedas = recompensaBaseMoedas;
    }

    public String getCaminhoSprite() {
        return caminhoSprite;
    }

    public void setCaminhoSprite(String caminhoSprite) {
        this.caminhoSprite = caminhoSprite;
    }
}