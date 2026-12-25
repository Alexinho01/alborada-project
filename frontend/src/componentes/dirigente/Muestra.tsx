// Cómo le llega el mensaje a la familia. Los textos calzan con los del servidor
export default function Muestra({ porCorreo, apoderado, beneficiario, unidad }: { porCorreo: boolean; apoderado: string; beneficiario: string; unidad: string }) {
  const nombre = apoderado.trim().replace(/\s+/g, ' ')
  if (porCorreo) {
    return (
      <div className="carta">
        <p>
          Asunto: <b>Crea tu contraseña de Alborada</b>
        </p>
        <p>
          Hola <b>{nombre || '(nombre)'}</b>:
        </p>
        <p>Ya tienes una cuenta en Alborada, la aplicación del Grupo Guías y Scouts Alborada. Para entrar, crea tu contraseña aquí:</p>
        <p className="url">Enlace para entrar</p>
        <p>El enlace dura 48 horas y sirve una sola vez. Si venció, pídele otro al administrador.</p>
        <p>Si no esperabas este correo, no tienes que hacer nada.</p>
        <p>Este correo se envía solo. Nadie lee las respuestas.</p>
      </div>
    )
  }
  return (
    <div className="carta">
      <p>
        Hola <b>{nombre.split(' ')[0] || '(nombre)'}</b>. Inscribimos a <b>{beneficiario.trim() || '(nombre y apellido)'}</b> en {unidad} del grupo Alborada. Entra aquí para crear tu contraseña y completar sus datos (el enlace dura 48 horas y sirve una sola vez):
      </p>
      <p className="url">Enlace para entrar</p>
    </div>
  )
}
