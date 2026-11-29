package com.minatech.iot.tabla;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Crea (o recrea) en MySQL la vista `lecturas_por_instante`: una fila por equipo e instante, con una
 * columna por variable y su unidad, p. ej. `Vibración 1 (mm/s)`. Si luego se agregan sensores nuevos,
 * basta reiniciar el backend o ejecutar de nuevo sql/vista_lecturas_por_instante.sql. Nunca detiene el arranque.
 */
@Component
public class VistaLecturasInitializer {

    private static final Logger log = LoggerFactory.getLogger(VistaLecturasInitializer.class);

    private final JdbcTemplate jdbc;
    private final String url;

    public VistaLecturasInitializer(JdbcTemplate jdbc, @Value("${spring.datasource.url:}") String url) {
        this.jdbc = jdbc;
        this.url = url;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void crearVista() {
        if (!url.startsWith("jdbc:mysql")) {
            return; // en H2 la vista no aplica; la pestaña del sistema funciona igual
        }
        try {
            List<Map<String, Object>> vars = jdbc.queryForList(
                    "SELECT s.clave_variable AS clave, MIN(s.nombre) AS nombre, "
                  + "(SELECT l.unidad_medida FROM lectura_telemetria l JOIN sensor_mina s2 ON s2.id = l.sensor_mina_id "
                  + "  WHERE s2.clave_variable = s.clave_variable AND l.unidad_medida IS NOT NULL "
                  + "  ORDER BY l.fecha_hora DESC LIMIT 1) AS unidad "
                  + "FROM sensor_mina s GROUP BY s.clave_variable ORDER BY MIN(s.id)");
            if (vars.isEmpty()) {
                log.info("Vista lecturas_por_instante: aun no hay sensores en el catalogo; se creara al proximo arranque.");
                return;
            }
            List<String> columnas = new ArrayList<>();
            for (Map<String, Object> v : vars) {
                String clave = String.valueOf(v.get("clave")).replace("'", "''");
                String nombre = String.valueOf(v.get("nombre"));
                Object u = v.get("unidad");
                String etiqueta = (u == null || u.toString().isBlank()) ? nombre : nombre + " (" + u + ")";
                etiqueta = etiqueta.replace("`", "");
                columnas.add("MAX(CASE WHEN s.clave_variable = '" + clave + "' THEN l.valor END) AS `" + etiqueta + "`");
            }
            String desde = " FROM lectura_telemetria l JOIN sensor_mina s ON s.id = l.sensor_mina_id "
                    + "GROUP BY s.equipo_mecanico_id, l.fecha_hora";
            String cols = String.join(", ", columnas);
            try {
                // MySQL 8+: numero correlativo (1, 2, 3...) en orden cronologico.
                jdbc.execute("CREATE OR REPLACE VIEW lecturas_por_instante AS SELECT "
                        + "ROW_NUMBER() OVER (ORDER BY l.fecha_hora, s.equipo_mecanico_id) AS n, "
                        + "l.fecha_hora AS `timestamp`, s.equipo_mecanico_id AS equipo_id, " + cols + desde);
            } catch (Exception sinVentanas) {
                jdbc.execute("CREATE OR REPLACE VIEW lecturas_por_instante AS SELECT MIN(l.id) AS n, "
                        + "l.fecha_hora AS `timestamp`, s.equipo_mecanico_id AS equipo_id, " + cols + desde);
            }
            log.info("Vista lecturas_por_instante lista ({} columnas de sensores).", columnas.size());
        } catch (Exception e) {
            log.warn("No se pudo crear la vista lecturas_por_instante: {}", e.getMessage());
        }
    }
}
