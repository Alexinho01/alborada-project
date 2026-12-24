import { EmptyState } from '@astryxdesign/core/EmptyState'
import type { ConDeudas } from '../resumen'
import { Cargando, Fallo } from './Estados'
import { useApoderado } from './MarcoApoderado'

// Cargando, error y vacío de las vistas que dependen de los beneficiarios
export default function ConPersonas({ children }: { children: (vistas: ConDeudas[], todas: ConDeudas[]) => React.ReactNode }) {
  const { personas, vistas } = useApoderado()
  if (personas.error) return <Fallo mensaje={personas.error} reintentar={personas.reintentar} />
  if (!personas.datos) return <Cargando />
  if (personas.datos.length === 0) {
    return <EmptyState title="No tienes beneficiarios a tu cargo" description="Si falta alguien, avisa a un dirigente de su unidad." headingLevel={2} />
  }
  return children(vistas, personas.datos)
}
