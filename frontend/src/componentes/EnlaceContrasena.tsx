import { useState } from 'react'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { TextInput } from '@astryxdesign/core/TextInput'
import type { Enlace } from '../cuentas'

// El enlace solo vive en memoria: no se guarda en el navegador ni en la URL
type Props = Enlace & { nombre: string }

export default function EnlaceContrasena({ nombre, enlace, whatsapp, correo }: Props) {
  const [copia, setCopia] = useState('')

  async function copiar() {
    try {
      await navigator.clipboard.writeText(enlace)
      setCopia('Enlace copiado.')
    } catch {
      setCopia('No pudimos copiarlo. Selecciónalo y cópialo a mano.')
    }
  }

  const aMano = (
    <>
      <p>Mándale a {nombre} el enlace para crear su contraseña. Dura 48 horas y sirve una vez. Si sales de aquí no se vuelve a mostrar.</p>
      <div className="estirado">
        <TextInput label="Enlace para crear la contraseña" value={enlace} onChange={() => {}} isReadOnly />
      </div>
      <div className="acc">
        <Button variant="primary" label="Copiar enlace" onClick={copiar} />
        {whatsapp && <Button className="borde" label="Enviar por WhatsApp" href={whatsapp} target="_blank" rel="noreferrer" />}
      </div>
      <p className="s" role="status">{copia}</p>
    </>
  )

  if (correo === 'ENVIADO') {
    return (
      <>
        <p>Le enviamos a {nombre} un correo para crear su contraseña. Dura 48 horas y sirve una vez. Si no lo ve, que revise los correos no deseados.</p>
        <details className="estirado">
          <summary style={{ padding: '10px 0', cursor: 'pointer', textDecoration: 'underline' }}>¿No le llegó?</summary>
          <div style={{ display: 'grid', gap: 12, marginTop: 8 }}>{aMano}</div>
        </details>
      </>
    )
  }
  return (
    <>
      {correo === 'FALLO' && (
        <div className="estirado" role="alert">
          <Banner status="warning" title="No pudimos enviar el correo. Mándale el enlace tú:" />
        </div>
      )}
      {aMano}
    </>
  )
}
