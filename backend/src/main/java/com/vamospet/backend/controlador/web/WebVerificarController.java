package com.vamospet.backend.controlador.web;

import com.vamospet.backend.dto.ComprobanteVerificado;
import com.vamospet.backend.servicio.VerificacionComprobanteService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;

@Controller
@RequestMapping("/web/verificar")
public class WebVerificarController {

    public static final String VISTA = "web/verificar";

    @Autowired
    private VerificacionComprobanteService verificacion;

    @GetMapping
    public String buscar(@RequestParam(required = false) String codigo, Model modelo) {
        if (codigo != null && !codigo.isBlank()) {
            return "redirect:/web/verificar/" + UriUtils.encodePathSegment(codigo.trim(), StandardCharsets.UTF_8);
        }
        modelo.addAttribute("consultado", false);
        modelo.addAttribute("codigo", "");
        return VISTA;
    }

    @GetMapping("/{codigo}")
    public String verificar(@PathVariable String codigo, Model modelo, HttpServletResponse respuesta) {
        ComprobanteVerificado comprobante = verificacion.verificar(codigo).orElse(null);
        modelo.addAttribute("consultado", true);
        modelo.addAttribute("codigo", codigo.trim());
        modelo.addAttribute("autentico", comprobante != null);
        modelo.addAttribute("comprobante", comprobante);
        if (comprobante == null) respuesta.setStatus(HttpStatus.NOT_FOUND.value());
        return VISTA;
    }
}
