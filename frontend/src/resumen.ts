// Las cuentas del apoderado, sin nada de pantalla: Inicio y Pagos usan las mismas
import { mes, mesSolo, monto } from './formato'
import type { Beneficiario, Deuda } from './tipos'

export type ConDeudas = Beneficiario & { deudas: Deuda[] }

// Quien mira, cuando también va al campamento
export const PROPIO = 'Tú'
export const tiene = (nombre: string) => (nombre === PROPIO ? 'Tienes' : `${nombre} tiene`)
// Para "El plazo más cercano es el..., de"
export const deQuien = (nombre: string) => (nombre === PROPIO ? 'tu campamento' : nombre)

export interface Pago {
  persona: ConDeudas
  fechaPago: string
  deudas: Deuda[]
  total: number
}

// En centavos, para que la suma no arrastre decimales
export const suma = (deudas: { monto: number }[]) => deudas.reduce((total, d) => total + Math.round(d.monto * 100), 0) / 100

// Lo que queda por pagar de una deuda
export const falta = (d: { monto: number; abonado?: number }) => d.monto - (d.abonado ?? 0)
export const sumaFalta = (deudas: { monto: number; abonado?: number }[]) => suma(deudas.map((d) => ({ monto: falta(d) })))

export function estadoDeCuenta(deudas: Deuda[]) {
  const pendientes = deudas.filter((d) => d.estado === 'PENDIENTE')
  const atrasadas = pendientes.filter((d) => d.atrasada)
  return {
    tipo: atrasadas.length ? 'atrasado' : pendientes.length ? 'porPagar' : 'alDia',
    total: sumaFalta(pendientes),
    atrasadas,
    // El más cercano
    plazo: pendientes.map((d) => d.vence).sort()[0],
  } as const
}

export function etiquetaDeCuenta(deudas: Deuda[]) {
  const { tipo, total } = estadoDeCuenta(deudas)
  if (tipo === 'atrasado') return { variante: 'error', texto: `Debe ${monto(total)}` } as const
  if (tipo === 'porPagar') return { variante: 'warning', texto: `Por pagar ${monto(total)}` } as const
  return { variante: 'success', texto: 'Al día' } as const
}

export function cuantasAtrasadas(atrasadas: Deuda[]) {
  const una = atrasadas.length === 1
  if (atrasadas.every((d) => d.tipo === 'CUOTA_MENSUAL')) return `${atrasadas.length} ${una ? 'cuota atrasada' : 'cuotas atrasadas'}`
  return `${atrasadas.length} ${una ? 'cobro atrasado' : 'cobros atrasados'}`
}

// Un pago es lo que se pagó de una persona en el mismo instante
export function historial(personas: ConDeudas[]): Pago[] {
  const pagos = personas.flatMap((persona) => {
    const grupos = new Map<string, Deuda[]>()
    for (const d of persona.deudas) {
      if (d.estado === 'PAGADO' && d.fechaPago) grupos.set(d.fechaPago, [...(grupos.get(d.fechaPago) ?? []), d])
    }
    return [...grupos].map(([fechaPago, deudas]) => ({ persona, fechaPago, deudas, total: suma(deudas) }))
  })
  return pagos.sort((a, b) => b.fechaPago.localeCompare(a.fechaPago))
}

// Con anioActual, el año se omite cuando es ese
export function queSePago(deudas: Deuda[], anioActual?: string) {
  const cuotas = deudas.filter((d) => d.tipo === 'CUOTA_MENSUAL' && d.mes).sort((a, b) => a.mes!.localeCompare(b.mes!))
  const partes = deudas
    .filter((d) => !cuotas.includes(d))
    .map((d) => (d.tipo === 'REGISTRO' && d.mes ? `${d.motivo} ${d.mes.slice(0, 4)}` : d.motivo))
  if (cuotas.length) {
    const anio = cuotas[0].mes!.slice(0, 4)
    const mismoAnio = cuotas.every((d) => d.mes!.startsWith(anio))
    const meses = new Intl.ListFormat('es-CL').format(cuotas.map((d) => (mismoAnio ? mesSolo(d.mes!) : mes(d.mes!))))
    const de = mismoAnio && anio !== anioActual ? ` de ${anio}` : ''
    partes.push(`${partes.length ? 'c' : 'C'}${cuotas.length === 1 ? 'uota' : 'uotas'} de ${meses}${de}`)
  }
  return new Intl.ListFormat('es-CL').format(partes)
}

