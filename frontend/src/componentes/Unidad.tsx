import { HStack } from '@astryxdesign/core/Layout'
import { Text } from '@astryxdesign/core/Text'
import LogoUnidad from './LogoUnidad'

export default function Unidad({ nombre, nota = '' }: { nombre: string; nota?: string }) {
  return (
    <HStack align="center">
      <LogoUnidad unidad={nombre} />
      <Text type="supporting">{nombre + nota}</Text>
    </HStack>
  )
}
