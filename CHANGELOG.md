# Cambios de Vamos Pet

Una entrada por entrega (MK). Cada una dice qué cambió, qué scripts SQL trae y qué pruebas agrega.

## MK40 — Documentación con 413 pruebas
- README, ARQUITECTURA, SUSTENTACION, SEGURIDAD y PLAN_DE_PRUEBAS pasan a 413 pruebas, 0 fallos.
- `docs/PLAN_DE_PRUEBAS.md`: casos MW-12 a MW-17 (modal de datos, acordeón y tooltip en contacto, popover en verificación, carrusel del blog y tarjetas de servicios); MW-03 y MW-07 actualizados. 88 casos en total.
- `docs/SEGURIDAD.md`: `/js/web.js` como única inicialización propia en `/web/**` y tooltips y popovers solo con texto.

## MK39 — Bootstrap en `/web/**`, fase 2
- `/web/contacto`: modal «¿Cómo usamos tus datos?», acordeón de preguntas frecuentes (límites tomados de `ContactoService`) y tooltip con el formato del campo Celular.
- `/web/verificar`: popover «¿Dónde está el código?» (el código va dentro del QR del PDF); auténtico en tarjeta verde con insignia y tabla, inexistente en alerta roja.
- `/web/blog`: carrusel con las 5 fotos locales de `frontend/img/fotos`. `/web/servicios`: grilla de tarjetas por tipo de servicio con cantidad y precio desde (`TipoServicio`).
- `frontend/js/web.js` inicializa tooltips y popovers desde un archivo externo, cargado después del bundle de Bootstrap; sin código en línea.
- Pruebas: 6 nuevas en `PaginasWebIT` (script propio, contacto, verificación, carrusel, tarjetas y tooltips solo con texto). Total: 413 pruebas.

## MK38 — Documentación del estado final
- `docs/SEGURIDAD.md`: resultado de OWASP ZAP 2.17.0 (sin sesión: 0 altas, 2 medias, 0 bajas, 2 informativas; con token de Admin: 0 altas), CSRF en `/web/**` y nueva sección de roles con Spring Security y sus pruebas 401/403.
- `docs/PLAN_DE_PRUEBAS.md`: 11 casos del proyecto final (MW-01 a MW-11), 82 en total; E9-01, E9-02, E9-03 y MW-11 aprobados.
- README, ARQUITECTURA y SUSTENTACION con las mismas cifras: 407 pruebas, 0 fallos; Postman 63/63; 189 reglas en `PermisosApi`.

## MK37 — Cookie CSRF con SameSite=Lax
- La cookie `XSRF-TOKEN` de las páginas `/web/**` sale con `SameSite=Lax` (`CookieCsrfTokenRepository` con `setCookieCustomizer` en la cadena `paginasWeb`). Hallazgo del análisis con OWASP ZAP.
- Pruebas: `PaginasWebIT.cookieCsrfSameSiteLax`. Total: 407 pruebas, 0 fallos.

## MK36 — Roles con Spring Security
- `FiltroJwt` carga el rol del usuario como autoridad (`ROLE_ADMIN`, `ROLE_CLIENTE`, `ROLE_VETERINARIO`, `ROLE_AUXILIAR`); una cuenta de baja o inexistente queda sin autoridades.
- `SecurityConfig`: 14 reglas `hasRole`/`hasAnyRole` antes del `permitAll()`, sobre 60 rutas de la API (administración, `/api/veterinario/**`, `/api/auxiliar/**`, inventario, historial y vacunas, `/api/cliente/**`). Nunca son más estrictas que `PermisosApi`, que con `InterceptorPermisos` sigue decidiendo las reglas finas y "solo sus propios datos".
- `RespuestaSeguridad`: los 401 y 403 de Spring Security tienen el mismo mensaje JSON que los del interceptor. Actuator y `/web/**` sin cambios.
- Pruebas: `FiltroJwtTest` (9) y `RolesSpringSecurityIT` (8). Total: 406 pruebas.

