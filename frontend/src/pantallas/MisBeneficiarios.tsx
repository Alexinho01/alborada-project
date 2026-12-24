import { useState } from 'react'
import { Badge } from '@astryxdesign/core/Badge'
import { Card } from '@astryxdesign/core/Card'
import { Collapsible } from '@astryxdesign/core/Collapsible'
import { EmptyState } from '@astryxdesign/core/EmptyState'
import { HStack, VStack } from '@astryxdesign/core/Layout'
import { Text } from '@astryxdesign/core/Text'
import { Cargando, Fallo } from '../componentes/Estados'
import ListaDeudas from '../componentes/ListaDeudas'
import Pagina from '../componentes/Pagina'
import Unidad from '../componentes/Unidad'
import { monto } from '../formato'
import type { Beneficiario, Deuda } from '../tipos'
import { useCarga } from '../useCarga'

function Deudas({ id }: { id: number }) {
  const { datos, error, reintentar } = useCarga<Deuda[]>(`/api/beneficiarios/${id}/deudas`)
  if (error) return <Fallo mensaje={error} reintentar={reintentar} />
  if (!datos) return <Cargando />
  if (datos.length === 0) return <Text display="block">Todavía no tiene cobros.</Text>
  return <ListaDeudas deudas={datos} />
}

function Tarjeta({ b }: { b: Beneficiario }) {
  const [abierta, setAbierta] = useState(false)
  return (
    <Card>
      <Collapsible
        isOpen={abierta}
        onOpenChange={setAbierta}
        trigger={
          <VStack gap={1} hAlign="start">
            <Text as="h2" type="large" weight="bold">
              {b.nombre}
            </Text>
            <Unidad nombre={b.unidad} nota={b.activo ? '' : ' (inactivo)'} />
            <HStack gap={2} wrap="wrap" align="center">
              <Badge variant={b.credencialPagada ? 'success' : 'warning'} label={b.credencialPagada ? 'Credencial pagada' : 'Credencial no pagada'} />
              {b.deudaPendiente !== null && (
                <Text weight="semibold">{b.deudaPendiente > 0 ? `Debe ${monto(b.deudaPendiente)}` : 'Sin deudas'}</Text>
              )}
            </HStack>
          </VStack>
        }
      >
        {abierta && <Deudas id={b.id} />}
      </Collapsible>
    </Card>
  )
}

export default function MisBeneficiarios() {
  const { datos, error, reintentar } = useCarga<Beneficiario[]>('/api/beneficiarios')
  return (
    <Pagina titulo="Mis beneficiarios">
      {error ? (
        <Fallo mensaje={error} reintentar={reintentar} />
      ) : !datos ? (
        <Cargando />
      ) : datos.length === 0 ? (
        <EmptyState title="No tienes beneficiarios a tu cargo" description="Si falta alguien, avisa a un dirigente de su unidad." headingLevel={2} />
      ) : (
        datos.map((b) => <Tarjeta key={b.id} b={b} />)
      )}
    </Pagina>
  )
}
