package com.vamospet.backend.controlador.web;

import com.vamospet.backend.modelo.MensajeContacto;
import com.vamospet.backend.repositorio.MensajeContactoRepository;
import com.vamospet.backend.servicio.ContactoService;
import com.vamospet.backend.servicio.NotificacionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import static com.vamospet.backend.controlador.web.FormularioWeb.conToken;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebContactoIT {

    @Autowired private MockMvc mvc;
    @Autowired private MensajeContactoRepository mensajes;
    @MockitoBean private NotificacionService notificacionService;

    @BeforeEach
    void limpiar() {
        mensajes.deleteAll();
    }

    private MockHttpServletRequestBuilder envio(String correo) {
        return post("/web/contacto")
                .param("nombre", "Lucia Torres")
                .param("correo", correo)
                .param("telefono", "987654321")
                .param("asunto", "Agendar una cita")
                .param("mensaje", "Quisiera una cita para mi perro el sábado.")
                .param("sitioWeb", "");
    }

    private void guardarPrevio(String ip, String correo) {
        MensajeContacto m = new MensajeContacto();
        m.setNombre("Previo");
        m.setCorreo(correo);
        m.setAsunto("Otro");
        m.setMensaje("Mensaje previo de la última hora.");
        m.setIp_origen(ip);
        m.setCreado_en(LocalDateTime.now().minusMinutes(10));
        mensajes.save(m);
    }

    @Test
    @DisplayName("GET /web/contacto carga la vista con el formulario, los motivos, los datos de la clínica y el token CSRF")
    void cargaFormulario() throws Exception {
        mvc.perform(get("/web/contacto"))
                .andExpect(status().isOk())
                .andExpect(view().name(WebContactoController.VISTA))
                .andExpect(model().attributeExists("contacto", "asuntos", "clinica"))
                .andExpect(model().attributeDoesNotExist("exito", "aviso"))
                .andExpect(content().string(containsString("action=\"/web/contacto\"")))
                .andExpect(content().string(containsString("name=\"_csrf\"")))
                .andExpect(content().string(containsString("Consulta sobre farmacia")))
                .andExpect(content().string(containsString("class=\"form-label\"")))
                .andExpect(content().string(containsString("class=\"form-control\"")))
                .andExpect(content().string(containsString("class=\"form-select\"")))
                .andExpect(content().string(not(containsString("is-invalid"))))
                .andExpect(content().string(not(containsString("alert-danger"))));
    }

    @Test
    @DisplayName("El formulario vacío vuelve a la vista con un error por cada campo obligatorio y no guarda nada")
    void vacioDevuelveErrores() throws Exception {
        mvc.perform(post("/web/contacto").with(conToken(mvc, "/web/contacto")))
                .andExpect(status().isBadRequest())
                .andExpect(view().name(WebContactoController.VISTA))
                .andExpect(model().attributeHasFieldErrors("contacto", "nombre", "correo", "asunto", "mensaje"))
                .andExpect(content().string(containsString("El nombre es obligatorio.")))
                .andExpect(content().string(containsString("El correo es obligatorio.")))
                .andExpect(content().string(containsString("Elige el motivo.")))
                .andExpect(content().string(containsString("Escribe tu mensaje.")))
                .andExpect(content().string(containsString("class=\"form-control is-invalid\"")))
                .andExpect(content().string(containsString("class=\"form-select is-invalid\"")))
                .andExpect(content().string(containsString("<div class=\"invalid-feedback\">El nombre es obligatorio.</div>")))
                .andExpect(content().string(containsString("class=\"alert alert-danger\"")));
        assertEquals(0, mensajes.count());
    }

    @Test
    @DisplayName("Campos enviados en blanco, como los manda el navegador: un solo mensaje por campo, el de obligatorio")
    void camposEnBlanco() throws Exception {
        String html = mvc.perform(post("/web/contacto").with(conToken(mvc, "/web/contacto"))
                        .param("nombre", "  ").param("correo", "").param("telefono", "").param("asunto", "").param("mensaje", "").param("sitioWeb", ""))
                .andExpect(status().isBadRequest())
                .andExpect(model().attributeHasFieldErrors("contacto", "nombre", "correo", "asunto", "mensaje"))
                .andExpect(model().attributeErrorCount("contacto", 4))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(html.contains("<div class=\"invalid-feedback\">El nombre es obligatorio.</div>"));
        assertTrue(html.contains("<div class=\"invalid-feedback\">El correo es obligatorio.</div>"));
        assertTrue(html.contains("<div class=\"invalid-feedback\">Escribe tu mensaje.</div>"));
        assertFalse(html.contains("entre 2 y 100 caracteres"));
        assertEquals(0, mensajes.count());
    }

    @Test
    @DisplayName("Datos inválidos: cada error sale junto a su campo y se conserva lo que el usuario escribió")
    void invalidosConservanDatos() throws Exception {
        mvc.perform(envio("correo-sin-arroba").param("telefono", "12345").with(conToken(mvc, "/web/contacto")))
                .andExpect(status().isBadRequest())
                .andExpect(model().attributeHasFieldErrorCode("contacto", "correo", "Pattern"))
                .andExpect(model().attributeHasFieldErrorCode("contacto", "telefono", "Pattern"))
                .andExpect(content().string(containsString("value=\"Lucia Torres\"")))
                .andExpect(content().string(containsString("El correo no tiene un formato válido.")));
        assertEquals(0, mensajes.count());
    }

    @Test
    @DisplayName("Un envío válido se guarda en mensaje_contacto y redirige a la página con el aviso de recibido")
    void validoGuarda() throws Exception {
        mvc.perform(envio("Lucia@Correo.test").with(conToken(mvc, "/web/contacto")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/web/contacto?enviado"));
        List<MensajeContacto> guardados = mensajes.findAll();
        assertEquals(1, guardados.size());
        MensajeContacto m = guardados.get(0);
        assertEquals("lucia@correo.test", m.getCorreo());
        assertEquals("Agendar una cita", m.getAsunto());
        assertEquals(ContactoService.NUEVO, m.getEstado());
        assertEquals("127.0.0.1", m.getIp_origen());
        mvc.perform(get("/web/contacto").param("enviado", ""))
                .andExpect(status().isOk())
                .andExpect(model().attribute("exito", WebContactoController.ENVIADO))
                .andExpect(content().string(containsString("<div class=\"alert alert-success\" role=\"status\">" + WebContactoController.ENVIADO + "</div>")));
    }

    @Test
    @DisplayName("Sin el token CSRF del formulario el envío se rechaza con 403 y no se guarda")
    void sinCsrf() throws Exception {
        mvc.perform(envio("lucia@correo.test")).andExpect(status().isForbidden());
        assertEquals(0, mensajes.count());
    }

    @Test
    @DisplayName("Límite: con 5 mensajes desde la misma conexión en la última hora, el sexto responde 429 con el aviso y no se guarda")
    void limitePorConexion() throws Exception {
        for (int i = 0; i < ContactoService.MAXIMO_POR_IP_HORA; i++) guardarPrevio("127.0.0.1", "otro" + i + "@correo.test");
        String html = mvc.perform(envio("nueva@correo.test").with(conToken(mvc, "/web/contacto")))
                .andExpect(status().isTooManyRequests())
                .andExpect(view().name(WebContactoController.VISTA))
                .andExpect(model().attribute("aviso", containsString("Recibimos varios mensajes desde tu conexión")))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(html.contains("Recibimos varios mensajes desde tu conexión en la última hora."));
        assertTrue(html.contains("value=\"nueva@correo.test\""));
        assertTrue(html.contains("class=\"alert alert-warning\""));
        assertEquals(ContactoService.MAXIMO_POR_IP_HORA, mensajes.count());
    }

    @Test
    @DisplayName("Límite por correo: el mismo remitente no puede pasar de 3 mensajes por hora aunque cambie de conexión")
    void limitePorCorreo() throws Exception {
        for (int i = 0; i < ContactoService.MAXIMO_POR_CORREO_HORA; i++) guardarPrevio("10.0.0." + i, "lucia@correo.test");
        mvc.perform(envio("lucia@correo.test").with(conToken(mvc, "/web/contacto")))
                .andExpect(status().isTooManyRequests())
                .andExpect(model().attribute("aviso", containsString("Ya recibimos tus mensajes de la última hora")));
        assertEquals(ContactoService.MAXIMO_POR_CORREO_HORA, mensajes.count());
    }

    @Test
    @DisplayName("Si un robot llena el campo trampa, la página responde como enviado pero no se guarda nada")
    void campoTrampa() throws Exception {
        mvc.perform(envio("robot@correo.test").param("sitioWeb", "http://spam.test").with(conToken(mvc, "/web/contacto")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/web/contacto?enviado"));
        assertEquals(0, mensajes.count());
    }

    @Test
    @DisplayName("El texto con HTML se muestra escapado al volver con errores, nunca como etiqueta")
    void escapaTexto() throws Exception {
        mvc.perform(envio("lucia@correo.test").param("nombre", "<script>alert(1)</script>").with(conToken(mvc, "/web/contacto")))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(not(containsString("<script>alert(1)</script>"))))
                .andExpect(content().string(containsString("&lt;script&gt;alert(1)&lt;/script&gt;")));
        assertNull(mensajes.findAll().stream().findFirst().orElse(null));
    }
}
