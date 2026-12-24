import { Card } from '@astryxdesign/core/Card'
import { Center } from '@astryxdesign/core/Center'
import { VStack } from '@astryxdesign/core/Layout'
import { Heading, Text } from '@astryxdesign/core/Text'
import { useTitulo } from '../useTitulo'

// Marco de las pantallas que se ven sin haber entrado
export default function SinSesion({ titulo, children }: { titulo: string; children: React.ReactNode }) {
  useTitulo(titulo)
  return (
    <Center role="main" axis="horizontal" padding={4}>
      <VStack gap={4} width="100%" maxWidth={400} paddingBlock={6}>
        <Text type="large" weight="bold" justify="center" display="block">
          Alborada
        </Text>
        <Card padding={5}>
          <VStack gap={4}>
            <Heading level={1}>{titulo}</Heading>
            {children}
          </VStack>
        </Card>
      </VStack>
    </Center>
  )
}
