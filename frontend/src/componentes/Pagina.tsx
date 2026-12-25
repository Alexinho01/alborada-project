import { createContext, useContext } from 'react'
import { Layout, HStack, LayoutContent, VStack } from '@astryxdesign/core/Layout'
import { Heading } from '@astryxdesign/core/Text'
import { VisuallyHidden } from '@astryxdesign/core/VisuallyHidden'
import { useComputador } from '../useComputador'
import { useTitulo } from '../useTitulo'
import Franja from './Franja'
import Tope from './Tope'

// Lo pone MarcoLateral
export const EnLateral = createContext(false)

interface Props {
  titulo: string
  pestana?: string
  sinTitulo?: boolean
  // Botón principal de la página
  accion?: React.ReactNode
  // En computador, usar todo el ancho
  ancha?: boolean
  // El contenido trae sus propias cajas
  suelta?: boolean
  children: React.ReactNode
}

export default function Pagina({ titulo, pestana = titulo, sinTitulo, accion, ancha, suelta, children }: Props) {
  useTitulo(pestana)
  const lateral = useContext(EnLateral)
  const pc = useComputador()
  if (lateral) {
    return (
      <>
        <Tope titulo={titulo} pestana={pestana}>
          {accion}
        </Tope>
        {suelta ? children : <div className={ancha ? 'caja' : 'caja angosta'}>{children}</div>}
      </>
    )
  }
  if (pc) {
    return (
      <>
        <Franja titulo={titulo} pestana={pestana}>
          {accion}
        </Franja>
        <div className={ancha ? 'pc-sec' : 'pc-sec pc-angosto'}>{children}</div>
      </>
    )
  }
  return (
    <Layout height="auto" contentWidth={640}>
      <LayoutContent>
        <VStack gap={4}>
          {sinTitulo ? (
            <VisuallyHidden as="h1">{titulo}</VisuallyHidden>
          ) : (
            <Heading level={1} color="accent">{titulo}</Heading>
          )}
          {accion && <HStack>{accion}</HStack>}
          {children}
        </VStack>
      </LayoutContent>
    </Layout>
  )
}
