package br.com.loja.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/** Uma linha da tabela de frete de reserva (migração V7): valor e prazo, em dias úteis, de uma região. */
@Entity
@Table(name = "frete_reserva")
public class FreteReserva {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private RegiaoFrete regiao;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(name = "prazo_dias", nullable = false)
    private int prazoDias;

    /** Exigido pelo JPA. */
    protected FreteReserva() {
    }

    public RegiaoFrete getRegiao() {
        return regiao;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public int getPrazoDias() {
        return prazoDias;
    }

    public void alterar(BigDecimal valor, int prazoDias) {
        this.valor = valor;
        this.prazoDias = prazoDias;
    }
}
