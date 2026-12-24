import { Layout, LayoutContent, VStack } from '@astryxdesign/core/Layout'
import { Heading } from '@astryxdesign/core/Text'
import { useTitulo } from '../useTitulo'

export default function Pagina({ titulo, children }: { titulo: string; children: React.ReactNode }) {
  useTitulo(titulo)
  return (
    <Layout height="auto" contentWidth={640}>
      <LayoutContent>
        <VStack gap={4}>
          <Heading level={1} color="accent">{titulo}</Heading>
          {children}
        </VStack>
      </LayoutContent>
    </Layout>
  )
}
