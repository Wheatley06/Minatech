-- Vista manual (el backend ya la crea solo al arrancar con MySQL).
-- Ejecutar en MySQL Workbench. Ajusta/añade columnas si agregas sensores.
USE minatech_iot;

CREATE OR REPLACE VIEW lecturas_por_instante AS
SELECT ROW_NUMBER() OVER (ORDER BY l.fecha_hora, s.equipo_mecanico_id) AS n,  -- correlativo 1,2,3...
       l.fecha_hora             AS `timestamp`,
       s.equipo_mecanico_id     AS equipo_id,
       MAX(CASE WHEN s.clave_variable = 'vibracion_1'   THEN l.valor END) AS `Vibración 1 (mm/s)`,
       MAX(CASE WHEN s.clave_variable = 'vibracion_2'   THEN l.valor END) AS `Vibración 2 (mm/s)`,
       MAX(CASE WHEN s.clave_variable = 'gas_1'         THEN l.valor END) AS `Gas 1 (%LEL)`,
       MAX(CASE WHEN s.clave_variable = 'gas_2'         THEN l.valor END) AS `Gas 2 (ppm)`,
       MAX(CASE WHEN s.clave_variable = 'presion_1'     THEN l.valor END) AS `Presión 1 (bar)`,
       MAX(CASE WHEN s.clave_variable = 'presion_2'     THEN l.valor END) AS `Presión 2 (bar)`,
       MAX(CASE WHEN s.clave_variable = 'temperatura_1' THEN l.valor END) AS `Temperatura 1 (°C)`,
       MAX(CASE WHEN s.clave_variable = 'temperatura_2' THEN l.valor END) AS `Temperatura 2 (°C)`
FROM lectura_telemetria l
JOIN sensor_mina s ON s.id = l.sensor_mina_id
GROUP BY s.equipo_mecanico_id, l.fecha_hora;

SELECT * FROM lecturas_por_instante ORDER BY n DESC LIMIT 50;
-- Si las claves no coinciden, mira las reales con: SELECT DISTINCT clave_variable FROM sensor_mina;
