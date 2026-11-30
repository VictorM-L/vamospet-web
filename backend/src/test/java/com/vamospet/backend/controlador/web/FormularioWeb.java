package com.vamospet.backend.controlador.web;

import jakarta.servlet.http.Cookie;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

final class FormularioWeb {

    private static final Pattern CAMPO_CSRF = Pattern.compile("<input[^>]*name=\"_csrf\"[^>]*>");
    private static final Pattern VALOR = Pattern.compile("value=\"([^\"]+)\"");

    private FormularioWeb() {
    }

    static String tokenDelFormulario(String html) {
        Matcher campo = CAMPO_CSRF.matcher(html);
        assertTrue(campo.find(), "El formulario no trae el campo oculto _csrf");
        Matcher valor = VALOR.matcher(campo.group());
        assertTrue(valor.find(), "El campo _csrf no tiene valor");
        return valor.group(1);
    }

    static RequestPostProcessor conToken(MockMvc mvc, String pagina) throws Exception {
        String html = mvc.perform(get(pagina)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String token = tokenDelFormulario(html);
        return peticion -> {
            peticion.setCookies(new Cookie("XSRF-TOKEN", token));
            peticion.addParameter("_csrf", token);
            return peticion;
        };
    }
}
