import { EmptyState } from '@astryxdesign/core/EmptyState'
import type { ConDeudas } from '../resumen'
import { Cargando, Fallo } from './Estados'
import { useApoderado } from './MarcoApoderado'

// Cargando, error y vacío de las vistas que dependen de los beneficiarios
interface Props {
  // Pone alrededor de la carga, el error o el vacío lo que la vista necesite
  envolver?: (estado: React.ReactNode) => React.ReactNode
  // conPropio suma lo que debe quien mira: va en todo total y aviso de deuda
  children: (vistas: ConDeudas[], todas: ConDeudas[], conPropio: (lista: ConDeudas[]) => ConDeudas[]) => React.ReactNode
}

export default function ConPersonas({ envolver = (estado) => estado, children }: Props) {
  const { personas, vistas, mias, conPropio } = useApoderado()
  if (personas.error) return envolver(<Fallo mensaje={personas.error} reintentar={personas.reintentar} />)
  // Sin lo propio el total engaña
  if (mias.error) return envolver(<Fallo mensaje={mias.error} reintentar={mias.reintentar} />)
  if (!personas.datos || !mias.datos) return envolver(<Cargando />)
  if (personas.datos.length === 0) {
    return envolver(<EmptyState title="No tienes beneficiarios a tu cargo" description="Si falta alguien, avisa a un dirigente de su unidad." headingLevel={2} />)
  }
  return children(vistas, personas.datos, conPropio)
}
