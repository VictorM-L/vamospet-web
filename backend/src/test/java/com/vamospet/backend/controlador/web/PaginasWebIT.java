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

    private static final Pattern SCRIPT = Pattern.compile("<script", Pattern.CASE_INSENSITIVE);
    private static final Pattern ESTILO_EN_LINEA = Pattern.compile("\\sstyle\\s*=|<style|th:style", Pattern.CASE_INSENSITIVE);
    private static final Pattern EVENTO_EN_LINEA = Pattern.compile("\\s(th:)?on[a-z]+\\s*=", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATRIBUTO_THYMELEAF = Pattern.compile("\\sth:[a-z]+\\s*=");
    private static final Pattern RECURSO_EXTERNO = Pattern.compile("(src|href)\\s*=\\s*\"(https?:)?//", Pattern.CASE_INSENSITIVE);

    @Autowired private MockMvc mvc;
    @MockitoBean private NotificacionService notificacionService;

    private static List<String> problemas(String nombre, String html) {
        List<String> encontrados = new ArrayList<>();
        if (SCRIPT.matcher(html).find()) encontrados.add(nombre + ": tiene <script>");
        if (ESTILO_EN_LINEA.matcher(html).find()) encontrados.add(nombre + ": tiene estilos en línea");
        if (EVENTO_EN_LINEA.matcher(html).find()) encontrados.add(nombre + ": tiene manejadores on...= en línea");
        if (RECURSO_EXTERNO.matcher(html).find()) encontrados.add(nombre + ": carga recursos de otro dominio");
        return encontrados;
    }

    @Test
    @DisplayName("Las plantillas de /web no tienen scripts, estilos ni eventos en línea, ni recursos de CDN")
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
}
