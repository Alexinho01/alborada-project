import { Card } from '@astryxdesign/core/Card'
import { Center } from '@astryxdesign/core/Center'
import { VStack } from '@astryxdesign/core/Layout'
import { Heading } from '@astryxdesign/core/Text'
import insignia from '../tema/insignia.png'
import { useTitulo } from '../useTitulo'

// Marco de las pantallas que se ven sin haber entrado
export default function SinSesion({ titulo, children }: { titulo: string; children: React.ReactNode }) {
  useTitulo(titulo)
  return (
    <Center role="main" axis="horizontal" padding={4} style={{ minHeight: '100dvh', alignContent: 'start', backgroundColor: 'var(--color-background-body)' }}>
      <VStack gap={4} width="100%" maxWidth={400} paddingBlock={6}>
        <Center axis="horizontal">
          <img src={insignia} alt="Grupo Guías y Scouts Alborada" width={160} height={133} />
        </Center>
        <Card padding={5}>
          <VStack gap={4}>
            <Heading level={1} color="accent">{titulo}</Heading>
            {children}
          </VStack>
        </Card>
      </VStack>
    </Center>
  )
}
