package com.vamospet.backend.seguridad;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class RespuestaSeguridad implements AuthenticationEntryPoint, AccessDeniedHandler {

    public static final String SIN_SESION = "Inicia sesión para continuar.";
    public static final String SESION_INVALIDA = "Tu sesión expiró o no es válida. Vuelve a iniciar sesión.";
    public static final String CUENTA_INHABILITADA = "Tu cuenta no está habilitada. Comunícate con la veterinaria.";
    public static final String ROL_SIN_PERMISO = "Tu rol no tiene permiso para esta operación.";
    private static final String PREFIJO_API = "/api/";

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e) throws IOException {
        if (!esApi(request)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        boolean invalido = Boolean.TRUE.equals(request.getAttribute(FiltroJwt.ATRIBUTO_INVALIDO));
        escribir(response, HttpServletResponse.SC_UNAUTHORIZED, invalido ? SESION_INVALIDA : SIN_SESION);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException e) throws IOException {
        if (!esApi(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, e.getMessage());
            return;
        }
        if (Boolean.TRUE.equals(request.getAttribute(FiltroJwt.ATRIBUTO_CUENTA_INHABILITADA))) {
            escribir(response, HttpServletResponse.SC_UNAUTHORIZED, CUENTA_INHABILITADA);
            return;
        }
        escribir(response, HttpServletResponse.SC_FORBIDDEN, ROL_SIN_PERMISO);
    }

    private static boolean esApi(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length()).startsWith(PREFIJO_API);
    }

    private static void escribir(HttpServletResponse response, int estado, String mensaje) throws IOException {
        response.setStatus(estado);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"error\":\"" + mensaje + "\"}");
    }
}
