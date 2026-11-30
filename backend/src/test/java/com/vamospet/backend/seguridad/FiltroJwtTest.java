package com.vamospet.backend.seguridad;

import com.vamospet.backend.ConToken;
import com.vamospet.backend.modelo.Usuario;
import com.vamospet.backend.permisos.Rol;
import com.vamospet.backend.repositorio.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FiltroJwtTest {

    private UsuarioRepository usuarios;
    private FiltroJwt filtro;

    @BeforeEach
    void preparar() {
        SecurityContextHolder.clearContext();
        usuarios = mock(UsuarioRepository.class);
        filtro = new FiltroJwt(ConToken.JWT, usuarios);
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private Usuario usuario(int id, Integer rolId, boolean activo) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setRol_id(rolId);
        u.setActivo(activo);
        when(usuarios.findById(id)).thenReturn(Optional.of(u));
        return u;
    }

    private MockHttpServletRequest pasar(String cabecera) throws Exception {
        MockHttpServletRequest peticion = new MockHttpServletRequest("GET", "/api/citas");
        if (cabecera != null) peticion.addHeader("Authorization", cabecera);
        filtro.doFilter(peticion, new MockHttpServletResponse(), new MockFilterChain());
        return peticion;
    }

    private static List<String> autoridades() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Rol.class)
    @DisplayName("Con un token válido, la autoridad es ROLE_ más el rol del usuario en la base")
    void rolComoAutoridad(Rol rol) throws Exception {
        usuario(10 + rol.getId(), rol.getId(), true);
        MockHttpServletRequest peticion = pasar("Bearer " + ConToken.token(10 + rol.getId()));
        assertEquals(10 + rol.getId(), SecurityContextHolder.getContext().getAuthentication().getPrincipal());
        assertEquals(List.of("ROLE_" + rol.name()), autoridades());
        assertNull(peticion.getAttribute(FiltroJwt.ATRIBUTO_CUENTA_INHABILITADA));
    }

    @Test
    @DisplayName("Una cuenta dada de baja queda autenticada sin autoridades y marcada como inhabilitada")
    void cuentaInactiva() throws Exception {
        usuario(30, Rol.VETERINARIO.getId(), false);
        MockHttpServletRequest peticion = pasar("Bearer " + ConToken.token(30));
        assertTrue(autoridades().isEmpty());
        assertEquals(Boolean.TRUE, peticion.getAttribute(FiltroJwt.ATRIBUTO_CUENTA_INHABILITADA));
    }

    @Test
    @DisplayName("Un token de un usuario que ya no existe no recibe autoridades")
    void usuarioInexistente() throws Exception {
        when(usuarios.findById(40)).thenReturn(Optional.empty());
        MockHttpServletRequest peticion = pasar("Bearer " + ConToken.token(40));
        assertTrue(autoridades().isEmpty());
        assertEquals(Boolean.TRUE, peticion.getAttribute(FiltroJwt.ATRIBUTO_CUENTA_INHABILITADA));
    }

    @Test
    @DisplayName("Un rol desconocido no da ninguna autoridad")
    void rolDesconocido() throws Exception {
        usuario(50, 99, true);
        MockHttpServletRequest peticion = pasar("Bearer " + ConToken.token(50));
        assertTrue(autoridades().isEmpty());
        assertNull(peticion.getAttribute(FiltroJwt.ATRIBUTO_CUENTA_INHABILITADA));
    }

    @Test
    @DisplayName("Token alterado o cabecera sin Bearer: no hay autenticación y se marca como inválido")
    void tokenInvalido() throws Exception {
        MockHttpServletRequest peticion = pasar("Bearer " + ConToken.token(1) + "x");
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals(Boolean.TRUE, peticion.getAttribute(FiltroJwt.ATRIBUTO_INVALIDO));
        peticion = pasar("Basic abc");
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals(Boolean.TRUE, peticion.getAttribute(FiltroJwt.ATRIBUTO_INVALIDO));
    }

    @Test
    @DisplayName("Sin cabecera no autentica ni consulta la base")
    void sinCabecera() throws Exception {
        MockHttpServletRequest peticion = pasar(null);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertNull(peticion.getAttribute(FiltroJwt.ATRIBUTO_INVALIDO));
        verifyNoInteractions(usuarios);
    }
}
