package com.vamospet.backend.seguridad;

import com.vamospet.backend.modelo.Usuario;
import com.vamospet.backend.permisos.Rol;
import com.vamospet.backend.repositorio.UsuarioRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

public class FiltroJwt extends OncePerRequestFilter {

    public static final String ATRIBUTO_TOKEN = "vamospet.token";
    public static final String ATRIBUTO_INVALIDO = "vamospet.tokenInvalido";
    public static final String ATRIBUTO_CUENTA_INHABILITADA = "vamospet.cuentaInhabilitada";
    public static final String PREFIJO_ROL = "ROLE_";
    private static final String PREFIJO = "Bearer ";

    private final JwtService jwt;
    private final UsuarioRepository usuarios;

    public FiltroJwt(JwtService jwt, UsuarioRepository usuarios) {
        this.jwt = jwt;
        this.usuarios = usuarios;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain cadena)
            throws ServletException, IOException {
        String cabecera = request.getHeader("Authorization");
        if (cabecera != null && cabecera.startsWith(PREFIJO)) {
            JwtService.Token token = jwt.validar(cabecera.substring(PREFIJO.length()).trim());
            if (token == null) {
                request.setAttribute(ATRIBUTO_INVALIDO, Boolean.TRUE);
            } else {
                request.setAttribute(ATRIBUTO_TOKEN, token);
                SecurityContextHolder.getContext().setAuthentication(
                        new UsernamePasswordAuthenticationToken(token.usuarioId(), null, autoridades(request, token.usuarioId())));
            }
        } else if (cabecera != null && !cabecera.isBlank()) {
            request.setAttribute(ATRIBUTO_INVALIDO, Boolean.TRUE);
        }
        cadena.doFilter(request, response);
    }

    private List<GrantedAuthority> autoridades(HttpServletRequest request, Integer usuarioId) {
        Usuario usuario = usuarioId == null ? null : usuarios.findById(usuarioId).orElse(null);
        if (usuario == null || Boolean.FALSE.equals(usuario.getActivo())) {
            request.setAttribute(ATRIBUTO_CUENTA_INHABILITADA, Boolean.TRUE);
            return List.of();
        }
        Rol rol = Rol.deId(usuario.getRol_id());
        return rol == null ? List.of() : List.of(new SimpleGrantedAuthority(PREFIJO_ROL + rol.name()));
    }
}
