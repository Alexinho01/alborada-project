import caminantes from './unidades-logos/caminantes.svg'
import golondrinas from './unidades-logos/golondrinas.svg'
import guias from './unidades-logos/guias.svg'
import lobatos from './unidades-logos/lobatos.svg'
import pioneros from './unidades-logos/pioneros.svg'
import scouts from './unidades-logos/scouts.svg'

// Colores (el principal y, si tiene, el segundo) y logo de cada unidad, según el manual de marca
const colores: Record<string, [string, string?]> = {
  Golondrinas: ['#002277', '#FFCC00'],
  Lobatos: ['#FFDE17', '#000099'],
  Guías: ['#02A9D8', '#FFC600'],
  Scouts: ['#008239'],
  Pioneros: ['#4B3C8F'],
  Caminantes: ['#EA1F1F', '#FFC600'],
}
const logos: Record<string, string> = { Golondrinas: golondrinas, Lobatos: lobatos, Guías: guias, Scouts: scouts, Pioneros: pioneros, Caminantes: caminantes }

export const unidades = Object.keys(colores)
export const logoDeUnidad = (unidad: string): string | undefined => logos[unidad]

export function coloresDeUnidad(unidad: string) {
  const [principal, segundo] = colores[unidad] ?? ['#8F8287']
  // Sin segundo color, en oscuro lleva un borde claro para no perderse en el fondo
  return { fondo: principal, borde: segundo ?? `light-dark(${principal}, #F6ECE6)` }
}
