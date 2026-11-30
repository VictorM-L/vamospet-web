package com.vamospet.backend.controlador.web;

import com.vamospet.backend.dto.ContactoRequest;
import com.vamospet.backend.dto.FormularioContacto;
import com.vamospet.backend.servicio.ContactoService;
import com.vamospet.backend.servicio.NegocioException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
@RequestMapping("/web/contacto")
public class WebContactoController {

    public static final String VISTA = "web/contacto";
    public static final String ENVIADO = "Recibimos tu mensaje. Te responderemos a tu correo.";

    @Autowired
    private ContactoService servicio;

    @InitBinder("contacto")
    public void vaciosComoNulos(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @ModelAttribute("asuntos")
    public List<String> asuntos() {
        return ContactoRequest.ASUNTOS;
    }

    @ModelAttribute("limitePorConexion")
    public int limitePorConexion() {
        return ContactoService.MAXIMO_POR_IP_HORA;
    }

    @ModelAttribute("limitePorCorreo")
    public int limitePorCorreo() {
        return ContactoService.MAXIMO_POR_CORREO_HORA;
    }

    @GetMapping
    public String formulario(@RequestParam(required = false) String enviado, Model modelo) {
        modelo.addAttribute("contacto", new FormularioContacto());
        if (enviado != null) modelo.addAttribute("exito", ENVIADO);
        return VISTA;
    }

    @PostMapping
    public String enviar(@Valid @ModelAttribute("contacto") FormularioContacto contacto, BindingResult errores,
                         Model modelo, HttpServletRequest peticion, HttpServletResponse respuesta) {
        if (errores.hasErrors()) {
            respuesta.setStatus(HttpStatus.BAD_REQUEST.value());
            return VISTA;
        }
        try {
            servicio.recibir(contacto.comoSolicitud(), peticion.getRemoteAddr());
        } catch (NegocioException e) {
            respuesta.setStatus(e.getEstado());
            modelo.addAttribute("aviso", e.getMessage());
            return VISTA;
        }
        return "redirect:/web/contacto?enviado";
    }
}
