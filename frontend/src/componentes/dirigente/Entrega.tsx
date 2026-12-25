import { useState } from 'react'
import { Button } from '@astryxdesign/core/Button'
import { TextInput } from '@astryxdesign/core/TextInput'
import type { Apoderado } from './apoderado'

// Cómo entra el apoderado: el enlace si la cuenta es nueva, o el aviso de que ya tenía
export default function Entrega({ apoderado: { nombre, cuentaNueva, enlace, whatsapp, aviso } }: { apoderado: Apoderado }) {
  const [copia, setCopia] = useState('')

  async function copiar() {
    try {
      await navigator.clipboard.writeText(enlace!)
      setCopia('Enlace copiado.')
    } catch {
      setCopia('No pudimos copiarlo. Selecciónalo y cópialo a mano.')
    }
  }

  if (!cuentaNueva || !enlace) {
    return (
      <p>
        {nombre} ya tenía cuenta. {aviso}.
      </p>
    )
  }
  return (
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
}
