import { EmptyState } from '@astryxdesign/core/EmptyState'
import { Cargando, Fallo } from '../componentes/Estados'
import ListaDeudas from '../componentes/ListaDeudas'
import Pagina from '../componentes/Pagina'
import type { Deuda } from '../tipos'
import { useCarga } from '../useCarga'

export default function MiCredencial() {
  const { datos, error, reintentar } = useCarga<Deuda[]>('/api/mis-deudas')
  return (
    <Pagina titulo="Mi credencial">
      {error ? (
        <Fallo mensaje={error} reintentar={reintentar} />
      ) : !datos ? (
        <Cargando />
      ) : datos.length === 0 ? (
        <EmptyState title="No tienes una credencial por pagar" headingLevel={2} />
      ) : (
        <ListaDeudas deudas={datos} />
      )}
    </Pagina>
  )
}
