# Pruebas de seguridad

Resumen de cómo se protegen la API y las páginas `/web/**`, y cómo se comprueba. Las pruebas automáticas están en `backend/src/test` y corren con `.\mvnw.cmd test`: 413 pruebas, 0 fallos. La colección de Postman pasa 63/63.

## 1. Inyección SQL

**Cómo se evita.** Todas las consultas pasan por Spring Data JPA con parámetros enlazados (consultas derivadas como `findAllByCorreoIgnoreCase` o `@Query` con `:parametro`). En ningún lugar se arma SQL concatenando texto del usuario. Los identificadores numéricos se convierten a `Integer` antes de llegar al servicio: si llega texto, Spring responde 400.

**Cómo se prueba** (`SeguridadIT`):

| Caso | Entrada | Resultado esperado |
|---|---|---|
| Login, contraseña | `' OR '1'='1`, `' OR 1=1; DROP TABLE usuario; --` y otras | 401, la tabla `usuario` queda igual |
| Login, correo | `admin@seguro.test' --` y otras | 401 |
| Consulta de duplicados | `?correo=' OR '1'='1`, `?dni=1' OR '1'='1` | `{"existe": false}` |
| Búsqueda por DNI | `/buscar-dni/63000003' OR '1'='1` | 404 |
| Filtro numérico | `?mascotaId=1 OR 1=1`, `/mascotas/usuario/1 OR 1=1` | 400 |
| Filtro de texto | `?estados=Pendiente') OR ('1'='1` | 200 con lista vacía |

La colección de Postman repite el caso del login (carpeta `6. Seguridad`).

## 2. XSS (cross-site scripting)

**Cómo se evita.**
- El servidor guarda el texto tal cual y lo devuelve como JSON (`application/json`, con `X-Content-Type-Options: nosniff`), nunca como HTML.
- El frontend pinta todo dato del usuario con `esc()` (`app.js`), que convierte `< > & " '` en entidades: el texto se ve, no se ejecuta.
- Nombres de personas solo aceptan letras y espacios (`ReglasCuenta.NOMBRE`), en la página y en el servidor.
- La política de contenido (`Content-Security-Policy`) solo permite scripts del propio servidor, sin orígenes externos, y bloquea `object` y el uso de la página dentro de un iframe ajeno.
- Las plantillas Thymeleaf de `/web/**` escapan todo con `th:text` y `th:field`.

**Cómo se prueba.**
- `SeguridadIT.xssContacto`: se envía `<script>…</script><img src=x onerror=…>` por el formulario de contacto; se guarda como texto y la bandeja responde JSON.
- `SeguridadIT.xssNombre`: el registro rechaza `<b>Ana</b>`.
- `smoke10.js` (jsdom): la bandeja de mensajes muestra ese texto sin crear etiquetas ni ejecutar el script.
- `WebContactoIT.escapaTexto` y `WebVerificarIT.codigoEscapado`: en las páginas `/web/**` el HTML enviado se muestra escapado.

**Límite conocido.** En la SPA (`index.html` y `frontend/vistas/`) la política permite `'unsafe-inline'` en scripts y estilos, porque las vistas usan `<script>` dentro del HTML y atributos `onclick` y `style`. Retirarlo exigiría mover todo el JavaScript de las vistas a archivos `.js`; queda como mejora. Las páginas Thymeleaf de `/web/**` ya tienen una política estricta propia (`POLITICA_PAGINAS_WEB`: `script-src 'self'; style-src 'self'`, sin `'unsafe-inline'`): no llevan scripts, estilos, eventos ni enlaces `javascript:` en línea. Bootstrap 5.3.9 se carga desde `frontend/vendor/bootstrap/`, sin CDN, y la única inicialización propia (tooltips y popovers) está en el archivo externo `/js/web.js`; el modal, el acordeón y el carrusel funcionan con atributos `data-bs-*`. Los tooltips y popovers solo llevan texto (sin `data-bs-html`). `PaginasWebIT` lo comprueba en cada plantilla y en cada página.

## 3. CSRF

### 3.1 API (`/api/**`): desactivado, con justificación

Un ataque CSRF funciona cuando el navegador **añade solo** una credencial (una cookie de sesión) a una petición que dispara otro sitio. En la API de Vamos Pet:

1. La API no crea sesión ni cookies (`SessionCreationPolicy.STATELESS`). El login responde el token en el cuerpo JSON, sin `Set-Cookie`.
2. El token viaja en la cabecera `Authorization: Bearer`, que el navegador **no** agrega por su cuenta: solo la pone nuestro `app.js`, leyendo el token de `localStorage`, que otro sitio no puede leer.
3. Una petición desde otro sitio llega sin token y recibe 401.

