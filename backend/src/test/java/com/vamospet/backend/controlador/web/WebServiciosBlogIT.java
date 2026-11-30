package com.vamospet.backend.controlador.web;

import com.vamospet.backend.modelo.ArticuloBlog;
import com.vamospet.backend.modelo.Servicio;
import com.vamospet.backend.repositorio.ArticuloBlogRepository;
import com.vamospet.backend.repositorio.ServicioRepository;
import com.vamospet.backend.servicio.ConfiguracionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebServiciosBlogIT {

    @Autowired private MockMvc mvc;
    @Autowired private ServicioRepository servicios;
    @Autowired private ArticuloBlogRepository articulos;
    @Autowired private ConfiguracionService configuracion;

    @BeforeEach
    void limpiar() {
        servicios.deleteAll();
        articulos.deleteAll();
    }

    private Servicio servicio(String nombre, String tipo, String precio, Integer minutos, boolean activo, boolean pagoPrevio) {
        Servicio s = new Servicio();
        s.setNombre(nombre);
        s.setDescripcion("Descripción de " + nombre);
        s.setTipo(tipo);
        s.setPrecio_base(new BigDecimal(precio));
        s.setDuracion_min(minutos);
        s.setActivo(activo);
        s.setRequiere_pago_previo(pagoPrevio);
        return servicios.save(s);
    }

    private ArticuloBlog articulo(String titulo, String contenido, LocalDateTime fecha, boolean activo) {
        ArticuloBlog a = new ArticuloBlog();
        a.setTitulo(titulo);
        a.setCategoria("Cuidados");
        a.setContenido(contenido);
        a.setAutor("Equipo Vamos Pet");
        a.setFecha_publicacion(fecha);
        a.setActivo(activo);
        return articulos.save(a);
    }

    private static String html(MvcResult r) throws Exception {
        return r.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @SuppressWarnings("unchecked")
    private static <T> List<T> lista(MvcResult r, String nombre) {
        return (List<T>) r.getModelAndView().getModel().get(nombre);
    }

    @Test
    @DisplayName("/web/servicios muestra con th:each solo los servicios activos, con precio y duración, ordenados por tipo y nombre")
    void serviciosActivos() throws Exception {
        servicio("Baño y corte", "Grooming", "45.5", 60, true, true);
        servicio("Consulta general", "Cita", "60", 30, true, false);
        servicio("Servicio retirado", "Cita", "10", 15, false, false);
        MvcResult r = mvc.perform(get("/web/servicios"))
                .andExpect(status().isOk())
                .andExpect(view().name(WebServiciosController.VISTA))
                .andExpect(model().attributeExists("servicios", "clinica"))
                .andExpect(content().string(not(containsString("Servicio retirado"))))
                .andReturn();
        List<Servicio> enModelo = lista(r, "servicios");
        assertEquals(List.of("Consulta general", "Baño y corte"), enModelo.stream().map(Servicio::getNombre).toList());
        String pagina = html(r);
        assertTrue(pagina.contains("S/ 60.00"));
        assertTrue(pagina.contains("30 min"));
        assertTrue(pagina.contains("S/ 45.50"));
        assertTrue(pagina.contains("60 min"));
        assertEquals(1, pagina.split("<span class=\"badge text-bg-warning ms-1\">Pago previo</span>", -1).length - 1);
        assertTrue(pagina.contains("<div class=\"table-responsive\">"));
        assertTrue(pagina.contains("class=\"table table-hover align-middle web-tabla\""));
        assertTrue(pagina.indexOf("Consulta general") < pagina.indexOf("Baño y corte"));
        assertFalse(pagina.contains("Todavía no hay servicios publicados."));
    }

    @Test
    @DisplayName("/web/servicios tiene el acordeón de preguntas frecuentes con datos reales de la configuración de la clínica")
    void preguntasFrecuentes() throws Exception {
        Map<String, Object> clinica = configuracion.publica();
        boolean conHorario = clinica.get("horario_atencion") != null && !clinica.get("horario_atencion").toString().isBlank();
        String pagina = mvc.perform(get("/web/servicios")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(pagina.contains("class=\"accordion\" id=\"preguntas\""));
        assertEquals(conHorario ? 5 : 4, pagina.split("data-bs-parent=\"#preguntas\"", -1).length - 1);
        assertEquals(conHorario, pagina.contains("id=\"pregunta-horario\""));
        assertTrue(pagina.contains("<strong>" + clinica.get("horas_cancelacion") + " horas</strong>"));
        assertTrue(pagina.contains("de " + clinica.get("hospedaje_apertura") + ":00 a " + clinica.get("hospedaje_cierre") + ":00."));
        assertEquals(Boolean.TRUE.equals(clinica.get("emergencias_24h")), pagina.contains("Sí, atendemos emergencias las 24 horas."));
    }

    @Test
    @DisplayName("/web/servicios sin servicios activos muestra el aviso y no dibuja la tabla")
    void serviciosVacio() throws Exception {
        servicio("Servicio retirado", "Cita", "10", 15, false, false);
        mvc.perform(get("/web/servicios"))
                .andExpect(status().isOk())
                .andExpect(view().name(WebServiciosController.VISTA))
                .andExpect(content().string(containsString("Todavía no hay servicios publicados.")))
                .andExpect(content().string(not(containsString("<table"))));
    }

    @Test
    @DisplayName("/web/blog muestra con th:each los artículos activos, del más reciente al más antiguo, con el texto escapado")
    void blogArticulos() throws Exception {
        articulo("Calendario de vacunas", "Las primeras vacunas van desde las seis semanas.", LocalDateTime.of(2026, 11, 2, 9, 0), true);
        articulo("Cuidado del pelaje", "Cepíllalo seguido.\n<b>Sin etiquetas</b>", LocalDateTime.of(2026, 11, 20, 9, 0), true);
        articulo("Artículo oculto", "No debe salir.", LocalDateTime.of(2026, 11, 25, 9, 0), false);
        MvcResult r = mvc.perform(get("/web/blog"))
                .andExpect(status().isOk())
                .andExpect(view().name(WebBlogController.VISTA))
                .andExpect(model().attributeExists("articulos", "clinica"))
                .andExpect(content().string(not(containsString("Artículo oculto"))))
                .andExpect(content().string(not(containsString("<b>Sin etiquetas</b>"))))
                .andExpect(content().string(containsString("&lt;b&gt;Sin etiquetas&lt;/b&gt;")))
                .andReturn();
        List<ArticuloBlog> enModelo = lista(r, "articulos");
        assertEquals(List.of("Cuidado del pelaje", "Calendario de vacunas"), enModelo.stream().map(ArticuloBlog::getTitulo).toList());
        String pagina = html(r);
        assertTrue(pagina.contains("20/11/2026"));
        assertTrue(pagina.contains("datetime=\"2026-11-02\""));
        assertEquals(2, pagina.split("<div class=\"col-12 col-md-6 col-lg-4\">", -1).length - 1);
        assertEquals(2, pagina.split("<article class=\"card web-tarjeta h-100\">", -1).length - 1);
        assertTrue(pagina.contains("<span class=\"badge text-bg-success mb-3\">Cuidados</span>"));
        assertTrue(pagina.indexOf("Cuidado del pelaje") < pagina.indexOf("Calendario de vacunas"));
        assertFalse(pagina.contains("Aún no hay artículos publicados."));
    }

    @Test
    @DisplayName("/web/blog sin artículos muestra el aviso del th:if y ningún artículo")
    void blogVacio() throws Exception {
        articulo("Artículo oculto", "No debe salir.", LocalDateTime.of(2026, 11, 25, 9, 0), false);
        mvc.perform(get("/web/blog"))
                .andExpect(status().isOk())
                .andExpect(view().name(WebBlogController.VISTA))
                .andExpect(content().string(containsString("Aún no hay artículos publicados.")))
                .andExpect(content().string(not(containsString("<article"))));
    }

    @Test
    @DisplayName("El menú común marca la página actual y enlaza las cuatro páginas /web")
    void menuComun() throws Exception {
        for (String[] p : new String[][]{{"/web/servicios", "Servicios"}, {"/web/blog", "Blog"}, {"/web/contacto", "Contacto"}, {"/web/verificar", "Verificar comprobante"}}) {
            String pagina = mvc.perform(get(p[0])).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            for (String destino : List.of("/web/servicios", "/web/blog", "/web/contacto", "/web/verificar")) {
                assertTrue(pagina.contains("href=\"" + destino + "\""), p[0] + " no enlaza " + destino);
            }
            Matcher enlace = Pattern.compile("<a[^>]*href=\"" + Pattern.quote(p[0]) + "\"[^>]*>" + Pattern.quote(p[1]) + "</a>").matcher(pagina);
            assertTrue(enlace.find(), p[0] + " no tiene su enlace en el menú");
            assertTrue(enlace.group().contains("active") && enlace.group().contains("aria-current=\"page\""), p[0] + " no marca su enlace: " + enlace.group());
            assertEquals(1, pagina.split("aria-current=\"page\"", -1).length - 1, p[0]);
        }
    }
}