## MK35 — Bootstrap 5 en las páginas `/web/**`
- Bootstrap 5.3.9 local en `frontend/vendor/bootstrap/` (CSS y bundle JS, sin CDN), cargado antes de `web.css`; licencia en `frontend/vendor/LICENCIAS.txt`. La SPA no lo usa.
- Navbar responsiva con botón de celular, rejilla, formulario con `is-invalid`/`invalid-feedback`, alertas, tabla `table-hover` y `table-responsive`, tarjetas, insignias y acordeón de preguntas frecuentes con datos de la configuración de la clínica. Paleta verde #158A55 y fuentes Poppins y Fraunces.
- El formulario de contacto web trata los campos en blanco como vacíos: un solo mensaje por campo.
- Pruebas ajustadas y nuevas en `PaginasWebIT`, `WebContactoIT` y `WebServiciosBlogIT`. Total: 389 pruebas.

## MK34 — Páginas públicas con Thymeleaf
- `spring-boot-starter-thymeleaf`, paquete `controlador.web` y plantillas en `templates/web/` con fragmento común de encabezado y pie.
- `/web/contacto` (`th:object`, `th:field`, `@Valid`, `BindingResult`, `th:errors`; guarda en `mensaje_contacto` con el límite por hora de `ContactoService`), `/web/verificar/{codigo}` (`th:if`/`th:unless`), `/web/servicios` y `/web/blog` (`th:each`).
- Cadena de seguridad propia para `/web/**`: CSP estricta sin `'unsafe-inline'`, CSRF con cookie y sin sesión. 6 reglas públicas nuevas en `PermisosApi` (189 en total); el interceptor también revisa `/web/**`.
- `VerificacionComprobanteService` compartido por la página y por `GET /api/comprobantes/verificar/{codigo}` (misma respuesta JSON). Enlaces a las páginas en el pie del sitio.
- Pruebas: `FormularioContactoTest`, `WebContactoIT`, `WebVerificarIT`, `WebServiciosBlogIT` y `PaginasWebIT`. Total: 384 pruebas.

