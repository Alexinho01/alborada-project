import { TextInput } from '@astryxdesign/core/TextInput'
import { problemasApoderado, type DatosApoderado } from './apoderado'

interface Props {
  datos: DatosApoderado
  cambiar: (datos: DatosApoderado) => void
  revisado: boolean
}

export default function CamposApoderado({ datos, cambiar, revisado }: Props) {
  const problemas = problemasApoderado(datos)
  const campo = (clave: keyof DatosApoderado) => ({
    value: datos[clave],
    onChange: (v: string) => cambiar({ ...datos, [clave]: v }),
    status: revisado && problemas[clave] ? { type: 'error' as const, message: problemas[clave] } : undefined,
    autoComplete: 'off',
  })

  return (
    <>
      <div className="ancho">
        <TextInput label="Nombre del apoderado" {...campo('nombre')} />
      </div>
      <TextInput label="Correo" type="email" {...campo('correo')} />
      <TextInput label="Teléfono" type="tel" {...campo('telefono')} />
      <p className="s ancho">Basta con uno de los dos. Con eso entrará a la app.</p>
    </>
  )
}
