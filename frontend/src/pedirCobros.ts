import { api } from './api'
import type { Beneficio } from './beneficios'
import type { Cobro } from './planilla'

// Son pocos al año: se traen todas las páginas de 50
async function pedirTodas<T>(ruta: string) {
  const lista: T[] = []
  for (let pagina = 0; ; pagina++) {
    const nuevos = await api<T[]>('GET', `${ruta}?pagina=${pagina}`)
    lista.push(...nuevos)
    if (nuevos.length < 50) return lista
  }
}

export const pedirCobros = () => pedirTodas<Cobro>('/api/cobros')
export const pedirBeneficios = () => pedirTodas<Beneficio>('/api/beneficios')
