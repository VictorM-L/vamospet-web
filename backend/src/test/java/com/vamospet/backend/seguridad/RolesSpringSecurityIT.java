package com.vamospet.backend.seguridad;

import com.vamospet.backend.ConToken;
import com.vamospet.backend.modelo.Usuario;
import com.vamospet.backend.permisos.PermisosApi;
import com.vamospet.backend.permisos.Regla;
import com.vamospet.backend.permisos.Rol;
import com.vamospet.backend.repositorio.UsuarioRepository;
import com.vamospet.backend.servicio.NotificacionService;
import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static com.vamospet.backend.ConToken.como;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RolesSpringSecurityIT {

    @Autowired private MockMvc mvc;
    @Autowired private ApplicationContext contexto;
    @Autowired private UsuarioRepository usuarios;
    @MockitoBean private NotificacionService notificacionService;

    private final Map<Rol, Usuario> porRol = new EnumMap<>(Rol.class);
    private Usuario vetDeBaja;

    @BeforeEach
    void datos() {
        usuarios.deleteAll();
        int dni = 64000001;
        for (Rol rol : Rol.values()) {
            porRol.put(rol, guardar("Persona " + rol.name(), String.valueOf(dni++), rol.name().toLowerCase() + "@roles.test", rol.getId(), true));
        }
        vetDeBaja = guardar("Vet De Baja", String.valueOf(dni), "baja@roles.test", Rol.VETERINARIO.getId(), false);
    }

    private Usuario guardar(String nombre, String dni, String correo, int rol, boolean activo) {
        Usuario u = new Usuario();
        u.setNombre(nombre);
        u.setDni(dni);
        u.setCorreo(correo);
        u.setContrasena("Clave2026");
        u.setRol_id(rol);
        u.setActivo(activo);
        return usuarios.save(u);
    }

    private static String rutaEjemplo(String patron) {
        return patron.replaceAll("\\{[^}]+}", "1");
    }

    private AuthorizationManager<HttpServletRequest> reglasDeSpring() {
        SecurityFilterChain api = contexto.getBean("filterChain", SecurityFilterChain.class);
        assertTrue(api.matches(new MockHttpServletRequest("GET", "/api/roles")));
        for (Filter f : api.getFilters()) {
            if (f instanceof AuthorizationFilter a) return a.getAuthorizationManager();
        }
        throw new IllegalStateException("La cadena de la API no tiene AuthorizationFilter");
    }

    private static Authentication identidad(Rol rol) {
        if (rol == null) return new AnonymousAuthenticationToken("clave", "anonimo", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));
        return new UsernamePasswordAuthenticationToken(1, null, AuthorityUtils.createAuthorityList("ROLE_" + rol.name()));
    }

    private static boolean springPermite(AuthorizationManager<HttpServletRequest> reglas, Rol rol, String metodo, String ruta) {
        MockHttpServletRequest peticion = new MockHttpServletRequest(metodo, ruta);
        Authentication quien = identidad(rol);
        AuthorizationResult resultado = reglas.authorize(() -> quien, peticion);
        return resultado == null || resultado.isGranted();
    }

    private MockHttpServletRequestBuilder llamada(String metodo, String ruta) {
        return request(HttpMethod.valueOf(metodo), ruta).contentType(MediaType.APPLICATION_JSON).content("{}");
    }

    private MockHttpServletResponse pedirComo(Rol rol, String metodo, String ruta) throws Exception {
        return mvc.perform(llamada(metodo, ruta).with(como(porRol.get(rol).getId()))).andReturn().getResponse();
    }

    static final Object[][] ROL_EQUIVOCADO = {
            {Rol.CLIENTE, "GET", "/api/roles"},
            {Rol.CLIENTE, "GET", "/api/reportes/formal/ingresos"},
            {Rol.VETERINARIO, "POST", "/api/usuarios/personal"},
            {Rol.AUXILIAR, "PUT", "/api/configuracion"},
            {Rol.CLIENTE, "DELETE", "/api/blog/1"},
            {Rol.AUXILIAR, "POST", "/api/veterinario/cirugias/agendar"},
            {Rol.CLIENTE, "GET", "/api/veterinario/examenes/pendientes"},
            {Rol.VETERINARIO, "POST", "/api/auxiliar/emergencia/registrar"},
            {Rol.CLIENTE, "GET", "/api/auxiliar/emergencia/pendientes"},
            {Rol.VETERINARIO, "POST", "/api/movimientos-stock"},
            {Rol.CLIENTE, "GET", "/api/proveedores"},
            {Rol.ADMIN, "POST", "/api/compras"},
            {Rol.AUXILIAR, "POST", "/api/historial"},
            {Rol.AUXILIAR, "GET", "/api/historial/mascota/1"},
            {Rol.ADMIN, "POST", "/api/cliente/vincular-mascota"},
            {Rol.VETERINARIO, "POST", "/api/cliente/hospedaje/reservar"}
    };

    @Test
    @DisplayName("Rol equivocado: Spring Security corta con 403 antes del controlador (Cliente en rutas de Admin, Auxiliar en rutas de Veterinario, etc.)")
    void rolEquivocadoDa403() throws Exception {
        AuthorizationManager<HttpServletRequest> reglas = reglasDeSpring();
        for (Object[] caso : ROL_EQUIVOCADO) {
            Rol rol = (Rol) caso[0];
            String metodo = (String) caso[1];
            String ruta = (String) caso[2];
            String nombre = rol + " " + metodo + " " + ruta;
            assertFalse(springPermite(reglas, rol, metodo, ruta), "Spring Security debería negar " + nombre);
            MockHttpServletResponse r = pedirComo(rol, metodo, ruta);
            assertEquals(403, r.getStatus(), nombre);
            assertTrue(r.getContentType().startsWith(MediaType.APPLICATION_JSON_VALUE), nombre);
            assertEquals("{\"error\":\"" + RespuestaSeguridad.ROL_SIN_PERMISO + "\"}", r.getContentAsString(StandardCharsets.UTF_8), nombre);
        }
    }

    @Test
    @DisplayName("El rol correcto pasa la capa de Spring Security (Admin en /api/roles, Veterinario en emergencias pendientes)")
    void rolCorrectoPasa() throws Exception {
        AuthorizationManager<HttpServletRequest> reglas = reglasDeSpring();
        assertTrue(springPermite(reglas, Rol.ADMIN, "GET", "/api/roles"));
        assertEquals(200, pedirComo(Rol.ADMIN, "GET", "/api/roles").getStatus());
        assertTrue(springPermite(reglas, Rol.VETERINARIO, "GET", "/api/auxiliar/emergencia/pendientes"));
        assertEquals(200, pedirComo(Rol.VETERINARIO, "GET", "/api/auxiliar/emergencia/pendientes").getStatus());
        assertTrue(springPermite(reglas, Rol.ADMIN, "GET", "/api/veterinario/examenes/pendientes"));
        assertEquals(200, pedirComo(Rol.ADMIN, "GET", "/api/veterinario/examenes/pendientes").getStatus());
        assertTrue(springPermite(reglas, Rol.AUXILIAR, "GET", "/api/proveedores"));
        assertEquals(200, pedirComo(Rol.AUXILIAR, "GET", "/api/proveedores").getStatus());
    }

    @Test
    @DisplayName("Spring Security nunca es más estricto que PermisosApi: cada rol permitido y cada ruta pública pasa esta capa")
    void nuncaMasEstrictoQuePermisosApi() {
        AuthorizationManager<HttpServletRequest> reglas = reglasDeSpring();
        List<String> bloqueadas = new ArrayList<>();
        int conRolEnSpring = 0;
        for (Regla regla : PermisosApi.reglas()) {
            if (!regla.getPatron().startsWith("/api/")) continue;
            String ruta = rutaEjemplo(regla.getPatron());
            if (regla.isPublica()) {
                if (!springPermite(reglas, null, regla.getMetodo(), ruta)) bloqueadas.add("pública " + regla.getMetodo() + " " + regla.getPatron());
                continue;
            }
            boolean niegaAlguno = false;
            for (Rol rol : Rol.values()) {
                boolean spring = springPermite(reglas, rol, regla.getMetodo(), ruta);
                if (regla.permite(rol) && !spring) bloqueadas.add(rol + " " + regla.getMetodo() + " " + regla.getPatron());
                if (!spring) niegaAlguno = true;
            }
            if (niegaAlguno) conRolEnSpring++;
        }
        assertTrue(bloqueadas.isEmpty(), "Spring Security bloquea algo que PermisosApi permite:\n" + String.join("\n", bloqueadas));
        assertTrue(conRolEnSpring >= 50, "Muy pocas rutas con regla de rol en Spring Security: " + conRolEnSpring);
    }

    @Test
    @DisplayName("La respuesta 403 de Spring Security es idéntica a la del interceptor")
    void mismo403QueElInterceptor() throws Exception {
        MockHttpServletResponse interceptor = pedirComo(Rol.VETERINARIO, "GET", "/api/pagos");
        MockHttpServletResponse spring = pedirComo(Rol.VETERINARIO, "GET", "/api/proveedores");
        assertTrue(springPermite(reglasDeSpring(), Rol.VETERINARIO, "GET", "/api/pagos"));
        assertEquals(403, interceptor.getStatus());
        assertEquals(interceptor.getStatus(), spring.getStatus());
        assertEquals(interceptor.getContentType(), spring.getContentType());
        assertEquals(interceptor.getContentAsString(StandardCharsets.UTF_8), spring.getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("Sin token o con token alterado: 401 con el mismo mensaje que el interceptor")
    void mismo401QueElInterceptor() throws Exception {
        MockHttpServletResponse interceptor = mvc.perform(llamada("GET", "/api/citas")).andReturn().getResponse();
        MockHttpServletResponse spring = mvc.perform(llamada("GET", "/api/roles")).andReturn().getResponse();
        assertEquals(401, spring.getStatus());
        assertEquals("{\"error\":\"" + RespuestaSeguridad.SIN_SESION + "\"}", spring.getContentAsString(StandardCharsets.UTF_8));
        assertEquals(interceptor.getStatus(), spring.getStatus());
        assertEquals(interceptor.getContentAsString(StandardCharsets.UTF_8), spring.getContentAsString(StandardCharsets.UTF_8));
        String alterado = "Bearer " + ConToken.token(porRol.get(Rol.ADMIN).getId()) + "x";
        interceptor = mvc.perform(llamada("GET", "/api/citas").header("Authorization", alterado)).andReturn().getResponse();
        spring = mvc.perform(llamada("GET", "/api/roles").header("Authorization", alterado)).andReturn().getResponse();
        assertEquals(401, spring.getStatus());
        assertEquals("{\"error\":\"" + RespuestaSeguridad.SESION_INVALIDA + "\"}", spring.getContentAsString(StandardCharsets.UTF_8));
        assertEquals(interceptor.getContentAsString(StandardCharsets.UTF_8), spring.getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("Una cuenta dada de baja recibe 401 'cuenta no habilitada', igual en rutas con rol en Spring que en el resto")
    void cuentaDeBaja() throws Exception {
        MockHttpServletResponse interceptor = mvc.perform(llamada("GET", "/api/citas").with(como(vetDeBaja.getId()))).andReturn().getResponse();
        MockHttpServletResponse spring = mvc.perform(llamada("GET", "/api/veterinario/examenes/pendientes").with(como(vetDeBaja.getId()))).andReturn().getResponse();
        assertEquals(401, spring.getStatus());
        assertEquals("{\"error\":\"" + RespuestaSeguridad.CUENTA_INHABILITADA + "\"}", spring.getContentAsString(StandardCharsets.UTF_8));
        assertEquals(interceptor.getStatus(), spring.getStatus());
        assertEquals(interceptor.getContentAsString(StandardCharsets.UTF_8), spring.getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("Actuator sigue igual: sin token 401 sin cuerpo y con otro rol 403")
    void actuatorSinCambios() throws Exception {
        MockHttpServletResponse sinToken = mvc.perform(request(HttpMethod.GET, "/actuator/health")).andReturn().getResponse();
        assertEquals(401, sinToken.getStatus());
        assertEquals("", sinToken.getContentAsString(StandardCharsets.UTF_8));
        assertEquals(403, mvc.perform(request(HttpMethod.GET, "/actuator/health").with(como(porRol.get(Rol.AUXILIAR).getId()))).andReturn().getResponse().getStatus());
    }

    @Test
    @DisplayName("Las reglas por rol no alcanzan a las páginas /web ni al preflight OPTIONS")
    void fueraDelAlcance() throws Exception {
        assertEquals(200, mvc.perform(request(HttpMethod.GET, "/web/servicios")).andReturn().getResponse().getStatus());
        MockHttpServletResponse preflight = mvc.perform(request(HttpMethod.OPTIONS, "/api/roles")
                .header("Origin", "http://otro.test").header("Access-Control-Request-Method", "GET")).andReturn().getResponse();
        assertNotEquals(401, preflight.getStatus());
        assertNotEquals(403, preflight.getStatus());
        assertNotNull(PermisosApi.buscar("GET", "/api/roles"));
    }
}
