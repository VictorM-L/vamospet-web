package com.vamospet.backend.controlador.web;

import com.vamospet.backend.modelo.ArticuloBlog;
import com.vamospet.backend.repositorio.ArticuloBlogRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Controller
@RequestMapping("/web/blog")
public class WebBlogController {

    public static final String VISTA = "web/blog";

    private static final Comparator<ArticuloBlog> RECIENTES_PRIMERO = Comparator
            .comparing(ArticuloBlog::getFecha_publicacion, Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder()))
            .thenComparing(ArticuloBlog::getId, Comparator.nullsLast(Comparator.<Integer>reverseOrder()));

    @Autowired
    private ArticuloBlogRepository repositorio;

    @GetMapping
    public String listar(Model modelo) {
        List<ArticuloBlog> publicados = repositorio.findAll().stream()
                .filter(a -> !Boolean.FALSE.equals(a.getActivo()))
                .sorted(RECIENTES_PRIMERO)
                .toList();
        modelo.addAttribute("articulos", publicados);
        return VISTA;
    }
}
