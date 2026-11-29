const { useState: useStateRep, useEffect: useEffectRep } = React;

const REP_MESES = ["ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"];
const REP_MESES_LARGO = ["Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio", "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"];
const REP_COLOR_NIVEL = { BAJO: "#22c55e", MEDIO: "#eab308", ALTO: "#f59e0b", CRITICO: "#ef4444" };
const REP_NOMBRE_NIVEL = { BAJO: "Bajo", MEDIO: "Medio", ALTO: "Alto", CRITICO: "Crítico" };

function repNum(v, dec = 2) {
  return v === null || v === undefined ? "—" : Number(v).toLocaleString("es-PE", { minimumFractionDigits: dec, maximumFractionDigits: dec });
}

function repEntero(v) {
  return v === null || v === undefined ? "—" : Number(v).toLocaleString("es-PE");
}

function repFechaHora(v) {
  if (!v) return "—";
  try {
    return new Date(v).toLocaleString("es-PE");
  } catch (e) {
    return v;
  }
}

/** Etiqueta de la fila de "Valores por sensor": dia, semana (inicio) o mes. */
function repEtiquetaFila(granularidad, fechaISO) {
  const [a, m, d] = fechaISO.split("-").map(Number);
  const dd = String(d).padStart(2, "0");
  const mm = String(m).padStart(2, "0");
  if (granularidad === "MES") return `${REP_MESES_LARGO[m - 1]} ${a}`;
  if (granularidad === "SEMANA") return `Sem. ${dd}/${mm}`;
  return `${dd}/${mm}/${a}`;
}

function repEtiqueta(granularidad, fechaISO) {
  const [a, m, d] = fechaISO.split("-").map(Number);
  if (granularidad === "MES") return REP_MESES[m - 1];
  if (granularidad === "SEMANA") return `${String(d).padStart(2, "0")}/${String(m).padStart(2, "0")}`;
  return String(d);
}

/** Texto de comparacion con el periodo anterior. Para alertas, subir es "malo" (rojo). */
function repDelta(actual, previo, subirEsMalo) {
  if (previo === null || previo === undefined) return null;
  const dif = actual - previo;
  if (dif === 0) return { texto: "igual que el periodo anterior", color: "var(--panel-texto-secundario)" };
  const pct = previo !== 0 ? ` (${dif > 0 ? "+" : ""}${Math.round((dif / previo) * 100)}%)` : "";
  const malo = subirEsMalo ? dif > 0 : dif < 0;
  return {
    texto: `${dif > 0 ? "+" : ""}${repEntero(dif)}${pct} vs periodo anterior`,
    color: malo ? "#ef4444" : "#22c55e",
  };
}

function TarjetaReporte({ titulo, valor, delta, detalle }) {
  return (
    <div className="tarjeta" style={{ padding: 16 }}>
      <div style={{ fontSize: "calc(12px + var(--aumento-letra))", color: "var(--panel-texto-secundario)" }}>{titulo}</div>
      <div style={{ fontSize: "calc(26px + var(--aumento-letra))", fontWeight: 600, margin: "4px 0" }}>{valor}</div>
      {detalle && <div style={{ fontSize: "calc(12px + var(--aumento-letra))", color: "var(--panel-texto-secundario)" }}>{detalle}</div>}
      {delta && <div style={{ fontSize: "calc(12px + var(--aumento-letra))", color: delta.color }}>{delta.texto}</div>}
    </div>
  );
}

/**
 * Reportes mensual / semestral / anual (Jefe y Administrador). Los calcula el backend a partir de los
 * resumenes diarios; aqui se dibujan, se exportan a Excel (SheetJS) y se imprimen / guardan como PDF.
 */
