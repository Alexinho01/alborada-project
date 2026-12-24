// Las cuentas del apoderado, sin nada de pantalla: Inicio y Pagos usan las mismas
import { mes, mesSolo, monto } from './formato'
import type { Beneficiario, Deuda } from './tipos'

export type ConDeudas = Beneficiario & { deudas: Deuda[] }

export interface Pago {
  persona: ConDeudas
  fechaPago: string
  deudas: Deuda[]
  total: number
}

// En centavos, para que la suma no arrastre decimales
export const suma = (deudas: Deuda[]) => deudas.reduce((total, d) => total + Math.round(d.monto * 100), 0) / 100

export function estadoDeCuenta(deudas: Deuda[]) {
  const pendientes = deudas.filter((d) => d.estado === 'PENDIENTE')
  const atrasadas = pendientes.filter((d) => d.atrasada)
  return {
    tipo: atrasadas.length ? 'atrasado' : pendientes.length ? 'porPagar' : 'alDia',
    total: suma(pendientes),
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

export function queSePago(deudas: Deuda[]) {
  const cuotas = deudas.filter((d) => d.tipo === 'CUOTA_MENSUAL' && d.mes).sort((a, b) => a.mes!.localeCompare(b.mes!))
  const partes = deudas
    .filter((d) => !cuotas.includes(d))
    .map((d) => (d.tipo === 'REGISTRO' && d.mes ? `${d.motivo} ${d.mes.slice(0, 4)}` : d.motivo))
  if (cuotas.length) {
    const anio = cuotas[0].mes!.slice(0, 4)
    const mismoAnio = cuotas.every((d) => d.mes!.startsWith(anio))
    const meses = new Intl.ListFormat('es-CL').format(cuotas.map((d) => (mismoAnio ? mesSolo(d.mes!) : mes(d.mes!))))
    partes.push(`${partes.length ? 'c' : 'C'}${cuotas.length === 1 ? 'uota' : 'uotas'} de ${meses}${mismoAnio ? ` de ${anio}` : ''}`)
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
