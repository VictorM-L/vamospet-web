# Plan de Mantenimiento — Vamos Pet (VMP)

## 1. Objetivo
Establecer las actividades periódicas, responsables y procedimientos técnicos para garantizar la continuidad operativa, seguridad y evolución del sistema **Vamos Pet** tras su despliegue en clínica.

## 2. Tipos de mantenimiento aplicados

| Tipo de mantenimiento | Alcance en Vamos Pet | Ejemplos en el proyecto |
| :--- | :--- | :--- |
| **Correctivo** | Corrección de defectos funcionales o de validación detectados en pruebas o uso diario. | Ajuste en validación de código oculto de registro (PR #8) y control de lotes vencidos[cite: 37, 89]. |
| **Preventivo** | Tareas programadas para evitar fallos, pérdida de datos o saturación de almacenamiento. | Respaldo diario automatizado de base de datos, rotación de logs `.gz` y baja de lotes vencidos[cite: 60, 61]. |
| **Adaptativo** | Ajustes para mantener compatibilidad con navegadores, entorno Java/PostgreSQL o red local. | Empaquetado autónomo con perfil `prod`, recursos locales sin dependencia de internet y soporte multi-navegador[cite: 59, 63]. |
| **Evolutivo** | Mejoras planificadas de seguridad, rendimiento y experiencia de usuario. | Migración de scripts inline a archivos `.js` externos (CSP estricta) y uso de cookies `HttpOnly` para JWT[cite: 81, 82]. |

## 3. Tareas automatizadas y scripts de operación

* **Respaldo diario (`herramientas/respaldo.ps1`):** Exporta la base `vamospet_db` (`.backup`) y comprime la carpeta `uploads/` en `C:\Respaldos\VamosPet\`, registrando el resultado en `respaldo.log`[cite: 61].
* **Programador de tareas de Windows:** Ejecuta `respaldo.ps1` automáticamente todos los días a las **23:00 horas**[cite: 62].
* **Restauración verificada (`herramientas/restaurar.ps1`):** Permite recuperar un respaldo sobre una base aislada (`vamospet_restaurada`) y comparar el conteo de registros por tabla sin alterar producción[cite: 46].
* **Tareas internas programadas (`TareasMantenimientoTest`):** Limpieza periódica de códigos de verificación vencidos y mantenimiento de sesiones expiradas[cite: 47].

## 4. Calendario de mantenimiento

| Frecuencia | Actividad | Herramienta / Responsable |
| :--- | :--- | :--- |
| **Diaria (23:00)** | Respaldo automático de PostgreSQL y archivos adjuntos[cite: 61, 62]. | `respaldo.ps1` / Tarea programada Windows[cite: 61, 62]. |
| **Semanal** | Revisión de `/actuator/health`, espacio en disco y `vamospet-errores.log`[cite: 60]. | Administrador del sistema. |
| **Quincenal** | Prueba de restauración de respaldo y revisión de lotes próximos a vencer[cite: 10, 46]. | `restaurar.ps1` / Auxiliar y Administrador[cite: 10, 46]. |
| **Mensual / Trimestral** | Actualización de dependencias, rotación de credenciales `.env.properties` y mejoras evolutivas[cite: 76]. | Equipo de desarrollo (vía Pull Request y CI)[cite: 48, 89]. |
