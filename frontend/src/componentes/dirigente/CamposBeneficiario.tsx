import type { ISODateString } from '@astryxdesign/core/Calendar'
import { DateInput } from '@astryxdesign/core/DateInput'
import { TextInput } from '@astryxdesign/core/TextInput'
import type { DatosBeneficiario } from './beneficiario'

interface Props<T> {
  datos: T
  cambiar: (datos: T) => void
  problemas: Record<keyof DatosBeneficiario, string>
  revisado: boolean
  hoy: string
  // Lo que el servidor dijo del RUT, junto a su campo
  errorRut?: string
  etiquetaDireccion?: string
  // Campos que van antes de la dirección
  children?: React.ReactNode
}

export default function CamposBeneficiario<T extends DatosBeneficiario>({ datos, cambiar, problemas, revisado, hoy, errorRut, etiquetaDireccion = 'Dirección (opcional)', children }: Props<T>) {
  const estado = (mensaje: string) => (mensaje ? { type: 'error' as const, message: mensaje } : undefined)
  const de = (campo: keyof DatosBeneficiario) => (revisado ? estado(problemas[campo]) : undefined)
  return (
    <>
      <div className="ancho">
        <TextInput label="Nombre completo" value={datos.nombre} onChange={(nombre) => cambiar({ ...datos, nombre })} status={de('nombre')} autoComplete="off" />
      </div>
      <TextInput label="RUT" value={datos.rut} onChange={(rut) => cambiar({ ...datos, rut })} placeholder="Por ejemplo, 12.345.678-5" status={errorRut ? estado(errorRut) : de('rut')} autoComplete="off" />
      <DateInput label="Fecha de nacimiento" value={(datos.nacimiento || undefined) as ISODateString | undefined} max={hoy as ISODateString} onChange={(v) => cambiar({ ...datos, nacimiento: v ?? '' })} status={de('nacimiento')} />
      {children}
      <div className="ancho">
        <TextInput label={etiquetaDireccion} value={datos.direccion} onChange={(direccion) => cambiar({ ...datos, direccion })} autoComplete="off" />
      </div>
    </>
  )
}
