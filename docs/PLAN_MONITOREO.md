# Plan de Monitoreo — Vamos Pet (VMP)

## 1. Objetivo y alcance
Definir los indicadores operativos, umbrales de alerta y procedimientos de verificación para supervisar el estado y rendimiento del sistema **Vamos Pet** (Spring Boot 4.0.5 + PostgreSQL 18) en producción local, siguiendo el enfoque de las cuatro señales doradas (latencia, tráfico, errores y saturación)[cite: 10, 71].

## 2. Endpoints de observabilidad (Spring Boot Actuator)
El acceso a las métricas del sistema está protegido mediante Spring Security y restringido exclusivamente al rol **Administrador** (`Bearer Token`)[cite: 71]:

| Endpoint | Método | Acceso | Propósito |
| :--- | :--- | :--- | :--- |
| `/actuator/health` | `GET` | Administrador (`403` otros roles) | Verificar disponibilidad de la aplicación y conexión a PostgreSQL (`status: UP`)[cite: 60, 71]. |
| `/actuator/metrics` | `GET` | Administrador (`403` otros roles) | Listar métricas disponibles de JVM, HTTP, hilos y sistema[cite: 71]. |
| `/actuator/metrics/http.server.requests` | `GET` | Administrador | Medir latencia promedio, cantidad de peticiones y códigos de estado HTTP[cite: 71]. |
| `/actuator/metrics/process.cpu.usage` | `GET` | Administrador | Supervisar el porcentaje de uso de CPU del proceso backend[cite: 69, 71]. |
| `/actuator/metrics/jvm.memory.used` | `GET` | Administrador | Controlar el consumo de memoria heap y no-heap de la JVM[cite: 71]. |

## 3. Señales doradas, umbrales y alertas

| Señal | Métrica / Fuente | Umbral normal | Umbral de alerta | Acción ante alerta |
| :--- | :--- | :--- | :--- | :--- |
| **Disponibilidad** | `/actuator/health` | `UP` (`200 OK`) | `DOWN` o sin respuesta | Revisar servicio Tomcat en puerto `8080`, estado de PostgreSQL y `vamospet-errores.log`[cite: 10, 60]. |
| **Latencia** | `http.server.requests` | `< 300 ms` promedio | `> 1000 ms` sostenido | Identificar endpoint lento en logs y revisar consultas SQL o índices en PostgreSQL. |
| **Tráfico y Errores** | `http.server.requests` / `vamospet-errores.log` | `< 1%` errores `5xx` | `>= 5%` errores `5xx` | Inspeccionar traza en `logs/vamospet-errores.log` y validar integridad de datos[cite: 60]. |
| **Saturación (CPU)** | `process.cpu.usage` | `< 70%` | `>= 85%` | Evaluar concurrencia activa, reiniciar instancia si hay bloqueo y revisar procesos[cite: 66, 69]. |
| **Saturación (Memoria)** | `jvm.memory.used` | `< 75%` del máximo | `>= 85%` del máximo | Revisar fugas de memoria o ajustar parámetros `-Xmx` al iniciar `vamospet.jar`[cite: 63, 71]. |

## 4. Registro y rotación de logs
El sistema almacena bitácoras diarias en la carpeta `logs/` del servidor[cite: 60]:
* `logs/vamospet.log`: Registro general de eventos, inicios de sesión y operaciones[cite: 60].
* `logs/vamospet-errores.log`: Registro aislado de excepciones y fallos del sistema[cite: 60].
* **Compresión histórica:** Rotación diaria automática en formato `.log.gz` para optimizar espacio en disco[cite: 60].