export const ultimasCuotas = (deudas: Deuda[]) =>
  deudas
    .filter((d) => d.tipo === 'CUOTA_MENSUAL' && d.estado !== 'ANULADA' && d.mes)
    .sort((a, b) => a.mes!.localeCompare(b.mes!))
    .slice(-5)

// El primer nombre, salvo que dos se llamen igual
export function nombreCorto(persona: Beneficiario, todas: Beneficiario[]) {
  const primero = persona.nombre.split(' ')[0]
  return todas.some((otra) => otra.id !== persona.id && otra.nombre.split(' ')[0] === primero) ? persona.nombre : primero
}

const enChile = new Intl.DateTimeFormat('en-CA', { timeZone: 'America/Santiago', year: 'numeric', month: '2-digit' })

// "2026-12"
export const mesEnChile = (ahora = new Date()) => enChile.format(ahora).slice(0, 7)

// La temporada de la credencial va de abril a enero y lleva el año en que empieza
export function temporada(anioMes: string) {
  const anio = Number(anioMes.slice(0, 4))
  return String(anioMes.slice(5) >= '04' ? anio : anio - 1)
}

// La que manda cuando hay varias del mismo período: primero lo que falta pagar
const laQueVale = (deudas: Deuda[]) =>
  deudas.find((d) => d.estado === 'PENDIENTE') ?? deudas.find((d) => d.estado === 'PAGADO') ?? deudas.find((d) => d.estado === 'VENCIDA') ?? deudas.find((d) => d.estado === 'PERDONADA')

export const cuotaDelMes = (deudas: Deuda[], anioMes: string) =>
  laQueVale(deudas.filter((d) => d.tipo === 'CUOTA_MENSUAL' && d.mes === anioMes))

export const credencialDeTemporada = (deudas: Deuda[], anio: string) =>
  laQueVale(deudas.filter((d) => d.tipo === 'REGISTRO' && d.mes?.startsWith(anio)))

export function casilla(d: Deuda | undefined) {
  if (!d) return 'sinCobro'
  if (d.estado === 'PAGADO') return 'pagada'
  if (d.estado === 'VENCIDA') return 'vencida'
  if (d.estado === 'PERDONADA') return 'perdonada'
  return d.atrasada ? 'debe' : 'porPagar'
}

// El año en curso y los demás que tengan cuotas, para moverse entre ellos
export function aniosConCuotas(personas: ConDeudas[], actual: string) {
  const otros = personas.flatMap((p) => p.deudas.filter((d) => d.tipo === 'CUOTA_MENSUAL' && d.estado !== 'ANULADA' && d.mes))
  return [...new Set([actual, ...otros.map((d) => d.mes!.slice(0, 4))])].sort()
}

export function concepto(d: Deuda, anioActual: string) {
  if (!d.mes) return d.motivo
  if (d.tipo === 'CUOTA_MENSUAL') return queSePago([d], anioActual)
  return d.tipo === 'REGISTRO' ? `${d.motivo} ${d.mes.slice(0, 4)}` : d.motivo
}

// Quién y qué está atrasado; con muchos meses va el conteo y no la lista
export function quienDebe(personas: ConDeudas[], anioActual: string) {
  const deben = personas
    .map((p) => ({ nombre: nombreCorto(p, personas), atrasadas: estadoDeCuenta(p.deudas).atrasadas }))
    .filter((x) => x.atrasadas.length)
  const lista = new Intl.ListFormat('es-CL')
  if (deben.length > 2 && !deben.some((x) => x.nombre === PROPIO)) return `${lista.format(deben.map((x) => x.nombre))} tienen ${cuantasAtrasadas(deben.flatMap((x) => x.atrasadas))}.`
  return deben
    .map(({ nombre, atrasadas }) => {
      if (atrasadas.length > 3 || !atrasadas.every((d) => d.tipo === 'CUOTA_MENSUAL' && d.mes)) {
        return `${tiene(nombre)} ${cuantasAtrasadas(atrasadas)}.`
      }
      const meses = atrasadas.map((d) => d.mes!).sort()
      const textos = meses.map((m) => (m.startsWith(anioActual) ? mesSolo(m) : mes(m)))
      return `${tiene(nombre)} ${meses.length === 1 ? 'atrasada la cuota' : 'atrasadas las cuotas'} de ${lista.format(textos)}.`
    })
    .join(' ')
}
