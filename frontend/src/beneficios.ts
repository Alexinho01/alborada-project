// Las formas de los beneficios y los saldos, como las entrega el servidor
import type { MedioDirecto, Medio } from './planilla'

export interface Beneficio {
  id: number
  nombre: string
  valorVenta: number
  obligatorias: number
  vence: string
  unidad: string | null
  personas: number
  pagaron: number
  alGrupo: number
  aSaldos: number
  anulado: boolean
}

export interface Vendedor {
  beneficiarioId: number
  nombre: string
  unidad: string
  pagado: boolean
  vendidas: number | null
  alSaldo: number
  medio: Medio | null
  fecha: string | null
}

export interface Ventas {
  beneficio: Beneficio
  personas: Vendedor[]
}

export interface Venta {
  beneficiarioId: number
  vendidas: number
  medio: MedioDirecto
}

export interface Saldo {
  beneficiarioId: number
  nombre: string
  unidad: string
  saldo: number
}

export interface Movimiento {
  id: number
  fecha: string
  monto: number
  motivo: string
}

export const cuantasObligatorias = (n: number) => (n ? `${n} ${n > 1 ? 'obligatorias' : 'obligatoria'}` : 'sin obligatorias')
