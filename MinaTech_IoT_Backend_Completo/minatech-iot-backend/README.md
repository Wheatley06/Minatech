# MinaTech IoT - Backend
Spring Boot 3.3.4 / Java 17 / MySQL (perfil H2 de respaldo) / MQTT / JWT.

## Ejecutar
1. Crear la base `minatech_iot` en MySQL.
2. Copiar `Codigo/secretos.properties.ejemplo` a `Codigo/secretos.properties` y completar los valores (no se sube a Git).
3. Abrir `Codigo` en NetBeans y ejecutar, o `mvn spring-boot:run`.
4. API en http://localhost:8080

## Contenido
- `Codigo/` fuentes del proyecto Maven.
- `basedatos/` scripts SQL (vista de lecturas por instante).
- `DiagramaClases.png` diagrama de clases (version original; falta actualizarlo con Invitacion, TokenRecuperacion, HistorialPlanMantenimiento y ResumenDiarioSensor).
- `pentest_minatech.sh` script de pruebas de penetracion (curl).
- `documentacion/` javadoc (pendiente).
- Informes de evaluacion estatica, rendimiento y seguridad: pendientes de adjuntar.
