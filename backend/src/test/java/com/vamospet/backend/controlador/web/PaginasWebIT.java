package com.vamospet.backend.controlador.web;

import com.vamospet.backend.config.SecurityConfig;
import com.vamospet.backend.permisos.PermisosApi;
import com.vamospet.backend.permisos.Regla;
import com.vamospet.backend.servicio.NotificacionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaginasWebIT {

    static final List<String> PAGINAS = List.of("/web/servicios", "/web/blog", "/web/contacto", "/web/verificar", "/web/verificar/codigo-que-no-existe");

    private static final Pattern SCRIPT = Pattern.compile("<script\\b([^>]*)>(.*?)</script>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern SCRIPT_LOCAL = Pattern.compile("\\s(th:)?src\\s*=\\s*\"(@\\{)?/vendor/[^\"]+\\.js}?\"");
    private static final Pattern BOOTSTRAP_JS = Pattern.compile("<script src=\"/vendor/bootstrap/js/bootstrap\\.bundle\\.min\\.js\"[^>]*></script>");
    private static final Pattern ESTILO_EN_LINEA = Pattern.compile("\\sstyle\\s*=|<style|th:style", Pattern.CASE_INSENSITIVE);
    private static final Pattern EVENTO_EN_LINEA = Pattern.compile("\\s(th:)?on[a-z]+\\s*=", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATRIBUTO_THYMELEAF = Pattern.compile("\\sth:[a-z]+\\s*=");
    private static final Pattern RECURSO_EXTERNO = Pattern.compile("(src|href)\\s*=\\s*\"(https?:)?//", Pattern.CASE_INSENSITIVE);

    @Autowired private MockMvc mvc;
    @MockitoBean private NotificacionService notificacionService;

    private static List<String> problemas(String nombre, String html) {
        List<String> encontrados = new ArrayList<>();
        int etiquetas = contar(html.toLowerCase(), "<script");
        int locales = 0;
        Matcher script = SCRIPT.matcher(html);
        while (script.find()) {
            if (SCRIPT_LOCAL.matcher(script.group(1)).find() && script.group(2).isBlank()) locales++;
        }
        if (etiquetas != locales) encontrados.add(nombre + ": tiene un <script> en línea o que no sale de /vendor");
        if (ESTILO_EN_LINEA.matcher(html).find()) encontrados.add(nombre + ": tiene estilos en línea");
        if (EVENTO_EN_LINEA.matcher(html).find()) encontrados.add(nombre + ": tiene manejadores on...= en línea");
        if (RECURSO_EXTERNO.matcher(html).find()) encontrados.add(nombre + ": carga recursos de otro dominio");
        return encontrados;
    }

    @Test
    @DisplayName("Las plantillas de /web no tienen scripts en línea (solo archivos de /vendor), ni estilos o eventos en línea, ni CDN")
    void plantillasLimpias() throws Exception {
        Resource[] plantillas = new PathMatchingResourcePatternResolver().getResources("classpath:/templates/web/*.html");
        assertTrue(plantillas.length >= 5, "No se encontraron las plantillas de /web");
        List<String> encontrados = new ArrayList<>();
        for (Resource r : plantillas) {
            encontrados.addAll(problemas(r.getFilename(), r.getContentAsString(StandardCharsets.UTF_8)));
        }
        assertTrue(encontrados.isEmpty(), String.join("\n", encontrados));
    }

    @Test
    @DisplayName("Cada página renderizada sale sin código en línea, con un solo encabezado y un solo pie del fragmento común")
    void paginasRenderizadas() throws Exception {
        List<String> encontrados = new ArrayList<>();
        for (String pagina : PAGINAS) {
            String html = mvc.perform(get(pagina)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            encontrados.addAll(problemas(pagina, html));
            if (contar(html, "class=\"web-encabezado\"") != 1) encontrados.add(pagina + ": no tiene exactamente un encabezado");
            if (contar(html, "class=\"web-pie\"") != 1) encontrados.add(pagina + ": no tiene exactamente un pie");
            if (!html.contains("href=\"/css/web.css\"")) encontrados.add(pagina + ": no carga /css/web.css");
            if (ATRIBUTO_THYMELEAF.matcher(html).find()) encontrados.add(pagina + ": quedaron atributos th: sin procesar");
        }
        assertTrue(encontrados.isEmpty(), String.join("\n", encontrados));
    }

    private static int contar(String texto, String buscado) {
        int n = 0;
        for (int i = texto.indexOf(buscado); i >= 0; i = texto.indexOf(buscado, i + 1)) n++;
        return n;
    }

    @Test
    @DisplayName("Las páginas /web tienen una CSP propia sin 'unsafe-inline'; la del sitio actual no cambia")
    void cspEstricta() throws Exception {
        for (String pagina : PAGINAS) {
            MockHttpServletResponse r = mvc.perform(get(pagina)).andReturn().getResponse();
            String csp = r.getHeader("Content-Security-Policy");
            assertEquals(SecurityConfig.POLITICA_PAGINAS_WEB, csp, pagina);
            assertFalse(csp.contains("unsafe-inline"), pagina);
            assertTrue(csp.contains("script-src 'self';"), pagina);
            assertTrue(csp.contains("style-src 'self';"), pagina);
            assertEquals("nosniff", r.getHeader("X-Content-Type-Options"), pagina);
            assertEquals("SAMEORIGIN", r.getHeader("X-Frame-Options"), pagina);
        }
        String cspSitio = mvc.perform(get("/index.html")).andReturn().getResponse().getHeader("Content-Security-Policy");
        assertEquals(SecurityConfig.POLITICA_CONTENIDO, cspSitio);
    }

    @Test
    @DisplayName("La cookie XSRF-TOKEN de /web/contacto sale con SameSite=Lax")
    void cookieCsrfSameSiteLax() throws Exception {
        MockHttpServletResponse r = mvc.perform(get("/web/contacto")).andReturn().getResponse();
        jakarta.servlet.http.Cookie cookie = r.getCookie("XSRF-TOKEN");
        assertEquals("Lax", cookie.getAttribute("SameSite"));
    }

    @Test
    @DisplayName("Las páginas /web no crean sesión en el servidor")
    void sinSesion() throws Exception {
        for (String pagina : PAGINAS) {
            MvcResult r = mvc.perform(get(pagina)).andReturn();
            assertNull(r.getRequest().getSession(false), pagina);
            assertNull(r.getResponse().getCookie("JSESSIONID"), pagina);
        }
    }

    @Test
    @DisplayName("Todas las rutas /web están en PermisosApi como públicas, en su propia área")
    void reglasPublicas() {
        List<Regla> web = PermisosApi.reglas().stream().filter(r -> r.getPatron().startsWith("/web/")).toList();
        assertTrue(web.size() >= 6, "Faltan reglas para /web");
        for (Regla r : web) {
            assertTrue(r.isPublica(), r.getMetodo() + " " + r.getPatron());
            assertEquals(PermisosApi.SITIO_WEB, r.getArea(), r.getPatron());
        }
        for (String pagina : PAGINAS) {
            PermisosApi.Coincidencia c = PermisosApi.buscar("GET", pagina);
            assertTrue(c != null && c.regla().isPublica(), pagina);
        }
        assertTrue(PermisosApi.buscar("POST", "/web/contacto").regla().isPublica());
    }

    @Test
    @DisplayName("El sitio actual enlaza las páginas /web desde su pie")
    void enlaceDesdeElSitio() throws Exception {
        String inicio = mvc.perform(get("/index.html")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        for (String pagina : List.of("/web/servicios", "/web/blog", "/web/contacto", "/web/verificar")) {
            assertTrue(inicio.contains("href=\"" + pagina + "\""), "Falta el enlace a " + pagina);
        }
    }

    @Test
    @DisplayName("Bootstrap 5 se carga local en cada página /web: su CSS antes de web.css y un solo bundle JS desde /vendor")
    void bootstrapLocal() throws Exception {
        for (String pagina : PAGINAS) {
            String html = mvc.perform(get(pagina)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            int css = html.indexOf("href=\"/vendor/bootstrap/css/bootstrap.min.css\"");
            int propio = html.indexOf("href=\"/css/web.css\"");
            assertTrue(css > 0, pagina + " no carga bootstrap.min.css");
            assertTrue(css < propio, pagina + " carga web.css antes que Bootstrap");
            assertTrue(html.indexOf("href=\"/css/fuentes.css\"") > 0, pagina + " no carga las fuentes");
            Matcher js = BOOTSTRAP_JS.matcher(html);
            assertTrue(js.find(), pagina + " no carga el bundle de Bootstrap");
            assertFalse(js.find(), pagina + " carga el bundle dos veces");
        }
        String css = mvc.perform(get("/vendor/bootstrap/css/bootstrap.min.css")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(css.contains("Bootstrap  v5.3.9"));
        assertEquals(200, mvc.perform(get("/vendor/bootstrap/js/bootstrap.bundle.min.js")).andReturn().getResponse().getStatus());
        assertTrue(mvc.perform(get("/vendor/bootstrap/LICENSE")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8).contains("The MIT License"));
        assertTrue(mvc.perform(get("/vendor/LICENCIAS.txt")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8).contains("Bootstrap 5.3.9 (bootstrap/)"));
    }

    @Test
    @DisplayName("Cada página /web tiene la navbar responsiva con botón de celular, menú colapsable y la rejilla del pie")
    void navbarResponsiva() throws Exception {
        for (String pagina : PAGINAS) {
            String html = mvc.perform(get(pagina)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            for (String pieza : List.of("class=\"navbar navbar-expand-lg\"", "class=\"navbar-toggler\"", "data-bs-toggle=\"collapse\"",
                    "data-bs-target=\"#menu-web\"", "aria-controls=\"menu-web\"", "class=\"collapse navbar-collapse\" id=\"menu-web\"",
                    "class=\"navbar-toggler-icon\"", "class=\"container\"", "class=\"row g-4\"", "class=\"col-12 col-md-6\"")) {
                assertTrue(html.contains(pieza), pagina + " no tiene " + pieza);
            }
        }
    }

    @Test
    @DisplayName("Bootstrap no entra en la SPA: index.html no lo carga")
    void spaSinBootstrap() throws Exception {
        String inicio = mvc.perform(get("/index.html")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(inicio.contains("bootstrap"));
    }
}
