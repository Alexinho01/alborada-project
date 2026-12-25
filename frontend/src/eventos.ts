import { diasDesde, fechaBreve, mesSolo } from './formato'

export type Tipo = 'UNIDAD' | 'GRUPO' | 'DISTRITO'
export const nombreTipo: Record<Tipo, string> = { UNIDAD: 'De la unidad', GRUPO: 'De grupo', DISTRITO: 'Distrital' }

export interface Evento {
  id: number
  nombre: string
  tipo: Tipo
  fecha: string | null
  fechaFin: string | null
  encargado: string | null
  valor: number | null
  unidadId: number | null
  unidad: string | null
  puedeCorregir: boolean
  coincide: { id: number; nombre: string; unidad: string | null }[]
}

export const termina = (e: Evento) => e.fechaFin ?? e.fecha
export const yaPaso = (e: Evento, hoy: string) => !!e.fecha && termina(e)! < hoy

export function cuando({ fecha, fechaFin }: Pick<Evento, 'fecha' | 'fechaFin'>, hoy: string) {
  if (!fecha) return 'Sin fecha'
  const anio = hoy.slice(0, 4)
  if (!fechaFin || fechaFin === fecha) return fechaBreve(fecha, anio)
  const desde = fecha.slice(0, 7) === fechaFin.slice(0, 7) ? String(Number(fecha.slice(8))) : fechaBreve(fecha, anio)
  return `${desde} al ${fechaBreve(fechaFin, anio)}`
}

export function faltan(e: Evento, hoy: string) {
  if (!e.fecha) return 'Fecha por definir'
  if (yaPaso(e, hoy)) return 'Ya pasó'
  if (e.fecha <= hoy) return e.fechaFin && e.fechaFin !== e.fecha ? 'En curso' : 'Hoy'
  const dias = -diasDesde(e.fecha)
  return dias === 1 ? 'Mañana' : `Faltan ${dias} días`
}

export const corto = (iso: string) => mesSolo(iso.slice(0, 7)).slice(0, 3)
