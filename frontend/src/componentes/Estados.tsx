import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { VStack } from '@astryxdesign/core/Layout'
import { Skeleton } from '@astryxdesign/core/Skeleton'
import { VisuallyHidden } from '@astryxdesign/core/VisuallyHidden'

export function Cargando() {
  return (
    <VStack gap={3}>
      <div role="status">
        <VisuallyHidden>Cargando</VisuallyHidden>
      </div>
      {[0, 1, 2].map((i) => (
        <Skeleton key={i} index={i} height="var(--spacing-12)" />
      ))}
    </VStack>
  )
}

export function Fallo({ mensaje, reintentar }: { mensaje: string; reintentar: () => void }) {
  return (
    <Banner
      status="error"
      title={mensaje}
      endContent={<Button label="Reintentar" onClick={reintentar} />}
    />
  )
}
