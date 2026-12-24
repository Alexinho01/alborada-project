import { EmptyState } from '@astryxdesign/core/EmptyState'
import type { ConDeudas } from '../resumen'
import { Cargando, Fallo } from './Estados'
import { useApoderado } from './MarcoApoderado'

// Cargando, error y vacío de las vistas que dependen de los beneficiarios
interface Props {
  // Pone alrededor de la carga, el error o el vacío lo que la vista necesite
  envolver?: (estado: React.ReactNode) => React.ReactNode
  children: (vistas: ConDeudas[], todas: ConDeudas[]) => React.ReactNode
}

export default function ConPersonas({ envolver = (estado) => estado, children }: Props) {
  const { personas, vistas } = useApoderado()
  if (personas.error) return envolver(<Fallo mensaje={personas.error} reintentar={personas.reintentar} />)
  if (!personas.datos) return envolver(<Cargando />)
  if (personas.datos.length === 0) {
    return envolver(<EmptyState title="No tienes beneficiarios a tu cargo" description="Si falta alguien, avisa a un dirigente de su unidad." headingLevel={2} />)
  }
  return children(vistas, personas.datos)
}
