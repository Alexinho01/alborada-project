import { Layout, LayoutContent, VStack } from '@astryxdesign/core/Layout'
import { Heading } from '@astryxdesign/core/Text'
import { VisuallyHidden } from '@astryxdesign/core/VisuallyHidden'
import { useTitulo } from '../useTitulo'

interface Props {
  titulo: string
  pestana?: string
  sinTitulo?: boolean
  children: React.ReactNode
}

export default function Pagina({ titulo, pestana = titulo, sinTitulo, children }: Props) {
  useTitulo(pestana)
  return (
    <Layout height="auto" contentWidth={640}>
      <LayoutContent>
        <VStack gap={4}>
          {sinTitulo ? (
            <VisuallyHidden as="h1">{titulo}</VisuallyHidden>
          ) : (
            <Heading level={1} color="accent">{titulo}</Heading>
          )}
          {children}
        </VStack>
      </LayoutContent>
    </Layout>
  )
}