Por eso la protección CSRF de Spring (pensada para formularios con sesión) se deja desactivada **solo** en esta API sin estado.

**Cómo se prueba.** `SeguridadIT.sinSesionNiCookies`: el login no envía cookies, una petición autenticada no crea sesión y una compra enviada con `Origin: https://sitio-ajeno.example` sin token responde 401.

### 3.2 Páginas `/web/**`: activado

El formulario de `/web/contacto` se envía desde el navegador con un POST normal, así que su cadena de seguridad (`paginasWeb` en `SecurityConfig`) sí usa CSRF:

- El token va en la cookie `XSRF-TOKEN` (`CookieCsrfTokenRepository`), con `HttpOnly` y `SameSite=Lax`, y Thymeleaf pone el campo oculto `_csrf` en el formulario. No se crea sesión en el servidor.
- Un envío sin el token del formulario responde 403 y no guarda nada.

**Cómo se prueba.** `WebContactoIT.sinCsrf` (403 sin token), `PaginasWebIT.sinSesion` (sin `JSESSIONID`) y `PaginasWebIT.cookieCsrfSameSiteLax` (el `Set-Cookie` de `XSRF-TOKEN` lleva `SameSite=Lax`).

## 4. Sesión y acceso

| Medida | Prueba |
|---|---|
| Token vencido, alterado, revocado o ausente: 401 | `JwtServiceTest`, `SesionIT`, `MatrizAccesoIT`, `RolesSpringSecurityIT` |
| Rol sin permiso o dato ajeno: 403 (183 operaciones de la API) | `MatrizAccesoIT`, `IdentidadPorTokenIT`, `RolesSpringSecurityIT` |
| La identidad nunca sale de un parámetro de la URL | `MatrizAccesoIT.ningunaIdentidadPorParametro` |
| Bloqueo del login: 5 intentos fallidos → 15 minutos | `IntentosLoginServiceTest`, `SeguridadIT.bloqueoLogin` |
| `/actuator/health` solo Admin | `SeguridadIT.actuatorSoloAdmin`, `RolesSpringSecurityIT.actuatorSinCambios` |
| Contraseñas con BCrypt | `ClaveServiceTest`, `CuentaControllerIT` |

El bloqueo del login se guarda en memoria: reiniciar el backend lo libera. Recuperar la contraseña también libera el correo.

`PermisosApi` tiene 189 reglas: las 183 operaciones de la API y las 6 rutas públicas de las páginas `/web/**`.

## 5. Roles con Spring Security

El control de acceso tiene dos capas que trabajan juntas:

1. **Spring Security (rol grueso).** `FiltroJwt` valida el token y carga el rol del usuario desde la base como autoridad: `ROLE_ADMIN`, `ROLE_CLIENTE`, `ROLE_VETERINARIO` o `ROLE_AUXILIAR`. Una cuenta dada de baja o inexistente queda sin autoridades. En `SecurityConfig`, 14 reglas `hasRole` / `hasAnyRole`, escritas antes del `permitAll()`, cubren 60 rutas de la API.
2. **`PermisosApi` + `InterceptorPermisos` (regla fina).** Siguen decidiendo cada operación por método y ruta, y "solo sus propios datos" (mascotas, citas, pedidos y pagos del cliente). No se retiró ninguna regla.

Spring Security nunca es más estricto que `PermisosApi`: en cada ruta deja pasar a los mismos roles o a más, y el interceptor termina de filtrar.

| Regla en `SecurityConfig` | Roles |
|---|---|
| `/api/roles/**`, `/api/reportes/formal/**` | ADMIN |
| Alta y restablecimiento de personal, cambio de rol y de grooming, crear, ocultar o reactivar servicios, especialidades y artículos, horarios, `PUT /api/configuracion`, especialidades del veterinario, avisos manuales | ADMIN |
| `/api/veterinario/**` | VETERINARIO, ADMIN |
| `POST /api/historial`, `POST /api/vacunas` | VETERINARIO |
| `GET /api/historial/**`, `GET /api/vacunas/**` | ADMIN, CLIENTE, VETERINARIO |
| `GET /api/auxiliar/**` (emergencias pendientes y ticket) | AUXILIAR, VETERINARIO, ADMIN |
| Resto de `/api/auxiliar/**` | AUXILIAR |
| `GET` de lotes, movimientos de stock, proveedores, compras, devoluciones y reportes de inventario | AUXILIAR, ADMIN |
| Escritura en lotes, movimientos de stock, proveedores, compras y devoluciones | AUXILIAR |
| `/api/cliente/**` | CLIENTE |
| Todo lo demás | `permitAll()`; decide `PermisosApi` |

