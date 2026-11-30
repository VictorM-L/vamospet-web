package com.vamospet.backend.controlador.web;

import com.vamospet.backend.servicio.ConfiguracionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.Map;

@ControllerAdvice(basePackageClasses = DatosSitioWeb.class)
public class DatosSitioWeb {

    @Autowired
    private ConfiguracionService configuracion;

    @ModelAttribute("clinica")
    public Map<String, Object> clinica() {
        return configuracion.publica();
    }
}
