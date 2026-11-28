const { useState: useStateHist, useEffect: useEffectHist } = React;

function histISO(fecha) {
  // yyyy-mm-dd en hora local (Lima), no en UTC.
  const m = String(fecha.getMonth() + 1).padStart(2, "0");
  const d = String(fecha.getDate()).padStart(2, "0");
  return `${fecha.getFullYear()}-${m}-${d}`;
}

function histRestarDias(dias) {
  const f = new Date();
  f.setDate(f.getDate() - dias);
  return histISO(f);
}

function histNum(v, dec = 2) {
  return v === null || v === undefined ? "—" : Number(v).toFixed(dec);
}

function histHora(v) {
  if (!v) return "—";
  try {
    return new Date(v).toLocaleTimeString("es-PE");
  } catch (e) {
    return v;
  }
}

function histFechaHora(v) {
  if (!v) return "—";
  try {
    return new Date(v).toLocaleString("es-PE");
  } catch (e) {
    return v;
  }
}

/**
 * Historial de datos de un sensor por rango de fechas: el resumen diario
 * (se conserva siempre) y las lecturas crudas (solo los ultimos 7 dias,
 * mas las que originaron alertas).
 */
function HistorialSensores() {
  const [sensores, setSensores] = useStateHist([]);
  const [sensorId, setSensorId] = useStateHist("");
  const [desde, setDesde] = useStateHist(histRestarDias(7));
  const [hasta, setHasta] = useStateHist(histISO(new Date()));
  const [resumenes, setResumenes] = useStateHist(null);
  const [lecturas, setLecturas] = useStateHist(null);
  const [cargando, setCargando] = useStateHist(false);
  const [error, setError] = useStateHist("");
  const [aviso, setAviso] = useStateHist("");
  const [corriendo, setCorriendo] = useStateHist(false);

  useEffectHist(() => {
    Api.listarSensores()
      .then((lista) => {
        setSensores(lista);
        if (lista.length > 0) setSensorId(String(lista[0].id));
      })
      .catch((err) => setError(err.message));
  }, []);

  async function consultar(e) {
    if (e) e.preventDefault();
    if (!sensorId) return;
    setError("");
    setAviso("");
    setCargando(true);
    try {
      const [res, lec] = await Promise.all([
        Api.resumenDiarioSensor(sensorId, desde, hasta),
        Api.lecturasRangoSensor(sensorId, desde, hasta),
      ]);
      setResumenes(res);
      setLecturas(lec);
    } catch (err) {
      setError(err.message);
    } finally {
      setCargando(false);
    }
  }

  async function correrRetencion() {
    setError("");
    setAviso("");
    setCorriendo(true);
    try {
      const r = await Api.ejecutarRetencion();
      setAviso(
        `Listo: ${r.resumenesCreados} resúmenes nuevos, ${r.lecturasBorradas} lecturas crudas borradas` +
          (r.fallos.length ? `, ${r.fallos.length} fallo(s): ${r.fallos.join(" | ")}` : ".")
      );
    } catch (err) {
      setError(err.message);
    } finally {
      setCorriendo(false);
    }
  }

  const sensor = sensores.find((s) => String(s.id) === String(sensorId));
  const unidad = lecturas && lecturas.length > 0 ? lecturas[0].unidadMedida || "" : "";

  return (
    <div>
      <div className="contenido-header">
        <h1>Historial de Datos</h1>
        <p>
          Consulta un sensor por rango de fechas. Las lecturas completas se guardan 7 días; después queda un resumen
          diario (mínimo, máximo, promedio, alertas...) para estudios mensuales o anuales.
        </p>
      </div>

      {error && <div className="mensaje-error">{error}</div>}
      {aviso && <div className="mensaje-exito">{aviso}</div>}

      <div className="tarjeta" style={{ marginBottom: 24 }}>
        <form onSubmit={consultar} style={{ display: "flex", gap: 16, flexWrap: "wrap", alignItems: "flex-end" }}>
          <div className="campo" style={{ minWidth: 260, marginBottom: 0 }}>
            <label>Sensor</label>
            <select value={sensorId} onChange={(e) => setSensorId(e.target.value)}>
              {sensores.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.nombre} — {s.equipoNombre || "sin equipo"}
                </option>
              ))}
            </select>
          </div>
          <div className="campo" style={{ marginBottom: 0 }}>
            <label>Desde</label>
            <input type="date" value={desde} max={hasta} onChange={(e) => setDesde(e.target.value)} required />
          </div>
          <div className="campo" style={{ marginBottom: 0 }}>
            <label>Hasta</label>
            <input type="date" value={hasta} min={desde} onChange={(e) => setHasta(e.target.value)} required />
          </div>
          <button className="boton-primario" type="submit" disabled={cargando || !sensorId} style={{ width: "auto" }}>
            {cargando ? "Consultando..." : "Consultar"}
          </button>
          {tienePermiso("administrarEquipos") && (
            <button
              type="button"
              className="boton-mini"
              disabled={corriendo}
              onClick={correrRetencion}
              title="Genera los resúmenes pendientes y borra las lecturas de más de 7 días (también corre solo cada noche)."
            >
              {corriendo ? "Procesando..." : "Resumir y limpiar ahora"}
            </button>
          )}
        </form>
      </div>

      {resumenes && (
        <div className="tarjeta" style={{ marginBottom: 24 }}>
          <div className="barra-acciones">
            <strong>Resumen diario{sensor ? ` — ${sensor.nombre}` : ""}</strong>
          </div>
          {resumenes.length === 0 ? (
            <div className="texto-vacio">
              No hay resúmenes en ese rango. Los días se resumen cuando terminan (a las 02:10 del día siguiente), así que
              el día de hoy aún no aparece aquí; mira las lecturas de abajo.
            </div>
          ) : (
            <div className="tabla-wrap">
              <table className="tabla">
                <thead>
                  <tr>
                    <th>Día</th>
                    <th>Lecturas</th>
                    <th>Promedio</th>
                    <th>Desv.</th>
                    <th>Mínimo</th>
                    <th>Máximo</th>
                    <th>En riesgo</th>
                    <th>Sobre umbral</th>
                    <th>Alertas</th>
                    <th>Nivel máx.</th>
                  </tr>
                </thead>
                <tbody>
                  {resumenes.map((r) => (
                    <tr key={r.fecha}>
                      <td>{r.fecha}{r.ejemplo ? " (ejemplo)" : ""}</td>
                      <td>{r.totalLecturas}</td>
                      <td>{histNum(r.promedio)}</td>
                      <td>{histNum(r.desviacion)}</td>
                      <td title={`a las ${histHora(r.fechaHoraMinimo)}`}>{histNum(r.valorMinimo)}</td>
                      <td title={`a las ${histHora(r.fechaHoraMaximo)}`}>{histNum(r.valorMaximo)}</td>
                      <td>{r.lecturasEnRiesgo}</td>
                      <td>{r.umbralCritico === null || r.umbralCritico === undefined ? "—" : r.lecturasSobreUmbral}</td>
                      <td>{r.alertasGeneradas} ({r.alertasAtendidas} atend.)</td>
                      <td>{r.nivelMaximoRiesgo || "—"}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {lecturas && (
        <div className="tarjeta">
          <div className="barra-acciones">
            <strong>Lecturas completas</strong>
            <span style={{ fontSize: 13, color: "var(--panel-texto-secundario)" }}>
              {lecturas.length} registros{lecturas.length >= 2000 ? " (mostrando los primeros 2000; acota las fechas)" : ""}
            </span>
          </div>
          {lecturas.length === 0 ? (
            <div className="texto-vacio">
              No hay lecturas completas en ese rango (solo se guardan los últimos 7 días, más las que originaron alertas).
            </div>
          ) : (
            <div className="tabla-wrap" style={{ maxHeight: 520, overflowY: "auto" }}>
              <table className="tabla">
                <thead>
                  <tr>
                    <th>Fecha y hora</th>
                    <th>Valor</th>
                    <th>Estado</th>
                  </tr>
                </thead>
                <tbody>
                  {lecturas.map((l, i) => (
                    <tr key={i}>
                      <td>{histFechaHora(l.fechaHora)}</td>
                      <td>{histNum(l.valor)} {unidad}</td>
                      <td>{l.estadoSimulacion || "—"}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </div>
  );
}

window.HistorialSensores = HistorialSensores;
