const { useState: useStateRec } = React;

/** "¿Olvidaste tu contraseña?": 1) pide el código por correo, 2) escribe el código y la contraseña nueva. */
function RecuperarPassword({ irALogin }) {
  const [paso, setPaso] = useStateRec(1);
  const [email, setEmail] = useStateRec("");
  const [codigo, setCodigo] = useStateRec("");
  const [password, setPassword] = useStateRec("");
  const [repetir, setRepetir] = useStateRec("");
  const [error, setError] = useStateRec("");
  const [info, setInfo] = useStateRec("");
  const [cargando, setCargando] = useStateRec(false);
  const [listo, setListo] = useStateRec(false);

  async function pedirCodigo(e) {
    e.preventDefault();
    setError("");
    setCargando(true);
    try {
      const r = await Api.recuperarPassword(email.trim());
      setInfo(r.mensaje);
      setPaso(2);
    } catch (err) {
      setError(err.message);
    } finally {
      setCargando(false);
    }
  }

  async function cambiar(e) {
    e.preventDefault();
    setError("");
    if (password !== repetir) {
      setError("Las contraseñas no coinciden.");
      return;
    }
    setCargando(true);
    try {
      await Api.restablecerPassword(email.trim(), codigo.trim(), password);
      setListo(true);
    } catch (err) {
      setError(err.message);
    } finally {
      setCargando(false);
    }
  }

  return (
    <div className="auth-wrapper">
      <div className="auth-card">
        <div className="auth-logo">
          <div className="auth-logo-badge">
            <Icons.Logo size={20} />
          </div>
          <div className="auth-logo-texto">MinaTech IoT</div>
        </div>

        {listo ? (
          <>
            <div className="mensaje-exito">Contraseña actualizada. Ya puedes iniciar sesión con la nueva.</div>
            <button className="boton-primario" type="button" onClick={irALogin}>
              Ir a iniciar sesión
            </button>
          </>
        ) : paso === 1 ? (
          <>
            <div className="auth-subtitulo">Escribe tu correo y te enviamos un código para crear una contraseña nueva.</div>
            {error && <div className="mensaje-error">{error}</div>}
            <form onSubmit={pedirCodigo}>
              <div className="campo">
                <label>Correo electronico</label>
                <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
              </div>
              <button className="boton-primario" type="submit" disabled={cargando}>
                {cargando ? "Enviando..." : "Enviar código"}
              </button>
            </form>
            <div className="enlace-auth" style={{ marginTop: 8 }}>
              ¿Ya tienes un código?{" "}
              <button type="button" onClick={() => setPaso(2)}>Ingresarlo</button>
            </div>
          </>
        ) : (
          <>
            <div className="auth-subtitulo">{info || "Ingresa el código que recibiste y tu contraseña nueva."}</div>
            {error && <div className="mensaje-error">{error}</div>}
            <form onSubmit={cambiar}>
              <div className="campo">
                <label>Correo electronico</label>
                <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
              </div>
              <div className="campo">
                <label>Código</label>
                <input
                  value={codigo}
                  onChange={(e) => setCodigo(e.target.value)}
                  placeholder="XXXX-XXXX"
                  style={{ fontFamily: "var(--fuente-mono)", letterSpacing: 1 }}
                  required
                />
              </div>
              <div className="campo">
                <label>Contraseña nueva (mínimo 8 caracteres)</label>
                <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} minLength={8} required />
              </div>
              <div className="campo">
                <label>Repite la contraseña</label>
                <input type="password" value={repetir} onChange={(e) => setRepetir(e.target.value)} minLength={8} required />
              </div>
              <button className="boton-primario" type="submit" disabled={cargando}>
                {cargando ? "Guardando..." : "Cambiar contraseña"}
              </button>
            </form>
          </>
        )}

        {!listo && (
          <div className="enlace-auth" style={{ marginTop: 8 }}>
            <button type="button" onClick={irALogin}>Volver a iniciar sesión</button>
          </div>
        )}
      </div>
    </div>
  );
}

window.RecuperarPassword = RecuperarPassword;
