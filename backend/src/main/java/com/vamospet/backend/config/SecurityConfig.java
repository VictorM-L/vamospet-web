package com.vamospet.backend.config;

import com.vamospet.backend.permisos.Rol;
import com.vamospet.backend.repositorio.UsuarioRepository;
import com.vamospet.backend.seguridad.FiltroJwt;
import com.vamospet.backend.seguridad.JwtService;
import com.vamospet.backend.seguridad.RespuestaSeguridad;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    public static final String POLITICA_CONTENIDO = "default-src 'self'; "
            + "script-src 'self' 'unsafe-inline'; "
            + "style-src 'self' 'unsafe-inline'; "
            + "font-src 'self'; "
            + "img-src 'self' data: blob:; "
            + "frame-src https://www.google.com; "
            + "connect-src 'self'; "
            + "object-src 'none'; "
            + "form-action 'self'; "
            + "frame-ancestors 'self'; "
            + "base-uri 'self';";

    public static final String POLITICA_PAGINAS_WEB = "default-src 'self'; "
            + "script-src 'self'; "
            + "style-src 'self'; "
            + "font-src 'self'; "
            + "img-src 'self' data:; "
            + "connect-src 'self'; "
            + "object-src 'none'; "
            + "form-action 'self'; "
            + "frame-ancestors 'self'; "
            + "base-uri 'self';";

    public static final String RUTAS_PAGINAS_WEB = "/web/**";

    private static final String ADMIN = Rol.ADMIN.name();
    private static final String CLIENTE = Rol.CLIENTE.name();
    private static final String VETERINARIO = Rol.VETERINARIO.name();
    private static final String AUXILIAR = Rol.AUXILIAR.name();
    private static final String[] INVENTARIO = {"/api/lotes/**", "/api/movimientos-stock/**", "/api/proveedores/**", "/api/compras/**", "/api/devoluciones/**"};

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    @Order(1)
    public SecurityFilterChain paginasWeb(HttpSecurity http) throws Exception {
        CsrfTokenRequestAttributeHandler tokenEnPagina = new CsrfTokenRequestAttributeHandler();
        tokenEnPagina.setCsrfRequestAttributeName(null);
        CookieCsrfTokenRepository cookieCsrf = new CookieCsrfTokenRepository();
        cookieCsrf.setCookieCustomizer(cookie -> cookie.sameSite("Lax"));
        http
            .securityMatcher(RUTAS_PAGINAS_WEB)
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
            .csrf(csrf -> csrf.csrfTokenRepository(cookieCsrf).csrfTokenRequestHandler(tokenEnPagina))
            .httpBasic(basico -> basico.disable())
            .formLogin(formulario -> formulario.disable())
            .logout(salida -> salida.disable())
            .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(headers -> headers
                .contentSecurityPolicy(csp -> csp.policyDirectives(POLITICA_PAGINAS_WEB))
                .frameOptions(frame -> frame.sameOrigin())
            );

        return http.build();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtService jwt, UsuarioRepository usuarios) throws Exception {
        RespuestaSeguridad respuesta = new RespuestaSeguridad();
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/**").access((autenticacion, contexto) -> new AuthorizationDecision(esAdmin(autenticacion.get(), usuarios)))
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/api/roles/**", "/api/reportes/formal/**").hasRole(ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/usuarios/personal/**", "/api/servicios", "/api/especialidades", "/api/horarios", "/api/blog", "/api/notificaciones").hasRole(ADMIN)
                .requestMatchers(HttpMethod.PATCH, "/api/usuarios/*/rol", "/api/usuarios/*/grooming", "/api/servicios/*/reactivar", "/api/especialidades/*/reactivar", "/api/blog/*/reactivar").hasRole(ADMIN)
                .requestMatchers(HttpMethod.DELETE, "/api/servicios/*", "/api/especialidades/*", "/api/horarios/*", "/api/blog/*").hasRole(ADMIN)
                .requestMatchers(HttpMethod.PUT, "/api/configuracion", "/api/veterinarios/*/especialidades").hasRole(ADMIN)
                .requestMatchers("/api/veterinario/**").hasAnyRole(VETERINARIO, ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/historial", "/api/vacunas").hasRole(VETERINARIO)
                .requestMatchers(HttpMethod.GET, "/api/historial/**", "/api/vacunas/**").hasAnyRole(ADMIN, CLIENTE, VETERINARIO)
                .requestMatchers(HttpMethod.GET, "/api/auxiliar/**").hasAnyRole(AUXILIAR, VETERINARIO, ADMIN)
                .requestMatchers("/api/auxiliar/**").hasRole(AUXILIAR)
                .requestMatchers(HttpMethod.GET, INVENTARIO).hasAnyRole(AUXILIAR, ADMIN)
                .requestMatchers(HttpMethod.GET, "/api/reportes/mas-vendidos", "/api/reportes/valorizacion").hasAnyRole(AUXILIAR, ADMIN)
                .requestMatchers(INVENTARIO).hasRole(AUXILIAR)
                .requestMatchers("/api/cliente/**").hasRole(CLIENTE)
                .anyRequest().permitAll())
            .exceptionHandling(errores -> errores.authenticationEntryPoint(respuesta).accessDeniedHandler(respuesta))
            .csrf(csrf -> csrf.disable())
            .httpBasic(basico -> basico.disable())
            .formLogin(formulario -> formulario.disable())
            .logout(salida -> salida.disable())
            .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .addFilterBefore(new FiltroJwt(jwt, usuarios), UsernamePasswordAuthenticationFilter.class)
            .headers(headers -> headers
                .contentSecurityPolicy(csp -> csp.policyDirectives(POLITICA_CONTENIDO))
                .frameOptions(frame -> frame.sameOrigin())
            );

        return http.build();
    }

    static boolean esAdmin(Authentication autenticacion, UsuarioRepository usuarios) {
        if (autenticacion == null || !(autenticacion.getPrincipal() instanceof Integer id)) return false;
        return usuarios.findById(id)
                .filter(u -> !Boolean.FALSE.equals(u.getActivo()))
                .map(u -> Rol.deId(u.getRol_id()) == Rol.ADMIN)
                .orElse(false);
    }
}
