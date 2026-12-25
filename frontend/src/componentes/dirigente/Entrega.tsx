import type { Apoderado } from './apoderado'
import EnlaceContrasena from '../EnlaceContrasena'

// Cómo entra el apoderado: el enlace si la cuenta es nueva, o el aviso de que ya tenía
export default function Entrega({ apoderado: { nombre, cuentaNueva, enlace, whatsapp, correo, aviso } }: { apoderado: Apoderado }) {
  if (!cuentaNueva || !enlace) {
    return (
      <p>
        {nombre} ya tenía cuenta. {aviso}.
      </p>
    )
  }
  return <EnlaceContrasena nombre={nombre} enlace={enlace} whatsapp={whatsapp ?? null} correo={correo} />
}
