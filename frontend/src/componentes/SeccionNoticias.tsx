import { Link } from '@astryxdesign/core/Link'
import { VStack, HStack } from '@astryxdesign/core/Layout'
import { Heading } from '@astryxdesign/core/Text'
import type { Noticia as Datos } from '../tipos'
import { useCarga } from '../useCarga'
import { Fallo } from './Estados'
import Noticia from './Noticia'

// Las tres más nuevas para Inicio. Si algo falla, solo falla esta sección
export default function SeccionNoticias({ ancha }: { ancha?: boolean }) {
  const { datos, error, reintentar } = useCarga<Datos[]>('/api/noticias')
  const caja = (contenido: React.ReactNode) => (ancha ? <section className="pc-sec">{contenido}</section> : <VStack gap={2}>{contenido}</VStack>)

  if (error) return caja(<Fallo mensaje="No pudimos cargar los avisos." reintentar={reintentar} />)
  if (!datos?.length) return null

  const verTodas = datos.length > 3 && <Link href="/noticias">Ver todos</Link>
  const lista = (
    <div className="avs">
      <ul>
        {datos.slice(0, 3).map((n, i) => (
          <li key={n.id}>
            <Noticia noticia={n} nivel={3} resumida destacada={i === 0} />
          </li>
        ))}
      </ul>
    </div>
  )

  return caja(
    <>
      {ancha ? (
        <div className="pc-cab">
          <h2>Avisos</h2>
          {verTodas}
        </div>
      ) : (
        <HStack justify="between" align="center">
          <Heading level={2}>Avisos</Heading>
          {verTodas}
        </HStack>
      )}
      {lista}
    </>,
  )
}
