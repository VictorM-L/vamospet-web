package com.vamospet.backend.controlador.web;

import com.vamospet.backend.dto.ComprobanteVerificado;
import com.vamospet.backend.modelo.Comprobante;
import com.vamospet.backend.modelo.Pago;
import com.vamospet.backend.repositorio.ComprobanteRepository;
import com.vamospet.backend.repositorio.PagoRepository;
import com.vamospet.backend.servicio.VerificacionComprobanteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebVerificarIT {

    @Autowired private MockMvc mvc;
    @Autowired private ComprobanteRepository comprobantes;
    @Autowired private PagoRepository pagos;

    private String codigo;
    private String numero;

    @BeforeEach
    void datos() {
        Pago pago = new Pago();
        pago.setUsuario_id(1);
        pago.setMonto(new BigDecimal("45.50"));
        pago.setFecha(LocalDateTime.of(2026, 11, 20, 10, 30));
        pago.setMetodo("Efectivo");
        pago = pagos.save(pago);
        codigo = UUID.randomUUID().toString();
        numero = "B001-" + Math.abs(codigo.hashCode() % 1000000);
        Comprobante c = new Comprobante();
        c.setPago_id(pago.getId());
        c.setTipo("Boleta");
        c.setNumero(numero);
        c.setCodigo_verificacion(codigo);
        comprobantes.save(c);
    }

    @Test
    @DisplayName("Un código real muestra la vista con 'Comprobante auténtico' y los datos del pago")
    void autentico() throws Exception {
        mvc.perform(get("/web/verificar/" + codigo))
                .andExpect(status().isOk())
                .andExpect(view().name(WebVerificarController.VISTA))
                .andExpect(model().attribute("consultado", true))
                .andExpect(model().attribute("autentico", true))
                .andExpect(model().attribute("comprobante", instanceOf(ComprobanteVerificado.class)))
                .andExpect(model().attributeExists("clinica"))
                .andExpect(content().string(containsString("Comprobante auténtico")))
                .andExpect(content().string(containsString(numero)))
                .andExpect(content().string(containsString("S/ 45.50")))
                .andExpect(content().string(containsString("20/11/2026 10:30")))
                .andExpect(content().string(containsString(VerificacionComprobanteService.EMISOR)))
                .andExpect(content().string(not(containsString("No encontramos este comprobante"))));
    }

    @Test
    @DisplayName("Un código que no existe responde 404 con la misma vista y el aviso de no encontrado")
    void noExiste() throws Exception {
        mvc.perform(get("/web/verificar/" + UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(view().name(WebVerificarController.VISTA))
                .andExpect(model().attribute("autentico", false))
                .andExpect(model().attribute("comprobante", nullValue()))
                .andExpect(content().string(containsString("No encontramos este comprobante")))
                .andExpect(content().string(not(containsString("Comprobante auténtico"))));
    }

    @Test
    @DisplayName("Sin código muestra solo el buscador; con ?codigo= redirige a /web/verificar/{codigo}")
    void buscador() throws Exception {
        mvc.perform(get("/web/verificar"))
                .andExpect(status().isOk())
                .andExpect(view().name(WebVerificarController.VISTA))
                .andExpect(model().attribute("consultado", false))
                .andExpect(content().string(containsString("name=\"codigo\"")))
                .andExpect(content().string(not(containsString("Comprobante auténtico"))))
                .andExpect(content().string(not(containsString("No encontramos este comprobante"))));
        mvc.perform(get("/web/verificar").param("codigo", "  " + codigo + " "))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/web/verificar/" + codigo));
    }

    @Test
    @DisplayName("Un código con HTML se muestra escapado y no se ejecuta")
    void codigoEscapado() throws Exception {
        mvc.perform(get("/web/verificar/{codigo}", "<b>x"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(not(containsString("<b>x"))))
                .andExpect(content().string(containsString("&lt;b&gt;x")));
    }

    @Test
    @DisplayName("La API JSON de verificación sigue respondiendo igual con el servicio compartido")
    void apiSigueIgual() throws Exception {
        mvc.perform(get("/api/comprobantes/verificar/" + codigo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valido").value(true))
                .andExpect(jsonPath("$.tipo").value("Boleta"))
                .andExpect(jsonPath("$.numero").value(numero))
                .andExpect(jsonPath("$.monto").value(45.5))
                .andExpect(jsonPath("$.fecha").value("20/11/2026 10:30"))
                .andExpect(jsonPath("$.emisor").value(VerificacionComprobanteService.EMISOR));
        mvc.perform(get("/api/comprobantes/verificar/" + UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.valido").value(false));
    }
}
