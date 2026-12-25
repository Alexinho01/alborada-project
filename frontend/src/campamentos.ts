import { diasDesde, fechaBreve, hoyEnChile, mesSolo, monto } from './formato'

export type Pagan = 'BENEFICIARIOS' | 'TODOS'

export interface Fechas {
  vence: string
  desde?: string | null
  hasta?: string | null
}

export interface Resumen extends Fechas {
  id: number
  nombre: string
  precio: number
  precioApoderado: number
  beneficiarios: number
  apoderados: number
  dirigentes: number
  juntado: number
  gastado: number
  anulado: boolean
}

export interface Costo {
  id: number
  nombre: string
  valor: number
  cantidad: number
  dias: number | null
  pagan: Pagan
  previsto: number
  gastado: number
}

export interface Persona {
  deudaId: number
  beneficiarioId: number | null
  usuarioId: number | null
  nombre: string
  unidad: string | null
  precio: number
  abonado: number
  falta: number
}

export interface GastoCampamento {
  id: number
  costoId: number
  fecha: string
  que: string
  monto: number
  estado: 'ACEPTADO' | 'ANULADO'
  motivo: string | null
  anotadoPor: string
}

export interface Campamento extends Fechas {
  id: number
  nombre: string
  precio: number
  precioApoderado: number
  dirigentes: number
  anulado: boolean
  costos: Costo[]
  personas: Persona[]
  gastos: GastoCampamento[]
  juntado: number
  gastado: number
  eventoId?: number | null
}

export interface EventoCampamento {
  id: number
  nombre: string
  unidad: string | null
  fecha: string
  fechaFin: string | null
}

export interface Posibles {
  unidades: { unidadId: number; unidad: string; beneficiarios: { id: number; nombre: string }[] }[]
  apoderados: { id: number; nombre: string }[]
  eventos?: EventoCampamento[]
}

export interface Desglose extends Fechas {
  nombre: string
  precio: number
  precioApoderado: number
  costos: { nombre: string; valor: number; cantidad: number; dias: number | null; total: number; entre: number }[]
  mios: {
    beneficiarioId: number | null
    usuarioId: number | null
    precio: number
    abonado: number
    falta: number
    abonos: { deudaId: number; fecha: string; monto: number }[]
  }[]
}

export const juntar = (partes: string[]) => new Intl.ListFormat('es-CL').format(partes)

// "18 de enero" a "24 de enero" queda "Del 18 al 24 de enero"
export function rango(desde: string, hasta: string, anio: string) {
  if (desde === hasta) return `El ${fechaBreve(desde, anio)}`
  const inicio = desde.slice(0, 7) === hasta.slice(0, 7) ? String(Number(desde.slice(8, 10))) : desde.startsWith(hasta.slice(0, 4)) ? `${Number(desde.slice(8, 10))} de ${mesSolo(desde.slice(0, 7))}` : fechaBreve(desde, anio)
  return `Del ${inicio} al ${fechaBreve(hasta, anio)}`
}

const faltan = (dias: number) => (dias === 1 ? 'Falta 1 día' : `Faltan ${dias} días`)

// Con evento, cuándo es el campamento; sin evento, hasta cuándo se paga
export function cuando({ vence, desde, hasta }: Fechas) {
  const hoy = hoyEnChile()
  const anio = hoy.slice(0, 4)
  if (desde && hasta) {
    const antes = -diasDesde(desde)
    return `${rango(desde, hasta, anio)}. ${antes > 0 ? faltan(antes) : hoy <= hasta ? 'Es ahora' : 'Ya terminó'}`
  }
  const dias = -diasDesde(vence)
  if (dias < 0) return `El plazo para pagar terminó el ${fechaBreve(vence, anio)}`
  return `Se paga hasta el ${fechaBreve(vence, anio)}. ${dias ? faltan(dias) : 'Es hoy'}`
}

export function cuentaDe(c: { valor: number; cantidad: number; dias: number | null }) {
  if (c.dias) return `${monto(c.valor)} por persona cada día. ${c.cantidad === 1 ? 'Va 1 persona' : `Van ${c.cantidad} personas`} por ${c.dias === 1 ? '1 día' : `${c.dias} días`}`
  return c.cantidad === 1 ? `Uno solo, cuesta ${monto(c.valor)}` : `Son ${c.cantidad}, cada uno cuesta ${monto(c.valor)}`
}

export function porque(precio: number, apoderado: number, soloBeneficiarios: string[]) {
  if (precio === apoderado) return 'Beneficiarios y apoderados pagan lo mismo.'
  return `El apoderado paga ${monto(precio - apoderado)} menos porque no se le cobra: ${juntar(soloBeneficiarios.map((n) => n.toLowerCase()))}.`
}

export interface Parte {
  total: number
  todos: boolean
}

// La misma cuenta del servidor: se divide una sola vez y sube a la centena. Al guardar manda el servidor
export function precios(costos: Parte[], beneficiarios: number, apoderados: number) {
  const todos = beneficiarios + apoderados
  const deTodos = costos.filter((c) => c.todos).reduce((s, c) => s + c.total, 0)
  const solos = costos.filter((c) => !c.todos).reduce((s, c) => s + c.total, 0)
  return {
    beneficiario: beneficiarios ? Math.ceil((solos * todos + deTodos * beneficiarios) / (beneficiarios * todos * 100)) * 100 : 0,
    apoderado: todos ? Math.ceil(deTodos / (todos * 100)) * 100 : 0,
  }
}
