import { api } from './api'
import type { Cobro } from './planilla'

// Son pocos al año: se traen todas las páginas de 50
export async function pedirCobros() {
  const lista: Cobro[] = []
  for (let pagina = 0; ; pagina++) {
    const nuevos = await api<Cobro[]>('GET', `/api/cobros?pagina=${pagina}`)
    lista.push(...nuevos)
    if (nuevos.length < 50) return lista
  }
}
