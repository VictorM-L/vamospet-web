package com.vamospet.backend.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormularioContactoTest {

    private static ValidatorFactory fabrica;
    private static Validator validador;

    @BeforeAll
    static void iniciar() {
        fabrica = Validation.buildDefaultValidatorFactory();
        validador = fabrica.getValidator();
    }

    @AfterAll
    static void cerrar() {
        fabrica.close();
    }

    private static FormularioContacto formulario(String nombre, String correo, String telefono, String asunto, String mensaje) {
        FormularioContacto f = new FormularioContacto();
        f.setNombre(nombre);
        f.setCorreo(correo);
        f.setTelefono(telefono);
        f.setAsunto(asunto);
        f.setMensaje(mensaje);
        return f;
    }

    private static <T> Map<String, Set<String>> mensajes(Set<ConstraintViolation<T>> violaciones) {
        Map<String, Set<String>> porCampo = new TreeMap<>();
        for (ConstraintViolation<T> v : violaciones) {
            porCampo.computeIfAbsent(v.getPropertyPath().toString(), k -> new TreeSet<>()).add(v.getMessage());
        }
        return porCampo;
    }

    @Test
    @DisplayName("El formulario web valida exactamente igual que la API de contacto, campo por campo")
    void mismasReglasQueLaApi() {
        String[][] casos = {
                {null, null, null, null, null},
                {"", "", "", "", ""},
                {"A", "sin-arroba", "12345", "Spam", "corto"},
                {"Ana  Ruiz", "ana@correo", "812345678", "otro", "Mensaje suficiente"},
                {"Ana1", "a".repeat(151) + "@x.pe", "9123456789", "Emergencia ", "x".repeat(2001)},
                {"Ana Ruiz", "ana@correo.pe", "", "Consulta sobre farmacia", "Necesito saber si hay stock."},
                {"Ana Ruiz", "ana@correo.pe", "987654321", "Agendar una cita", "Una cita para el lunes, por favor."}
        };
        for (String[] c : casos) {
            FormularioContacto f = formulario(c[0], c[1], c[2], c[3], c[4]);
            Map<String, Set<String>> web = mensajes(validador.validate(f));
            Map<String, Set<String>> api = mensajes(validador.validate(f.comoSolicitud()));
            assertEquals(api, web, "Distinto resultado para " + String.join(" | ", String.valueOf(c[0]), String.valueOf(c[1]), String.valueOf(c[3])));
        }
    }

    @Test
    @DisplayName("La lista de motivos del formulario es la misma que acepta la API")
    void motivosAceptados() {
        for (String asunto : ContactoRequest.ASUNTOS) {
            FormularioContacto f = formulario("Ana Ruiz", "ana@correo.pe", "", asunto, "Mensaje de prueba válido.");
            assertTrue(validador.validate(f.comoSolicitud()).isEmpty(), asunto);
        }
        assertEquals(4, ContactoRequest.ASUNTOS.size());
    }

    @Test
    @DisplayName("comoSolicitud copia todos los campos, incluido el campo trampa")
    void copiaCampos() {
        FormularioContacto f = formulario("Ana Ruiz", "ana@correo.pe", "987654321", "Otro", "Mensaje de prueba válido.");
        f.setSitioWeb("http://spam.test");
        ContactoRequest r = f.comoSolicitud();
        assertEquals("Ana Ruiz", r.nombre());
        assertEquals("ana@correo.pe", r.correo());
        assertEquals("987654321", r.telefono());
        assertEquals("Otro", r.asunto());
        assertEquals("Mensaje de prueba válido.", r.mensaje());
        assertEquals("http://spam.test", r.sitio_web());
    }
}
