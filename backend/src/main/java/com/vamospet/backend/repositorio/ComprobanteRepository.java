package com.vamospet.backend.repositorio;
import com.vamospet.backend.modelo.Comprobante;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ComprobanteRepository extends JpaRepository<Comprobante, Integer> {

    @Query("select c from Comprobante c where c.codigo_verificacion = :codigo")
    Optional<Comprobante> buscarPorCodigo(@Param("codigo") String codigo);
}
