package com.vamospet.backend.dto;

import com.vamospet.backend.validacion.ReglasCuenta;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ContactoRequest(
        @NotBlank(message = ContactoRequest.NOMBRE_OBLIGATORIO)
        @Size(min = 2, max = 100, message = ContactoRequest.NOMBRE_LARGO)
        @Pattern(regexp = ReglasCuenta.NOMBRE, message = ReglasCuenta.NOMBRE_MSG)
        String nombre,

        @NotBlank(message = ContactoRequest.CORREO_OBLIGATORIO)
        @Size(max = 150, message = ContactoRequest.CORREO_LARGO)
        @Pattern(regexp = ReglasCuenta.CORREO, message = ReglasCuenta.CORREO_MSG)
        String correo,

        @Pattern(regexp = ReglasCuenta.TELEFONO_OPCIONAL, message = ReglasCuenta.TELEFONO_MSG)
        String telefono,

        @NotBlank(message = ContactoRequest.ASUNTO_OBLIGATORIO)
        @Pattern(regexp = ContactoRequest.ASUNTO, message = ContactoRequest.ASUNTO_MSG)
        String asunto,

        @NotBlank(message = ContactoRequest.MENSAJE_OBLIGATORIO)
        @Size(min = 10, max = 2000, message = ContactoRequest.MENSAJE_LARGO)
        String mensaje,

        String sitio_web) {

    public static final String NOMBRE_OBLIGATORIO = "El nombre es obligatorio.";
    public static final String NOMBRE_LARGO = "El nombre debe tener entre 2 y 100 caracteres.";
    public static final String CORREO_OBLIGATORIO = "El correo es obligatorio.";
    public static final String CORREO_LARGO = "El correo no puede pasar de 150 caracteres.";
    public static final String ASUNTO_OBLIGATORIO = "Elige el motivo.";
    public static final String ASUNTO = "^(Agendar una cita|Emergencia|Consulta sobre farmacia|Otro)$";
    public static final String ASUNTO_MSG = "Elige un motivo de la lista.";
    public static final String MENSAJE_OBLIGATORIO = "Escribe tu mensaje.";
    public static final String MENSAJE_LARGO = "El mensaje debe tener entre 10 y 2000 caracteres.";
    public static final List<String> ASUNTOS = List.of("Agendar una cita", "Emergencia", "Consulta sobre farmacia", "Otro");
}
