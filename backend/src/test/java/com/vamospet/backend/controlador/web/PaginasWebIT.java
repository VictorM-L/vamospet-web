package com.vamospet.backend.controlador.web;

import com.vamospet.backend.config.SecurityConfig;
import com.vamospet.backend.permisos.PermisosApi;
import com.vamospet.backend.permisos.Regla;
import com.vamospet.backend.modelo.Comprobante;
import com.vamospet.backend.modelo.Pago;
import com.vamospet.backend.modelo.Servicio;
import com.vamospet.backend.repositorio.ComprobanteRepository;
import com.vamospet.backend.repositorio.PagoRepository;
import com.vamospet.backend.repositorio.ServicioRepository;
import com.vamospet.backend.servicio.ContactoService;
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

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
    private static final Pattern SCRIPT_LOCAL = Pattern.compile("\\s(th:)?src\\s*=\\s*\"(@\\{)?/(vendor|js)/[^\"]+\\.js}?\"");
    private static final Pattern WEB_JS = Pattern.compile("<script src=\"/js/web\\.js\"[^>]*></script>");
    private static final Pattern URL_JAVASCRIPT = Pattern.compile("(href|src|action)\\s*=\\s*\"\\s*javascript:", Pattern.CASE_INSENSITIVE);
    private static final Pattern IMAGEN = Pattern.compile("<img[^>]*>");
    private static final Pattern BOOTSTRAP_JS = Pattern.compile("<script src=\"/vendor/bootstrap/js/bootstrap\\.bundle\\.min\\.js\"[^>]*></script>");
    private static final Pattern ESTILO_EN_LINEA = Pattern.compile("\\sstyle\\s*=|<style|th:style", Pattern.CASE_INSENSITIVE);
    private static final Pattern EVENTO_EN_LINEA = Pattern.compile("\\s(th:)?on[a-z]+\\s*=", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATRIBUTO_THYMELEAF = Pattern.compile("\\sth:[a-z]+\\s*=");
    private static final Pattern RECURSO_EXTERNO = Pattern.compile("(src|href)\\s*=\\s*\"(https?:)?//", Pattern.CASE_INSENSITIVE);

    @Autowired private MockMvc mvc;
    @Autowired private ComprobanteRepository comprobantes;
    @Autowired private PagoRepository pagos;
    @Autowired private ServicioRepository servicios;
    @MockitoBean private NotificacionService notificacionService;

    private static List<String> problemas(String nombre, String html) {
        List<String> encontrados = new ArrayList<>();
        int etiquetas = contar(html.toLowerCase(), "<script");
        int locales = 0;
        Matcher script = SCRIPT.matcher(html);
        while (script.find()) {
            if (SCRIPT_LOCAL.matcher(script.group(1)).find() && script.group(2).isBlank()) locales++;
        }
        if (etiquetas != locales) encontrados.add(nombre + ": tiene un <script> en línea o que no sale de /vendor o /js");
        if (URL_JAVASCRIPT.matcher(html).find()) encontrados.add(nombre + ": tiene un enlace javascript:");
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

    private String pagina(String ruta) throws Exception {
        return mvc.perform(get(ruta)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static String etiqueta(String html, String marca) {
        int i = html.indexOf(marca);
        assertTrue(i >= 0, "No se encontró " + marca);
        int inicio = html.lastIndexOf('<', i);
        int fin = html.indexOf('>', i);
        return html.substring(inicio, fin + 1);
    }

    @Test
    @DisplayName("Cada página /web carga web.js (inicializa tooltip y popover) desde /js, después del bundle de Bootstrap y una sola vez")
    void scriptPropio() throws Exception {
        for (String ruta : PAGINAS) {
            String html = pagina(ruta);
            Matcher propio = WEB_JS.matcher(html);
            assertTrue(propio.find(), ruta + " no carga /js/web.js");
            int posicion = propio.start();
            assertFalse(propio.find(), ruta + " carga /js/web.js dos veces");
            Matcher bundle = BOOTSTRAP_JS.matcher(html);
            assertTrue(bundle.find() && bundle.start() < posicion, ruta + " carga web.js antes que Bootstrap");
        }
        MockHttpServletResponse js = mvc.perform(get("/js/web.js")).andReturn().getResponse();
        assertEquals(200, js.getStatus());
        String codigo = js.getContentAsString(StandardCharsets.UTF_8);
        assertTrue(codigo.contains("bootstrap.Tooltip.getOrCreateInstance"));
        assertTrue(codigo.contains("bootstrap.Popover.getOrCreateInstance"));
        assertFalse(codigo.contains("eval(") || codigo.contains("innerHTML") || codigo.contains("new Function"));
    }

    @Test
    @DisplayName("/web/contacto tiene el modal «¿Cómo usamos tus datos?», el acordeón de preguntas y el tooltip con el formato del celular")
    void contactoComponentes() throws Exception {
        String html = pagina("/web/contacto");
        assertTrue(html.contains("data-bs-toggle=\"modal\" data-bs-target=\"#modal-datos\">¿Cómo usamos tus datos?</button>"));
        String modal = etiqueta(html, "id=\"modal-datos\"");
        assertTrue(modal.contains("class=\"modal fade\"") && modal.contains("aria-labelledby=\"modal-datos-titulo\"") && modal.contains("tabindex=\"-1\""), modal);
        assertTrue(html.contains("id=\"modal-datos-titulo\">¿Cómo usamos tus datos?</h2>"));
        assertTrue(html.contains("data-bs-dismiss=\"modal\""));
        assertTrue(html.contains("class=\"accordion\" id=\"preguntas-contacto\""));
        assertEquals(4, contar(html, "data-bs-parent=\"#preguntas-contacto\""));
        assertTrue(html.contains("Hasta " + ContactoService.MAXIMO_POR_CORREO_HORA + " por hora con el mismo correo y hasta " + ContactoService.MAXIMO_POR_IP_HORA + " por hora desde la misma conexión."));
        String celular = etiqueta(html, "id=\"telefono\"");
        assertTrue(celular.contains("data-bs-toggle=\"tooltip\""), celular);
        assertTrue(celular.contains("data-bs-title=\"9 dígitos que empiezan con 9, sin espacios ni +51\""), celular);
        assertTrue(html.contains("<label class=\"form-label\" for=\"telefono\">Celular"));
    }

    @Test
    @DisplayName("/web/verificar: popover «¿Dónde está el código?»; auténtico en tarjeta verde con insignia y tabla; inexistente en alerta roja")
    void verificarComponentes() throws Exception {
        String buscador = pagina("/web/verificar");
        String disparador = etiqueta(buscador, "data-bs-toggle=\"popover\"");
        assertTrue(disparador.contains("data-bs-title=\"¿Dónde está el código?\""), disparador);
        assertTrue(disparador.contains("data-bs-trigger=\"focus\"") && disparador.contains("tabindex=\"0\""), disparador);
        assertTrue(disparador.contains("verificar="), disparador);

        Pago pago = new Pago();
        pago.setUsuario_id(1);
        pago.setMonto(new BigDecimal("30.00"));
        pago.setFecha(LocalDateTime.of(2026, 11, 28, 16, 45));
        pago.setMetodo("Efectivo");
        pago = pagos.save(pago);
        Comprobante c = new Comprobante();
        c.setPago_id(pago.getId());
        c.setTipo("Boleta");
        c.setNumero("B001-PW" + pago.getId());
        c.setCodigo_verificacion(UUID.randomUUID().toString());
        c = comprobantes.save(c);
        try {
            String autentico = pagina("/web/verificar/" + c.getCodigo_verificacion());
            assertTrue(autentico.contains("class=\"card border-success web-tarjeta\""));
            assertTrue(autentico.contains("class=\"card-header text-bg-success"));
            assertTrue(autentico.contains(">Verificado</span>"));
            assertTrue(autentico.contains("<table class=\"table table-striped mb-0 web-tabla-datos\">"));
            assertTrue(autentico.contains("<th scope=\"row\">Número</th><td>B001-PW" + pago.getId() + "</td>"));
            assertTrue(autentico.contains("<td>S/ 30.00</td>"));
            assertFalse(autentico.contains("alert-danger"));
        } finally {
            comprobantes.delete(c);
            pagos.delete(pago);
        }

        String inexistente = pagina("/web/verificar/" + UUID.randomUUID());
        assertTrue(inexistente.contains("class=\"alert alert-danger\" role=\"alert\""));
        assertFalse(inexistente.contains("<table"));
        assertFalse(inexistente.contains("border-success"));
    }

    @Test
    @DisplayName("/web/blog tiene un carrusel con las fotos locales de img/fotos, con texto alternativo y controles")
    void blogCarrusel() throws Exception {
        String html = pagina("/web/blog");
        String carrusel = etiqueta(html, "id=\"carrusel-blog\"");
        assertTrue(carrusel.contains("class=\"carousel slide") && carrusel.contains("data-bs-ride=\"carousel\""), carrusel);
        assertEquals(5, contar(html, "class=\"carousel-item"));
        assertEquals(1, contar(html, "class=\"carousel-item active\""));
        assertEquals(5, contar(html, "data-bs-slide-to="));
        assertTrue(html.contains("data-bs-slide=\"prev\"") && html.contains("data-bs-slide=\"next\""));
        int inicio = html.indexOf("id=\"carrusel-blog\"");
        String zona = html.substring(inicio, html.indexOf("data-bs-slide=\"next\"", inicio));
        Matcher img = IMAGEN.matcher(zona);
        int fotos = 0;
        while (img.find()) {
            String etiquetaImg = img.group();
            Matcher src = Pattern.compile("src=\"(/img/fotos/[a-z-]+\\.jpg)\"").matcher(etiquetaImg);
            assertTrue(src.find(), "Imagen fuera de /img/fotos: " + etiquetaImg);
            assertTrue(Pattern.compile("alt=\"[^\"]{5,}\"").matcher(etiquetaImg).find(), "Imagen sin texto alternativo: " + etiquetaImg);
            MockHttpServletResponse foto = mvc.perform(get(src.group(1))).andReturn().getResponse();
            assertEquals(200, foto.getStatus(), src.group(1));
            assertTrue(foto.getContentType().startsWith("image/jpeg"), src.group(1));
            fotos++;
        }
        assertEquals(5, fotos);
    }

    @Test
    @DisplayName("/web/servicios muestra una grilla de tarjetas por tipo de servicio con cantidad y precio desde")
    void serviciosTarjetas() throws Exception {
        List<Servicio> creados = new ArrayList<>();
        String sufijo = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        String[][] datos = {{"TipoA" + sufijo, "40"}, {"TipoA" + sufijo, "55.5"}, {"TipoB" + sufijo, "120"}};
        for (String[] d : datos) {
            Servicio s = new Servicio();
            s.setNombre("Servicio " + d[0] + " " + d[1]);
            s.setTipo(d[0]);
            s.setPrecio_base(new BigDecimal(d[1]));
            s.setDuracion_min(30);
            s.setActivo(true);
            creados.add(servicios.save(s));
        }
        try {
            String html = pagina("/web/servicios");
            assertTrue(contar(html, "<div class=\"col-12 col-md-6 col-lg-4\">") >= 2);
            assertTrue(html.contains("<h2 class=\"h5 card-title\">TipoA" + sufijo + "</h2>"));
            assertTrue(html.contains("<h2 class=\"h5 card-title\">TipoB" + sufijo + "</h2>"));
            int a = html.indexOf("TipoA" + sufijo + "</h2>");
            assertTrue(html.indexOf("2 servicios", a) > a && html.indexOf("Desde S/ 40.00", a) > a);
            int b = html.indexOf("TipoB" + sufijo + "</h2>");
            assertTrue(html.indexOf("1 servicio", b) > b && html.indexOf("Desde S/ 120.00", b) > b);
            assertTrue(html.contains("class=\"card web-tarjeta h-100 web-tarjeta-tipo\""));
        } finally {
            servicios.deleteAll(creados);
        }
    }

    @Test
    @DisplayName("Tooltips y popovers de /web usan solo texto: sin data-bs-html, sin plantillas propias y sin etiquetas en el contenido")
    void tooltipsSoloTexto() throws Exception {
        Resource[] plantillas = new PathMatchingResourcePatternResolver().getResources("classpath:/templates/web/*.html");
        Pattern contenido = Pattern.compile("data-bs-(title|content)=\"([^\"]*)\"");
        int encontrados = 0;
        for (Resource r : plantillas) {
            String html = r.getContentAsString(StandardCharsets.UTF_8);
            assertFalse(html.contains("data-bs-html") || html.contains("data-bs-template") || html.contains("data-bs-sanitize"), r.getFilename());
            Matcher m = contenido.matcher(html);
            while (m.find()) {
                assertFalse(m.group(2).contains("<") || m.group(2).contains(">"), r.getFilename() + ": " + m.group(2));
                encontrados++;
            }
        }
        assertTrue(encontrados >= 3, "Se esperaban al menos el tooltip y el popover con título y contenido");
    }
}
