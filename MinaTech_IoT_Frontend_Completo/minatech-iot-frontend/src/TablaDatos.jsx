const { useState: useStateTab, useEffect: useEffectTab, useCallback: useCallbackTab, useRef: useRefTab } = React;

function tabISO(f) {
  const m = String(f.getMonth() + 1).padStart(2, "0");
  const d = String(f.getDate()).padStart(2, "0");
  return `${f.getFullYear()}-${m}-${d}`;
}

function tabFechaHora(v) {
  if (!v) return "—";
  try {
    return new Date(v).toLocaleString("es-PE");
  } catch (e) {
    return v;
  }
}

/** Valores de todos los sensores de un equipo: una fila por instante y una columna por sensor (con su unidad). */
function TablaDatos() {
  const [equipos, setEquipos] = useStateTab([]);
  const [equipoId, setEquipoId] = useStateTab("");
  const [desde, setDesde] = useStateTab(tabISO(new Date()));
  const [hasta, setHasta] = useStateTab(tabISO(new Date()));
  const [limite, setLimite] = useStateTab(200);
  const [vivo, setVivo] = useStateTab(true);
  const [datos, setDatos] = useStateTab(null);
  const [cargando, setCargando] = useStateTab(false);
  const [error, setError] = useStateTab("");
  const filtros = useRefTab({});
  filtros.current = { equipoId, desde, hasta, limite };

  useEffectTab(() => {
    Api.listarEquipos()
      .then((lista) => {
        setEquipos(lista);
        if (lista.length > 0) setEquipoId(String(lista[0].id));
      })
      .catch((e) => setError(e.message));
  }, []);

  const consultar = useCallbackTab(() => {
    const f = filtros.current;
    if (!f.equipoId) return Promise.resolve();
    setCargando(true);
    return Api.lecturasTabla(f.equipoId, f.desde, f.hasta, f.limite)
      .then((r) => {
        setDatos(r);
        setError("");
      })
      .catch((e) => setError(e.message))
      .finally(() => setCargando(false));
  }, []);

  useEffectTab(() => {
    consultar();
  }, [equipoId, desde, hasta, limite]);

  // Con "actualizar en vivo" la tabla se refresca cuando llegan lecturas nuevas.
  useTiempoReal(["telemetria", "catalogo"], () => {
    if (vivo) consultar();
  }, vivo ? 15000 : 600000);

  const columnas = datos ? datos.columnas : [];
  const filas = datos ? datos.filas : [];

  const exportarExcel = () => {
    if (!datos || typeof XLSX === "undefined") return;
    const cab = ["N°", "Fecha y hora", ...columnas.map((c) => c.etiqueta)];
    const cuerpo = filas.map((fila, i) => [
      filas.length - i,
      tabFechaHora(fila.fechaHora),
      ...columnas.map((c) => (fila.valores[c.sensorId] === undefined ? "" : fila.valores[c.sensorId])),
    ]);
    const wb = XLSX.utils.book_new();
    XLSX.utils.book_append_sheet(wb, XLSX.utils.aoa_to_sheet([cab, ...cuerpo]), "Valores por sensor");
    XLSX.writeFile(wb, `valores-sensores_${desde}_${hasta}.xlsx`);
  };

  return (
    <div>
      <div className="contenido-header">
        <h1>Tabla de Datos</h1>
        <p>Valores de cada sensor por instante de lectura, con su unidad.</p>
      </div>

      {error && <div className="mensaje-error">{error}</div>}

      <div className="tarjeta" style={{ marginBottom: 24 }}>
        <div style={{ display: "flex", gap: 16, flexWrap: "wrap", alignItems: "flex-end" }}>
          <div className="campo" style={{ minWidth: 240, marginBottom: 0 }}>
            <label>Equipo</label>
            <select value={equipoId} onChange={(e) => setEquipoId(e.target.value)}>
              {equipos.map((e) => (
                <option key={e.id} value={e.id}>
                  {e.nombre}
                </option>
              ))}
            </select>
          </div>
          <div className="campo" style={{ marginBottom: 0 }}>
            <label>Desde</label>
            <input type="date" value={desde} max={hasta} onChange={(e) => setDesde(e.target.value)} />
          </div>
          <div className="campo" style={{ marginBottom: 0 }}>
            <label>Hasta</label>
            <input type="date" value={hasta} min={desde} onChange={(e) => setHasta(e.target.value)} />
          </div>
          <div className="campo" style={{ marginBottom: 0 }}>
            <label>Filas</label>
            <select value={limite} onChange={(e) => setLimite(Number(e.target.value))}>
              {[50, 100, 200, 500, 1000].map((n) => (
                <option key={n} value={n}>
                  {n}
                </option>
              ))}
            </select>
          </div>
          <label style={{ display: "flex", gap: 8, alignItems: "center", marginBottom: 10 }}>
            <input type="checkbox" checked={vivo} onChange={(e) => setVivo(e.target.checked)} />
            Actualizar en vivo
          </label>
          <button className="boton-secundario" type="button" onClick={exportarExcel} disabled={!datos || filas.length === 0}>
            Exportar a Excel
          </button>
        </div>
      </div>

      <div className="tarjeta">
        {cargando && !datos && <p>Cargando...</p>}
        {datos && filas.length === 0 && (
          <p>No hay lecturas de este equipo en el rango elegido. Prueba con otra fecha o espera nuevas lecturas.</p>
        )}
        {filas.length > 0 && (
          <>
            <div className="tabla-wrap" style={{ maxHeight: 640, overflow: "auto" }}>
              <table className="tabla">
                <thead>
                  <tr>
                    <th>N°</th>
                    <th>Fecha y hora</th>
                    {columnas.map((c) => (
                      <th key={c.sensorId}>{c.etiqueta}</th>
                    ))}
                  </tr>
                </thead>
                <tbody>
                  {filas.map((fila, i) => (
                    <tr key={fila.fechaHora}>
                      <td>{filas.length - i}</td>
                      <td>{tabFechaHora(fila.fechaHora)}</td>
                      {columnas.map((c) => (
                        <td key={c.sensorId}>
                          {fila.valores[c.sensorId] === undefined ? "—" : Number(fila.valores[c.sensorId]).toFixed(2)}
                        </td>
                      ))}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <p style={{ marginTop: 12, opacity: 0.7 }}>
              {filas.length} instantes{datos.truncado ? " (hay más; amplía las filas o acota las fechas)" : ""}.
            </p>
          </>
        )}
      </div>
    </div>
  );
}

window.TablaDatos = TablaDatos;
