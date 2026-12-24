import { HStack } from '@astryxdesign/core/Layout'
import { Text } from '@astryxdesign/core/Text'
import { coloresDeUnidad } from '../tema/unidades'

export default function Unidad({ nombre, nota = '' }: { nombre: string; nota?: string }) {
  const { fondo, borde } = coloresDeUnidad(nombre)
  return (
    <HStack gap={1.5} align="center">
      <span
        aria-hidden
        style={{
          width: 'var(--spacing-3)',
          height: 'var(--spacing-3)',
          flexShrink: 0,
          borderRadius: 'var(--radius-full)',
          backgroundColor: fondo,
          border: `var(--spacing-0-5) solid ${borde}`,
        }}
      />
      <Text type="supporting">{nombre + nota}</Text>
    </HStack>
  )
}
