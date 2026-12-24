// Colores de cada unidad según el manual de marca: el principal y, si tiene, el segundo
const colores: Record<string, [string, string?]> = {
  Golondrinas: ['#002277', '#FFCC00'],
  Lobatos: ['#000099', '#FFDE17'],
  Guías: ['#02A9D8', '#FFC600'],
  Scouts: ['#008239'],
  Pioneros: ['#4B3C8F'],
  Caminantes: ['#EA1F1F', '#FFC600'],
}

export function coloresDeUnidad(unidad: string) {
  const [principal, segundo] = colores[unidad] ?? ['#8F8287']
  // Sin segundo color, en oscuro lleva un borde claro para no perderse en el fondo
  return { fondo: principal, borde: segundo ?? `light-dark(${principal}, #F6ECE6)` }
}