Las respuestas son las mismas que da el interceptor (`RespuestaSeguridad`): 401 "Inicia sesión para continuar." sin token, 401 "Tu sesión expiró o no es válida. Vuelve a iniciar sesión." con token vencido o alterado, 401 "Tu cuenta no está habilitada…" con la cuenta de baja y 403 "Tu rol no tiene permiso para esta operación." con un rol equivocado.

**Pruebas 401/403.**

| Prueba | Qué demuestra |
|---|---|
| `FiltroJwtTest` (9) | Cada rol se carga como `ROLE_…`; cuenta de baja, usuario inexistente o rol desconocido quedan sin autoridades; token alterado o sin `Bearer` no autentica |
| `RolesSpringSecurityIT.rolEquivocadoDa403` | 16 casos de 403 cortados por Spring Security antes del controlador: Cliente en `/api/roles` y en el reporte formal, Auxiliar en `/api/veterinario/cirugias/agendar`, Veterinario en `/api/auxiliar/emergencia/registrar`, Admin en `/api/cliente/vincular-mascota`, entre otros |
| `RolesSpringSecurityIT.rolCorrectoPasa` | El rol correcto pasa: Admin en `/api/roles`, Veterinario en `/api/auxiliar/emergencia/pendientes` |
| `RolesSpringSecurityIT.nuncaMasEstrictoQuePermisosApi` | Recorre las reglas de `PermisosApi`: ninguna ruta pública ni ningún rol permitido queda bloqueado por Spring Security |
| `RolesSpringSecurityIT.mismo403QueElInterceptor`, `mismo401QueElInterceptor`, `cuentaDeBaja` | Mismo código, tipo de contenido y cuerpo JSON que el interceptor |
| `MatrizAccesoIT` | Cada endpoint con cada rol ajeno responde 403 y sin token responde 401 |

## 6. Análisis con OWASP ZAP 2.17.0

Se analizó `http://localhost:8080` con el backend en perfil `dev`: un escaneo sin sesión y otro con el token del Admin (cabecera `Authorization: Bearer <token>` agregada con **Tools → Options → Replacer**). Los reportes HTML van en `docs/evidencias/etapa-9/` (`zap-sin-sesion.html` y `zap-con-token.html`).

### 6.1 Sin sesión

| Riesgo | Alertas |
|---|---|
| Alto | 0 |
| Medio | 2 |
| Bajo | 0 |
| Informativo | 2 |

Las 2 alertas medias son la política de contenido con `'unsafe-inline'` en la SPA: es el límite conocido de la sección 2. Las páginas `/web/**`, con su política estricta, salen sin alertas.

### 6.2 Con token (Admin)

Sin alertas altas. Hallazgos propios del sistema y su tratamiento:

| Hallazgo | Tratamiento |
|---|---|
| CSP con `'unsafe-inline'` en la SPA | Límite conocido (sección 2); `/web/**` ya usa la política estricta |
| Token JWT guardado en `localStorage` | Decisión de diseño de la SPA (la API no usa cookies, ver 3.1). Se mitiga con un token de vida corta: 20 minutos sin actividad para el cliente y 8 horas como máximo para el personal; cerrar sesión lo invalida en el servidor, y los datos del usuario se pintan escapados con `esc()` |
| Datos de la sesión en `localStorage` | Misma decisión y mitigación que el token |

Las alertas de HSTS, `unsafe-eval`, SRI y cabeceras de respuesta provienen de recursos de terceros (Google Maps, Edge, Microsoft), no del servidor de Vamos Pet, y quedan fuera de alcance. HSTS corresponde cuando el sistema se publique con HTTPS (`docs/DESPLIEGUE.md`, sección 7).

### 6.3 Corregido tras el análisis

- La cookie `XSRF-TOKEN` de las páginas `/web/**` sale con `SameSite=Lax` (`CookieCsrfTokenRepository` con `setCookieCustomizer` en la cadena `paginasWeb`). Prueba: `PaginasWebIT.cookieCsrfSameSiteLax`.

### 6.4 Cómo repetir el análisis

1. Instala ZAP (https://www.zaproxy.org) y arranca el backend con el perfil `dev`.
2. **Automated Scan** sobre `http://localhost:8080` y guarda el reporte como `zap-sin-sesion.html`.
3. Inicia sesión como Admin en Postman, copia el token y agrega en **Tools → Options → Replacer** una regla que ponga la cabecera `Authorization` con el valor `Bearer <token>`. Repite el escaneo y guarda `zap-con-token.html`.
4. Compara cada alerta media o alta con las tablas de esta sección.