function Reportes() {
  const hoy = new Date();
  const [tipo, setTipo] = useStateRep("MENSUAL");
  const [anio, setAnio] = useStateRep(hoy.getFullYear());
  const [periodo, setPeriodo] = useStateRep(hoy.getMonth() + 1);
  const [equipos, setEquipos] = useStateRep([]);
  const [sensores, setSensores] = useStateRep([]);
  const [equipoId, setEquipoId] = useStateRep("");
  const [sensorId, setSensorId] = useStateRep("");
  const [rep, setRep] = useStateRep(null);
  const [cargando, setCargando] = useStateRep(false);
  const [error, setError] = useStateRep("");
  const [aviso, setAviso] = useStateRep("");
  const [claro, setClaro] = useStateRep(false);
  const [ejemplos, setEjemplos] = useStateRep(null);
  const [trabajando, setTrabajando] = useStateRep(false);

  const esAdmin = tienePermiso("administrarEquipos");

  useEffectRep(() => {
    Promise.all([Api.listarEquipos(), Api.listarSensores()])
      .then(([e, s]) => {
        setEquipos(e);
        setSensores(s);
      })
      .catch((err) => setError(err.message));
    if (esAdmin) {
      Api.contarDatosEjemplo().then((r) => setEjemplos(r.resumenes)).catch(() => {});
    }
  }, []);

  // Al terminar de imprimir / guardar el PDF, volver a la vista oscura.
  useEffectRep(() => {
    const volver = () => setClaro(false);
    window.addEventListener("afterprint", volver);
    return () => window.removeEventListener("afterprint", volver);
  }, []);

  function cambiarTipo(nuevo) {
    setTipo(nuevo);
    if (nuevo === "MENSUAL") setPeriodo(hoy.getMonth() + 1);
    else if (nuevo === "SEMESTRAL") setPeriodo(hoy.getMonth() < 6 ? 1 : 2);
    else setPeriodo(1);
  }

  const sensoresVisibles = equipoId ? sensores.filter((s) => String(s.equipoId) === String(equipoId)) : sensores;

  async function generar(e) {
    if (e) e.preventDefault();
    setError("");
    setAviso("");
    setCargando(true);
    try {
      setRep(await Api.reporte({ tipo, anio, periodo, equipoId, sensorId }));
    } catch (err) {
      setError(err.message);
    } finally {
      setCargando(false);
    }
  }

  function imprimir() {
    setClaro(true);
    // Esperar a que los graficos se redibujen con colores claros antes de abrir la ventana de impresion.
    setTimeout(() => window.print(), 600);
  }

  function exportarExcel() {
    if (!rep) return;
    if (typeof XLSX === "undefined") {
      setError("No se pudo cargar la librería de Excel (SheetJS). Revisa tu conexión a internet y recarga la página.");
      return;
    }
    const t = rep.totales;
    const a = rep.anterior;
    const wb = XLSX.utils.book_new();

    const resumen = [
      ["Reporte " + rep.tipo.toLowerCase() + " — " + rep.etiquetaPeriodo],
      [rep.ambito],
      ["Del " + rep.desde + " al " + rep.hasta],
      rep.incluyeDatosEjemplo ? ["ATENCIÓN: incluye DATOS DE PRUEBA, no son lecturas reales."] : [],
      [],
      ["Indicador", "Periodo", "Periodo anterior (" + rep.etiquetaAnterior + ")"],
      ["Lecturas registradas", t.totalLecturas, a.totalLecturas],
      ["Alertas generadas", t.alertasGeneradas, a.alertasGeneradas],
      ["Alertas atendidas", t.alertasAtendidas, a.alertasAtendidas],
      ["Lecturas en riesgo", t.lecturasEnRiesgo, a.lecturasEnRiesgo],
      ["Lecturas sobre el umbral crítico", t.lecturasSobreUmbral, a.lecturasSobreUmbral],
      ["Días con alerta crítica", t.diasConAlertaCritica, a.diasConAlertaCritica],
      ["Días con datos", t.diasConDatos, a.diasConDatos],
      ["Sensor con más alertas", t.sensorConMasAlertas || "—", a.sensorConMasAlertas || "—"],
      [],
      ["Alertas por nivel"],
      ...Object.entries(rep.alertasPorNivel).map(([n, c]) => [REP_NOMBRE_NIVEL[n], c]),
      [],
      ["Mantenimientos programados en el periodo", rep.mantenimiento.total],
      ["Preventivos", rep.mantenimiento.preventivos],
      ["Correctivos", rep.mantenimiento.correctivos],
      ["Programados", rep.mantenimiento.programados],
      ["En proceso", rep.mantenimiento.enProceso],
      ["Completados", rep.mantenimiento.completados],
      ["Cancelados", rep.mantenimiento.cancelados],
    ];
    XLSX.utils.book_append_sheet(wb, XLSX.utils.aoa_to_sheet(resumen), "Resumen");

    const serie = [
      ["Inicio del " + rep.granularidad.toLowerCase(), "Lecturas", "Promedio", "Mínimo", "Máximo", "Alertas", "Bajo", "Medio", "Alto", "Crítico", "Lecturas en riesgo"],
      ...rep.serie.map((p) => [p.fecha, p.lecturas, p.promedio, p.minimo, p.maximo, p.alertas, p.alertasBajo, p.alertasMedio, p.alertasAlto, p.alertasCritico, p.lecturasEnRiesgo]),
    ];
    XLSX.utils.book_append_sheet(wb, XLSX.utils.aoa_to_sheet(serie), "Serie");

    const sensoresHoja = [
      ["Sensor", "Equipo", "Tipo", "Lecturas", "Promedio", "Desviación", "Mínimo", "Fecha del mínimo", "Máximo", "Fecha del máximo", "En riesgo", "Sobre umbral", "Alertas", "Atendidas", "Días con datos"],
      ...rep.porSensor.map((s) => [s.sensorNombre, s.equipoNombre, s.tipoSensor, s.lecturas, s.promedio, s.desviacion, s.minimo, s.fechaMinimo, s.maximo, s.fechaMaximo, s.lecturasEnRiesgo, s.lecturasSobreUmbral, s.alertas, s.alertasAtendidas, s.diasConDatos]),
    ];
    XLSX.utils.book_append_sheet(wb, XLSX.utils.aoa_to_sheet(sensoresHoja), "Por sensor");

    const cabecera = ["Periodo"];
    rep.columnasSensores.forEach((c) => {
      const u = c.unidad ? ` (${c.unidad})` : "";
      cabecera.push(`${c.nombre}${u} · ${c.equipoNombre} — promedio`, `${c.nombre} — mínimo`, `${c.nombre} — máximo`);
    });
    const hojaValores = [
      cabecera,
      ...rep.filasValores.map((f) => {
        const fila = [repEtiquetaFila(rep.granularidad, f.fecha)];
        f.promedio.forEach((_, i) => fila.push(f.promedio[i], f.minimo[i], f.maximo[i]));
        return fila;
      }),
    ];
    XLSX.utils.book_append_sheet(wb, XLSX.utils.aoa_to_sheet(hojaValores), "Valores por sensor");

    const nombrePeriodo = rep.tipo === "ANUAL" ? `${rep.anio}` : `${rep.anio}-${String(rep.periodo).padStart(2, "0")}`;
    XLSX.writeFile(wb, `Reporte_${rep.tipo}_${nombrePeriodo}${rep.incluyeDatosEjemplo ? "_DATOS-DE-PRUEBA" : ""}.xlsx`);
  }

  async function accionEjemplos(accion) {
    setTrabajando(true);
    setError("");
    setAviso("");
    try {
      if (accion === "generar") {
        const r = await Api.generarDatosEjemplo();
        setAviso(`Se cargaron ${repEntero(r.creados)} resúmenes diarios de PRUEBA. Genera el reporte otra vez para verlos.`);
      } else {
        const r = await Api.borrarDatosEjemplo();
        setAviso(`Se quitaron ${repEntero(r.borrados)} resúmenes de prueba. Los datos reales no se tocaron.`);
      }
      const c = await Api.contarDatosEjemplo();
      setEjemplos(c.resumenes);
      if (rep) await generar();
    } catch (err) {
      setError(err.message);
    } finally {
      setTrabajando(false);
    }
  }

  // ------------------------------------------------------------------ graficos
  const colorTexto = claro ? "#334155" : "#9da0a7";
  const colorTitulo = claro ? "#0f172a" : "#f3f3f1";
  const colorGrilla = claro ? "#e2e8f0" : "rgba(255, 255, 255, 0.14)";
  const tema = claro ? "light" : "dark";

  let graficaSerie = null;
  let graficaNiveles = null;
  if (rep) {
    const etiquetas = rep.serie.map((p) => repEtiqueta(rep.granularidad, p.fecha));
    const baseOpciones = {
      chart: { animations: { enabled: false }, foreColor: colorTexto },
      grid: { borderColor: colorGrilla, strokeDashArray: 3 },
      dataLabels: { enabled: false },
      tooltip: { theme: tema },
      legend: { show: true, position: "top", labels: { colors: colorTitulo } },
      noData: { text: "Sin datos en este periodo", style: { color: colorTexto } },
    };
    if (rep.sensorUnico) {
      graficaSerie = (
        <ApexChartBox
          key={"linea" + claro}
          type="line"
          height={300}
          series={[
            { name: "Promedio", data: rep.serie.map((p) => (p.promedio == null ? null : Number(p.promedio.toFixed(2)))) },
            { name: "Mínimo", data: rep.serie.map((p) => (p.minimo == null ? null : Number(p.minimo.toFixed(2)))) },
            { name: "Máximo", data: rep.serie.map((p) => (p.maximo == null ? null : Number(p.maximo.toFixed(2)))) },
          ]}
          options={{
            ...baseOpciones,
            title: { text: "Valor del sensor por " + rep.granularidad.toLowerCase(), style: { fontSize: tamLetra(14), fontWeight: 600, color: colorTitulo } },
            colors: ["#FFCD11", "#4FA3E0", "#F2682A"],
            stroke: { curve: "smooth", width: 2 },
            xaxis: { categories: etiquetas },
            yaxis: { labels: { formatter: (v) => (v == null ? "" : v.toFixed(1)) } },
          }}
        />
      );
    } else {
      graficaSerie = (
        <ApexChartBox
          key={"barras" + claro}
          type="bar"
          height={300}
          series={["BAJO", "MEDIO", "ALTO", "CRITICO"].map((n) => ({
            name: REP_NOMBRE_NIVEL[n],
            data: rep.serie.map((p) => ({ BAJO: p.alertasBajo, MEDIO: p.alertasMedio, ALTO: p.alertasAlto, CRITICO: p.alertasCritico }[n])),
          }))}
          options={{
            ...baseOpciones,
            chart: { ...baseOpciones.chart, stacked: true },
            title: { text: "Alertas por " + rep.granularidad.toLowerCase() + " y nivel", style: { fontSize: tamLetra(14), fontWeight: 600, color: colorTitulo } },
            colors: ["BAJO", "MEDIO", "ALTO", "CRITICO"].map((n) => REP_COLOR_NIVEL[n]),
            xaxis: { categories: etiquetas },
            yaxis: { labels: { formatter: (v) => Math.round(v) } },
          }}
        />
      );
    }

    const valoresNivel = Object.values(rep.alertasPorNivel);
    graficaNiveles =
      valoresNivel.every((v) => v === 0) ? (
        <div className="texto-vacio">Sin alertas en este periodo.</div>
      ) : (
        <ApexChartBox
          key={"dona" + claro}
          type="donut"
          height={300}
          series={valoresNivel}
          options={{
            ...baseOpciones,
            labels: Object.keys(rep.alertasPorNivel).map((n) => REP_NOMBRE_NIVEL[n]),
            colors: Object.keys(rep.alertasPorNivel).map((n) => REP_COLOR_NIVEL[n]),
            title: { text: "Alertas por nivel", style: { fontSize: tamLetra(14), fontWeight: 600, color: colorTitulo } },
            legend: { show: true, position: "bottom", labels: { colors: colorTitulo } },
            stroke: { colors: [claro ? "#ffffff" : "#1d1f23"] },
          }}
        />
      );
  }

  const anios = [];
  for (let a = hoy.getFullYear(); a >= hoy.getFullYear() - 5; a--) anios.push(a);

  return (
    <div>
      <div className="contenido-header no-imprimir">
        <h1>Reportes</h1>
        <p>
          Resumen mensual, semestral o anual de lecturas, alertas y mantenimiento, calculado desde los resúmenes diarios.
          Puedes exportarlo a Excel o guardarlo como PDF.
        </p>
      </div>

      {error && <div className="mensaje-error no-imprimir">{error}</div>}
      {aviso && <div className="mensaje-exito no-imprimir">{aviso}</div>}

      <div className="tarjeta no-imprimir" style={{ marginBottom: 20 }}>
        <form onSubmit={generar} style={{ display: "flex", gap: 16, flexWrap: "wrap", alignItems: "flex-end" }}>
          <div className="campo" style={{ marginBottom: 0 }}>
            <label>Tipo</label>
            <select value={tipo} onChange={(e) => cambiarTipo(e.target.value)}>
              <option value="MENSUAL">Mensual</option>
              <option value="SEMESTRAL">Semestral</option>
              <option value="ANUAL">Anual</option>
            </select>
          </div>
          <div className="campo" style={{ marginBottom: 0 }}>
            <label>Año</label>
            <select value={anio} onChange={(e) => setAnio(Number(e.target.value))}>
              {anios.map((a) => (
                <option key={a} value={a}>{a}</option>
              ))}
            </select>
          </div>
          {tipo === "MENSUAL" && (
            <div className="campo" style={{ marginBottom: 0 }}>
              <label>Mes</label>
              <select value={periodo} onChange={(e) => setPeriodo(Number(e.target.value))}>
                {REP_MESES_LARGO.map((m, i) => (
                  <option key={m} value={i + 1}>{m}</option>
                ))}
              </select>
            </div>
          )}
          {tipo === "SEMESTRAL" && (
            <div className="campo" style={{ marginBottom: 0 }}>
              <label>Semestre</label>
              <select value={periodo} onChange={(e) => setPeriodo(Number(e.target.value))}>
                <option value={1}>Primero (ene–jun)</option>
                <option value={2}>Segundo (jul–dic)</option>
              </select>
            </div>
          )}
          <div className="campo" style={{ marginBottom: 0, minWidth: 180 }}>
            <label>Equipo</label>
            <select value={equipoId} onChange={(e) => { setEquipoId(e.target.value); setSensorId(""); }}>
              <option value="">Todos los equipos</option>
              {equipos.map((eq) => (
                <option key={eq.id} value={eq.id}>{eq.nombre}</option>
              ))}
            </select>
          </div>
          <div className="campo" style={{ marginBottom: 0, minWidth: 180 }}>
            <label>Sensor</label>
            <select value={sensorId} onChange={(e) => setSensorId(e.target.value)}>
              <option value="">Todos los sensores</option>
              {sensoresVisibles.map((s) => (
                <option key={s.id} value={s.id}>{s.nombre}{!equipoId && s.equipoNombre ? ` — ${s.equipoNombre}` : ""}</option>
              ))}
            </select>
          </div>
          <button className="boton-primario" type="submit" disabled={cargando} style={{ width: "auto" }}>
            {cargando ? "Generando..." : "Generar reporte"}
          </button>
          <button type="button" className="boton-mini" disabled={!rep} onClick={exportarExcel}>Exportar Excel</button>
          <button type="button" className="boton-mini" disabled={!rep} onClick={imprimir}>Guardar PDF / Imprimir</button>
        </form>
        <div style={{ fontSize: "calc(12px + var(--aumento-letra))", color: "var(--panel-texto-secundario)", marginTop: 10 }}>
          Para ver el promedio, mínimo y máximo en el tiempo elige un sensor concreto: mezclar sensores de distinto tipo (vibración,
          gas, presión, temperatura) en un mismo promedio no tendría sentido. En el PDF, elige "Guardar como PDF" como destino.
        </div>
      </div>

      {esAdmin && (
        <div className="tarjeta no-imprimir" style={{ marginBottom: 20 }}>
          <div className="barra-acciones">
            <strong>Datos de ejemplo (solo para demostraciones)</strong>
          </div>
          <div style={{ fontSize: "calc(13px + var(--aumento-letra))", color: "var(--panel-texto-secundario)", marginBottom: 12 }}>
            Carga unos 400 días de resúmenes diarios de PRUEBA por sensor, para ver los reportes llenos. No crea lecturas ni
            alertas falsas, no pisa días con datos reales y los reportes avisan cuando los incluyen. Se pueden quitar cuando quieras.
            {ejemplos !== null && <> Ahora hay <strong>{repEntero(ejemplos)}</strong> resúmenes de prueba cargados.</>}
          </div>
          <div style={{ display: "flex", gap: 12, flexWrap: "wrap" }}>
            <button className="boton-mini" disabled={trabajando} onClick={() => accionEjemplos("generar")}>
              {trabajando ? "Procesando..." : "Cargar datos de ejemplo"}
            </button>
            <button className="boton-mini" disabled={trabajando || !ejemplos} onClick={() => accionEjemplos("borrar")}>
              Quitar datos de ejemplo
            </button>
          </div>
        </div>
      )}

      {!rep && !cargando && (
        <div className="texto-vacio no-imprimir">Elige el periodo y pulsa "Generar reporte".</div>
      )}

      {rep && (
        <div className={claro ? "reporte-claro" : ""}>
          <div className="reporte-encabezado-impresion">
            <h1 style={{ margin: 0 }}>MinaTech IoT — Reporte {rep.tipo.toLowerCase()}</h1>
            <div>{rep.etiquetaPeriodo} · {rep.ambito}</div>
            <div>Generado el {new Date().toLocaleString("es-PE")}</div>
          </div>

          <div style={{ marginBottom: 12 }}>
            <strong style={{ fontSize: "calc(18px + var(--aumento-letra))" }}>{rep.etiquetaPeriodo}</strong>
            <span style={{ color: "var(--panel-texto-secundario)" }}> · {rep.ambito} · {rep.desde} al {rep.hasta}</span>
          </div>

          {rep.incluyeDatosEjemplo && (
            <div className="mensaje-error" style={{ marginBottom: 16 }}>
              Este reporte incluye <strong>datos de prueba</strong> (no son lecturas reales). Quítalos desde "Datos de ejemplo" cuando termine la demostración.
            </div>
          )}

          {rep.totales.diasConDatos === 0 && (
            <div className="texto-vacio">No hay datos en este periodo. Los resúmenes se guardan a diario; si el sistema es nuevo, aún no hay histórico.</div>
          )}

          <div className="grilla-reporte">
            <TarjetaReporte
              titulo="Lecturas registradas"
              valor={repEntero(rep.totales.totalLecturas)}
              detalle={`${rep.totales.diasConDatos} días con datos`}
              delta={repDelta(rep.totales.totalLecturas, rep.anterior.totalLecturas, false)}
            />
            <TarjetaReporte
              titulo="Alertas generadas"
              valor={repEntero(rep.totales.alertasGeneradas)}
              detalle={
                rep.totales.alertasGeneradas > 0
                  ? `${Math.round((rep.totales.alertasAtendidas / rep.totales.alertasGeneradas) * 100)}% atendidas (${repEntero(rep.totales.alertasAtendidas)})`
                  : "ninguna en el periodo"
              }
              delta={repDelta(rep.totales.alertasGeneradas, rep.anterior.alertasGeneradas, true)}
            />
            <TarjetaReporte
              titulo="Lecturas en riesgo"
              valor={repEntero(rep.totales.lecturasEnRiesgo)}
              detalle={`${repEntero(rep.totales.lecturasSobreUmbral)} sobre el umbral crítico`}
              delta={repDelta(rep.totales.lecturasEnRiesgo, rep.anterior.lecturasEnRiesgo, true)}
            />
            <TarjetaReporte
              titulo="Días con alerta crítica"
              valor={repEntero(rep.totales.diasConAlertaCritica)}
              delta={repDelta(rep.totales.diasConAlertaCritica, rep.anterior.diasConAlertaCritica, true)}
            />
            <TarjetaReporte
              titulo="Sensor con más alertas"
              valor={rep.totales.sensorConMasAlertas ? repEntero(rep.totales.alertasDelSensorConMasAlertas) : "—"}
              detalle={rep.totales.sensorConMasAlertas || "sin alertas en el periodo"}
            />
            <TarjetaReporte
              titulo="Mantenimientos programados"
              valor={repEntero(rep.mantenimiento.total)}
              detalle={`${rep.mantenimiento.preventivos} preventivos · ${rep.mantenimiento.correctivos} correctivos · ${rep.mantenimiento.completados} completados`}
            />
          </div>
          <div style={{ fontSize: "calc(12px + var(--aumento-letra))", color: "var(--panel-texto-secundario)", margin: "-8px 0 16px" }}>
            Comparado con: {rep.etiquetaAnterior}
          </div>

          <div className="grilla-reporte-graficas">
            <div className="tarjeta">{graficaSerie}</div>
            <div className="tarjeta">{graficaNiveles}</div>
          </div>

          <div className="reporte-horizontal">
            <div className="tarjeta">
              <div className="barra-acciones">
                <strong>Detalle por sensor</strong>
              </div>
              {rep.porSensor.length === 0 ? (
                <div className="texto-vacio">No hay sensores en el ámbito elegido.</div>
              ) : (
                <div className="tabla-wrap">
                  <table className="tabla">
                    <thead>
                      <tr>
                        <th>Sensor</th>
                        <th>Equipo</th>
                        <th>Lecturas</th>
                        <th>Promedio</th>
                        <th>Desv.</th>
                        <th>Mínimo</th>
                        <th>Máximo</th>
                        <th>En riesgo</th>
                        <th>Sobre umbral</th>
                        <th>Alertas</th>
                      </tr>
                    </thead>
                    <tbody>
                      {rep.porSensor.map((s) => (
                        <tr key={s.sensorId}>
                          <td>{s.sensorNombre}</td>
                          <td>{s.equipoNombre}</td>
                          <td>{repEntero(s.lecturas)}</td>
                          <td>{repNum(s.promedio)}</td>
                          <td>{repNum(s.desviacion)}</td>
                          <td title={repFechaHora(s.fechaMinimo)}>{repNum(s.minimo)}</td>
                          <td title={repFechaHora(s.fechaMaximo)}>{repNum(s.maximo)}</td>
                          <td>{repEntero(s.lecturasEnRiesgo)}</td>
                          <td>{repEntero(s.lecturasSobreUmbral)}</td>
                          <td>{s.alertas} ({s.alertasAtendidas} atend.)</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            <div className="tarjeta" style={{ marginTop: 20 }}>
              <div className="barra-acciones">
                <strong>Valores por sensor</strong>
                <span style={{ fontSize: "calc(12px + var(--aumento-letra))", color: "var(--panel-texto-secundario)" }}>
                  promedio de cada {rep.granularidad === "DIA" ? "día" : rep.granularidad === "SEMANA" ? "semana" : "mes"}, con el rango mínimo – máximo debajo
                </span>
              </div>
              {rep.filasValores.length === 0 ? (
                <div className="texto-vacio">No hay valores en este periodo.</div>
              ) : (
                <div className="tabla-wrap">
                  <table className="tabla tabla-valores">
                    <thead>
                      <tr>
                        <th>{rep.granularidad === "DIA" ? "Día" : rep.granularidad === "SEMANA" ? "Semana (inicio)" : "Mes"}</th>
                        {rep.columnasSensores.map((c) => (
                          <th key={c.sensorId} title={`${c.nombre} — ${c.equipoNombre}`}>
                            {c.nombre}
                            <div className="tabla-valores-unidad">{c.unidad ? `(${c.unidad})` : ""} · {c.equipoNombre}</div>
                          </th>
                        ))}
                      </tr>
                    </thead>
                    <tbody>
                      {rep.filasValores.map((f) => (
                        <tr key={f.fecha}>
                          <td style={{ whiteSpace: "nowrap" }}>{repEtiquetaFila(rep.granularidad, f.fecha)}</td>
                          {f.promedio.map((p, i) => (
                            <td key={i}>
                              {p === null || p === undefined ? "—" : (
                                <>
                                  <div>{repNum(p, 1)}</div>
                                  <div className="tabla-valores-rango">{repNum(f.minimo[i], 1)} – {repNum(f.maximo[i], 1)}</div>
                                </>
                              )}
                            </td>
                          ))}
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

window.Reportes = Reportes;