## MK33 — Fotos locales y arreglo del registro
- Las fotos de Unsplash se reemplazan por fotos locales; la política de contenido ya no permite imágenes de Unsplash (`img-src 'self' data: blob:`).
- El registro no se enviaba cuando el paso del código estaba oculto: los campos no visibles ya no bloquean el envío (PR #8).
- Total: 356 pruebas.

## MK32 — Etapa 9, parte 2: pruebas, respaldos, despliegue y documentación
- Plan de pruebas con matriz de 71 casos (etapas 1 a 9) y plantillas de UAT, usabilidad (SUS), accesibilidad y navegadores.
- Respaldos: `herramientas/respaldo.ps1` (pg_dump con `app_lectura` y `pgpass.conf`, uploads y uploads_clinicos, carpeta con fecha, manifiesto con SHA-256, rotación de 14 días, segunda carpeta opcional), `registrar_tarea_respaldo.ps1` (tarea diaria a las 23:00) y `restaurar.ps1` (restaura en una base nueva y compara filas; con `-Activar` reemplaza la actual sin borrarla).
- Documentos: `RESPALDOS.md`, `DESPLIEGUE.md`, `SUSTENTACION.md`, `INFORME_ESQUEMA.md` y un LEEME de capturas en cada `docs/evidencias/etapa-N`.
- Mensaje de falta de stock con el producto, lo pedido, lo disponible para la venta y las unidades vencidas.
- Postman: la venta en mostrador elige un producto con lote vigente y salta la venta si no hay ninguno.
- `db/07_datos_pa'rellenar.sql` pasa a `db/07_datos_para_rellenar.sql` (mismo contenido; revisado en `db/LEEME.txt`).
- `CONTRIBUTING.md` con el prefijo `refactor:`; scripts de PowerShell guardados en UTF-8 con BOM.
- Pruebas: `VentaServiceTest.sinStockPorVencimiento`, `InventarioServiceTest.todoVencido` y `mensajeFaltante`.

## MK31 — Etapa 9, parte 1: Git, pruebas de seguridad, Postman y operación
- El JAR sirve también el frontend: todo se abre en `http://localhost:8080`. `app.js` toma la dirección de la API del propio servidor (ya no tiene `localhost:8080` escrito).
- Perfiles `dev` (por defecto; lee `frontend/` en vivo) y `prod` (usa la copia dentro del JAR). `mvn clean package` genera `backend/target/vamospet.jar`.
- `/actuator/health` solo para el Admin con token (401 sin token, 403 con otro rol). El resto de Actuator no se publica.
- Bloqueo del login: 5 intentos fallidos bloquean ese correo 15 minutos, con aviso de los intentos que quedan. Se libera al recuperar la contraseña.
- Cabeceras: política de contenido ajustada a la web servida por el JAR, `X-Content-Type-Options: nosniff` activo.
- Logback con niveles por perfil (`dev`, `prod`, `test`).
- Colección y entorno de Postman (37 peticiones en 7 carpetas).
- Repositorio: README, CONTRIBUTING, plantillas de Pull Request e Issues, script para subir la entrega a `develop` y script de Milestones.
- SQL: `db/19_rutas_relativas.sql` (imágenes y recetas guardadas con `http://localhost:8080/uploads/...` pasan a `/uploads/...`).
- Pruebas: `SeguridadIT` (inyección SQL, XSS, CSRF sin sesión, cabeceras, bloqueo del login, Actuator, frontend servido por el JAR) e `IntentosLoginServiceTest`.

## MK30 — Identidad tomada del token en todos los controladores
- 30 endpoints de 12 controladores leían quién pregunta de `usuarioId` en la URL; ahora usan el token.
- Pruebas: `IdentidadPorTokenIT` y `MatrizAccesoIT.ningunaIdentidadPorParametro`.

## MK29 — Etapa 8, parte 2: token JWT y sesión en el servidor
- Token HS256 firmado con `JWT_SECRET`; cliente 20 minutos con renovación por actividad, personal 8 horas; cerrar sesión invalida el token.
- La matriz de acceso devuelve 401 sin token y 403 por rol; se retira la cabecera `X-Usuario-Id`.
- PDF y archivos se descargan con el token. Se retiró el video de laboratorio y la sección Equipo de Nosotros.
- SQL: `db/18_cifrar_claves_pendientes.sql`.
- Pruebas: `JwtServiceTest`, `SesionIT`; todas las pruebas de integración pasan a usar token.

## MK28 — Etapa 8, parte 1: contraseñas, claves y roles de base de datos
- BCrypt para todas las contraseñas; regla de 8 a 64 caracteres con letra y número, igual en la página y en el servidor.
- Claves fuera del código en `backend/.env.properties`.
- Fuentes e íconos locales; reemplazo automático de imágenes caídas.
- Cancelar por estado un pedido cobrado o Entregado pide usar una devolución.
- SQL: `db/16_bcrypt.sql`, `db/17_roles_postgres.sql`.

## MK27 — Etapa 7: paleta verde y cancelación con stock
- Botones índigo y azules pasan a la paleta verde.
- Cancelar un pedido devuelve el stock; listado de ventas de mostrador sin cobrar con botón Anular.
- `.\mvnw.cmd test` corre también las pruebas `*IT`.

## MK26 — Venta en mostrador sin cobrar
- Cerrar el cobro sin pagar anula la venta, devuelve el stock y libera la receta.

## MK25 — Etapa 6: venta con receta
- Venta atómica con precios de la base, una receta por compra, vigencia de 30 días y uso único.
- Borrados seguros con mensaje claro.
- SQL: `db/14_verificar_huerfanos.sql`, `db/15_receta_fk.sql`.

## MK24 — Etapa 5: contacto y configuración de la clínica
- Bandeja de mensajes de contacto con respuesta por correo; configuración de datos y horarios de la clínica.
- SQL: `db/13_contacto_config.sql`.

## MK23 — Etapa 4: banners de la tienda
- Banners de Farmacia y Accesorios; imagen de reemplazo para productos sin foto.
- SQL: `db/12_banner.sql`.

## MK22 — Etapa 3: cirugías, grooming y viajes
- Tablero de cirugías por pasos, agenda de grooming, requisitos y documentos de viaje.
- SQL: `db/11_duracion_cirugia.sql`.

## MK1–MK21: versiones previas
