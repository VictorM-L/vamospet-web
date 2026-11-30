package com.vamospet.backend.controlador.web;

import com.vamospet.backend.modelo.Servicio;
import com.vamospet.backend.repositorio.ServicioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.Comparator;
import java.util.List;

@Controller
@RequestMapping("/web/servicios")
public class WebServiciosController {

    public static final String VISTA = "web/servicios";

    private static final Comparator<Servicio> ORDEN = Comparator
            .comparing((Servicio s) -> s.getTipo() == null ? "" : s.getTipo(), String.CASE_INSENSITIVE_ORDER)
            .thenComparing(s -> s.getNombre() == null ? "" : s.getNombre(), String.CASE_INSENSITIVE_ORDER);

    @Autowired
    private ServicioRepository repositorio;

    @GetMapping
    public String listar(Model modelo) {
        List<Servicio> activos = repositorio.findAll().stream()
                .filter(s -> !Boolean.FALSE.equals(s.getActivo()))
                .sorted(ORDEN)
                .toList();
        modelo.addAttribute("servicios", activos);
        modelo.addAttribute("tipos", TipoServicio.resumir(activos));
        return VISTA;
    }
}
