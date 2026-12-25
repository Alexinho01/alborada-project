import { useState } from 'react'
import { Button } from '@astryxdesign/core/Button'
import { TextInput } from '@astryxdesign/core/TextInput'

// El enlace solo vive en memoria: no se guarda en el navegador ni en la URL
export default function EnlaceContrasena({ nombre, enlace, whatsapp }: { nombre: string; enlace: string; whatsapp: string | null }) {
  const [copia, setCopia] = useState('')

  async function copiar() {
    try {
      await navigator.clipboard.writeText(enlace)
      setCopia('Enlace copiado.')
    } catch {
      setCopia('No pudimos copiarlo. Selecciónalo y cópialo a mano.')
    }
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
