import { Button } from '@astryxdesign/core/Button'
import { EmptyState } from '@astryxdesign/core/EmptyState'
import { Icon } from '@astryxdesign/core/Icon'
import { HStack } from '@astryxdesign/core/Layout'
import { Cargando, Fallo } from '../componentes/Estados'
import ListaDeudas from '../componentes/ListaDeudas'
import { useApoderado } from '../componentes/MarcoApoderado'
import Pagina from '../componentes/Pagina'
import type { Deuda } from '../tipos'
import { useCarga } from '../useCarga'
import { useComputador } from '../useComputador'
import CredencialAncha from './CredencialAncha'

function Vista({ datos, error, reintentar, children }: ReturnType<typeof useCarga<Deuda[]>> & { children?: React.ReactNode }) {
  return (
    <Pagina titulo="Mi credencial">
      {children}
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

export default function MiCredencial() {
  const carga = useCarga<Deuda[]>('/api/mis-deudas')
  return <Vista {...carga} datos={carga.datos?.filter((d) => d.tipo === 'REGISTRO')} />
}

export function MiCredencialApoderado() {
  const { credencial } = useApoderado()
  if (useComputador()) return <CredencialAncha {...credencial} />
  return (
    <Vista {...credencial}>
      <HStack>
        <Button variant="ghost" label="Volver a Mi perfil" icon={<Icon icon="chevronLeft" />} href="/perfil" />
      </HStack>
    </Vista>
  )
}
