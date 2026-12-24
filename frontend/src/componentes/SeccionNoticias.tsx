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

  if (error) return caja(<Fallo mensaje="No pudimos cargar las noticias." reintentar={reintentar} />)
  if (!datos?.length) return null

  const verTodas = datos.length > 3 && <Link href="/noticias">Ver todas</Link>
  const lista = (
    <ul className={ancha ? 'noticias-columnas' : 'noticias-lista'}>
      {datos.slice(0, 3).map((n) => (
        <li key={n.id}>
          <Noticia noticia={n} nivel={3} resumida />
        </li>
      ))}
    </ul>
  )

  return caja(
    <>
      {ancha ? (
        <div className="pc-cab">
          <h2>Noticias</h2>
          {verTodas}
        </div>
      ) : (
        <HStack justify="between" align="center">
          <Heading level={2}>Noticias</Heading>
          {verTodas}
        </HStack>
      )}
      {lista}
    </>,
  )
}
