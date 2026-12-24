import { Card } from '@astryxdesign/core/Card'
import { Center } from '@astryxdesign/core/Center'
import { VStack } from '@astryxdesign/core/Layout'
import { Heading } from '@astryxdesign/core/Text'
import banderas from '../tema/banderas.jpg'
import insignia from '../tema/insignia.png'
import { useComputador } from '../useComputador'
import { useTitulo } from '../useTitulo'
import '../pc.css'

// Marco de las pantallas que se ven sin haber entrado
export default function SinSesion({ titulo, children }: { titulo: string; children: React.ReactNode }) {
  useTitulo(titulo)
  if (useComputador()) {
    return (
      <main className="pc ent">
        <div className="ent-foto">
          <img src={banderas} width={1080} height={1440} alt="Banderas de las unidades del grupo colgadas en un árbol junto a una laguna" />
        </div>
        <div className="ent-forma">
          <img src={insignia} alt="Grupo Guías y Scouts Alborada" width={190} height={158} />
          <h1>{titulo}</h1>
          {children}
        </div>
      </main>
    )
  }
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
