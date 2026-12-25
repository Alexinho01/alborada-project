// Las formas y las sumas de la planilla del tesorero. El reparto viene calculado del servidor
import { suma, sumaFalta } from './resumen'
import type { Deuda } from './tipos'

// Con qué paga alguien en el momento; SALDO lo pone el servidor cuando el saldo cubre todo
export type MedioDirecto = 'EFECTIVO' | 'TRANSFERENCIA'
export type Medio = MedioDirecto | 'SALDO'
export const nombreMedio: Record<Medio, string> = { EFECTIVO: 'Efectivo', TRANSFERENCIA: 'Transferencia', SALDO: 'Saldo' }
export const mediosDirectos: MedioDirecto[] = ['EFECTIVO', 'TRANSFERENCIA']

export interface DeudaPlanilla {
  id: number
  tipo: Deuda['tipo']
  mes: string | null
  cobroId: number | null
  monto: number
  abonado?: number
  estado: Deuda['estado']
  atrasada: boolean
  medio?: Medio | null
}

export interface Persona {
  beneficiarioId: number | null
  usuarioId: number | null
  nombre: string
  unidad: string | null
  tipo: 'BENEFICIARIO' | 'DIRIGENTE' | 'APODERADO'
  activo: boolean
  atrasado: number
  saldo: number
  deudas: DeudaPlanilla[]
}

export interface Reparto {
  unidad: string
  total: number
  grupo: number
  formacion: number
  parteUnidad: number
}

export interface Planilla {
  anio: number
  anios: number[]
  temporada: string
  cobros: { id: number; motivo: string; unidad: string | null; beneficio: boolean }[]
  personas: Persona[]
  reparto: Reparto[]
  // Lo que queda, descontadas las rendiciones transferidas y los gastos
  dinero: { grupo: Caja; formacion: Caja; unidades: (Caja & { unidadId: number; unidad: string; aporte: number })[] }
}

export interface Caja {
  recaudado: number
  gastado: number
  queda: number
  // Lo que el grupo puso a las unidades; gastado ya lo incluye
  aportes?: number
}

export interface Cobro {
  id: number
  motivo: string
  monto: number
  vence: string
  unidad: string | null
  deudas: number
  pagadas: number
  anulado: boolean
  beneficio: boolean
  campamento?: boolean
}

export interface PagoHecho {
  id: number
  fecha: string
  total: number
  medio: Medio
  saldoUsado: number
  beneficiarioId: number | null
  usuarioId: number | null
  nombre: string
  unidad: string | null
  deudas: Pick<Deuda, 'id' | 'tipo' | 'motivo' | 'mes' | 'monto'>[]
}

export const clave = (p: Persona) => (p.beneficiarioId ? `beneficiario=${p.beneficiarioId}` : `usuario=${p.usuarioId}`)

export const deudasDe = (personas: Persona[]) => personas.flatMap((p) => p.deudas)
export const pagado = (deudas: DeudaPlanilla[]) => suma(deudas.map((d) => ({ monto: d.estado === 'PAGADO' ? d.monto : (d.abonado ?? 0) })))
export const porPagar = (deudas: DeudaPlanilla[]) => sumaFalta(deudas.filter((d) => d.estado === 'PENDIENTE'))
export const sumar = (valores: number[]) => valores.reduce((a, b) => a + b, 0)

export function sumarReparto(filas: Reparto[]) {
  return {
    total: sumar(filas.map((f) => f.total)),
    grupo: sumar(filas.map((f) => f.grupo)),
    formacion: sumar(filas.map((f) => f.formacion)),
    parteUnidad: sumar(filas.map((f) => f.parteUnidad)),
  }
}
