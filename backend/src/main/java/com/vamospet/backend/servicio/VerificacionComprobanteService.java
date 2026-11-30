package com.vamospet.backend.servicio;

import com.vamospet.backend.dto.ComprobanteVerificado;
import com.vamospet.backend.modelo.Pago;
import com.vamospet.backend.repositorio.ComprobanteRepository;
import com.vamospet.backend.repositorio.PagoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class VerificacionComprobanteService {

    public static final String EMISOR = "Vamos Pet Clínica Veterinaria";
    public static final int LARGO_MAXIMO_CODIGO = 64;

    @Autowired private ComprobanteRepository comprobantes;
    @Autowired private PagoRepository pagos;

    public Optional<ComprobanteVerificado> verificar(String codigo) {
        if (codigo == null || codigo.isBlank() || codigo.trim().length() > LARGO_MAXIMO_CODIGO) return Optional.empty();
        return comprobantes.buscarPorCodigo(codigo.trim()).map(c -> {
            Pago pago = c.getPago_id() == null ? null : pagos.findById(c.getPago_id()).orElse(null);
            return new ComprobanteVerificado(c.getTipo(), c.getNumero(),
                    pago == null ? null : pago.getMonto(),
                    pago == null ? null : pago.getFecha(),
                    EMISOR);
        });
    }
}
