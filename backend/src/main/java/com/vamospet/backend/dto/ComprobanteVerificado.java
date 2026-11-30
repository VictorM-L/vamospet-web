package com.vamospet.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ComprobanteVerificado {

    private final String tipo;
    private final String numero;
    private final BigDecimal monto;
    private final LocalDateTime fecha;
    private final String emisor;

    public ComprobanteVerificado(String tipo, String numero, BigDecimal monto, LocalDateTime fecha, String emisor) {
        this.tipo = tipo;
        this.numero = numero;
        this.monto = monto;
        this.fecha = fecha;
        this.emisor = emisor;
    }

    public String getTipo() { return tipo; }
    public String getNumero() { return numero; }
    public BigDecimal getMonto() { return monto; }
    public LocalDateTime getFecha() { return fecha; }
    public String getEmisor() { return emisor; }
}
