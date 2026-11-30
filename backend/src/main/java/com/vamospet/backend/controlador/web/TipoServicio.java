package com.vamospet.backend.controlador.web;

import com.vamospet.backend.modelo.Servicio;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class TipoServicio {

    private final String tipo;
    private final int cantidad;
    private final BigDecimal desde;

    public TipoServicio(String tipo, int cantidad, BigDecimal desde) {
        this.tipo = tipo;
        this.cantidad = cantidad;
        this.desde = desde;
    }

    public String getTipo() { return tipo; }
    public int getCantidad() { return cantidad; }
    public BigDecimal getDesde() { return desde; }

    public static List<TipoServicio> resumir(List<Servicio> servicios) {
        Map<String, List<Servicio>> porTipo = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Servicio s : servicios) {
            String tipo = s.getTipo() == null || s.getTipo().isBlank() ? "Otros" : s.getTipo().trim();
            porTipo.computeIfAbsent(tipo, t -> new ArrayList<>()).add(s);
        }
        List<TipoServicio> resumen = new ArrayList<>();
        for (Map.Entry<String, List<Servicio>> e : porTipo.entrySet()) {
            BigDecimal desde = e.getValue().stream().map(Servicio::getPrecio_base)
                    .filter(p -> p != null).min(BigDecimal::compareTo).orElse(null);
            resumen.add(new TipoServicio(e.getKey(), e.getValue().size(), desde));
        }
        return resumen;
    }
}
