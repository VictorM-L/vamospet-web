package com.vamospet.backend.dto;

import com.vamospet.backend.validacion.ReglasCuenta;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class FormularioContacto {

    @NotBlank(message = ContactoRequest.NOMBRE_OBLIGATORIO)
    @Size(min = 2, max = 100, message = ContactoRequest.NOMBRE_LARGO)
    @Pattern(regexp = ReglasCuenta.NOMBRE, message = ReglasCuenta.NOMBRE_MSG)
    private String nombre;

    @NotBlank(message = ContactoRequest.CORREO_OBLIGATORIO)
    @Size(max = 150, message = ContactoRequest.CORREO_LARGO)
    @Pattern(regexp = ReglasCuenta.CORREO, message = ReglasCuenta.CORREO_MSG)
    private String correo;

    @Pattern(regexp = ReglasCuenta.TELEFONO_OPCIONAL, message = ReglasCuenta.TELEFONO_MSG)
    private String telefono;

    @NotBlank(message = ContactoRequest.ASUNTO_OBLIGATORIO)
    @Pattern(regexp = ContactoRequest.ASUNTO, message = ContactoRequest.ASUNTO_MSG)
    private String asunto;

    @NotBlank(message = ContactoRequest.MENSAJE_OBLIGATORIO)
    @Size(min = 10, max = 2000, message = ContactoRequest.MENSAJE_LARGO)
    private String mensaje;

    private String sitioWeb;

    public ContactoRequest comoSolicitud() {
        return new ContactoRequest(nombre, correo, telefono, asunto, mensaje, sitioWeb);
    }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
    public String getAsunto() { return asunto; }
    public void setAsunto(String asunto) { this.asunto = asunto; }
    public String getMensaje() { return mensaje; }
    public void setMensaje(String mensaje) { this.mensaje = mensaje; }
    public String getSitioWeb() { return sitioWeb; }
    public void setSitioWeb(String sitioWeb) { this.sitioWeb = sitioWeb; }
}
