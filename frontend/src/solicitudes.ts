export interface Solicitud {
  id: number
  unidadId: number
  unidad: string
  monto: number
  motivo: string
  estado: 'POR_REVISAR' | 'ACEPTADA' | 'RECHAZADA'
  fecha: string
  pedidaPor: string
  // Lo que puso el grupo al aceptarla
  aporte: number | null
  // Motivo del rechazo
  respuesta?: string | null
  // Solo en las que están por revisar
  tiene?: number | null
  comprado?: number | null
  falta?: number | null
}

export const estados: Record<Solicitud['estado'], { texto: string; clase: string }> = {
  POR_REVISAR: { texto: 'Por revisar', clase: 'et' },
  ACEPTADA: { texto: 'Aceptada', clase: 'et ok' },
  RECHAZADA: { texto: 'Rechazada', clase: 'et debe' },
}
