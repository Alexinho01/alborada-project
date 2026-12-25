import { useEffect, useState } from 'react'
import { useLocation, useNavigate } from 'react-router'
import { AlertDialog } from '@astryxdesign/core/AlertDialog'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { HStack, VStack } from '@astryxdesign/core/Layout'
import { useAnnounce } from '@astryxdesign/core/hooks'
import { Text } from '@astryxdesign/core/Text'
import { api, ErrorApi } from '../api'
import { Cargando, Fallo } from '../componentes/Estados'
import Noticia from '../componentes/Noticia'
import Pagina from '../componentes/Pagina'
import type { Noticia as Datos, Sesion } from '../tipos'
import { useCarga } from '../useCarga'

const POR_PAGINA = 20

export default function Noticias({ sesion }: { sesion: Sesion }) {
  const irA = useNavigate()
  const { pathname, state } = useLocation()
  const primera = useCarga<Datos[]>('/api/noticias')
  const [lista, setLista] = useState<Datos[]>()
  const [hayMas, setHayMas] = useState(false)
  const [buscando, setBuscando] = useState(false)
  const [quitando, setQuitando] = useState<Datos>()
  const [enviando, setEnviando] = useState(false)
  const [aviso, setAviso] = useState<string>(state?.aviso ?? '')
  const [error, setError] = useState('')

  const publica = sesion.rol !== 'ROLE_APODERADO' && !(sesion.rol.endsWith('_UNIDAD') && !sesion.unidad)

  useEffect(() => {
    setLista(primera.datos)
    setHayMas(primera.datos?.length === POR_PAGINA)
  }, [primera.datos])

  // Banner no anuncia solo lo que aparece después de cargar
  const anunciar = useAnnounce()
  useEffect(() => {
    if (error || aviso) anunciar(error || aviso)
  }, [error, aviso, anunciar])

  // El mensaje de publicado no debe volver a salir al recargar
  useEffect(() => {
    if (state?.aviso) irA(pathname, { replace: true })
  }, [state, pathname, irA])

  async function verMas(vistas: Datos[]) {
    setError('')
    setBuscando(true)
    try {
      // Si se publicó o quitó algo entremedio, las páginas se corren: se parte una antes y se descartan las repetidas
      let pagina = Math.max(0, Math.floor((vistas.length - 1) / POR_PAGINA))
      let llegaron: Datos[]
      let nuevas: Datos[]
      do {
        llegaron = await api<Datos[]>('GET', `/api/noticias?pagina=${pagina++}`)
        nuevas = llegaron.filter((n) => !vistas.some((v) => v.id === n.id))
      } while (!nuevas.length && llegaron.length === POR_PAGINA)
      setLista([...vistas, ...nuevas].sort((a, b) => b.fecha.localeCompare(a.fecha) || b.id - a.id))
      setHayMas(llegaron.length === POR_PAGINA)
    } catch (e) {
      setError((e as ErrorApi).message)
    }
    setBuscando(false)
  }

  async function quitar(noticia: Datos) {
    setEnviando(true)
    setError('')
    setAviso('')
    try {
      await api('DELETE', `/api/noticias/${noticia.id}`)
      setLista((l) => l?.filter((n) => n.id !== noticia.id))
      setAviso('Aviso quitado.')
    } catch (e) {
      setError((e as ErrorApi).message)
    }
    setEnviando(false)
    setQuitando(undefined)
  }

  const publicar = (texto: string) => <Button variant="primary" label={texto} onClick={() => irA('/noticias/nueva')} />

  return (
    <Pagina titulo="Avisos" ancha suelta accion={publica && !!lista?.length && publicar('Publicar aviso')}>
      <VStack gap={4}>
      {aviso && <Banner status="success" title={aviso} />}
      {error && <Banner status="error" title={error} />}
      {primera.error ? (
        <Fallo mensaje={primera.error} reintentar={primera.reintentar} />
      ) : !lista ? (
        <Cargando />
      ) : lista.length === 0 ? (
        <>
          <Text display="block">Todavía no hay avisos.</Text>
          {publica && <HStack>{publicar('Publicar el primer aviso')}</HStack>}
        </>
      ) : (
        <div className="avs">
        <ul>
          {lista.map((n, i) => (
            <li key={n.id}>
              <Noticia noticia={n} destacada={i === 0}>
                {(n.puedeCorregir || n.puedeQuitar) && (
                  <div className="noticia-acciones">
                    {n.puedeCorregir && (
                      <Button label={`Corregir: ${n.titulo}`} onClick={() => irA(`/noticias/${n.id}/corregir`, { state: { noticia: n } })}>
                        Corregir
                      </Button>
                    )}
                    {n.puedeQuitar && (
                      <Button variant="ghost" label={`Quitar: ${n.titulo}`} onClick={() => setQuitando(n)}>
                        Quitar
                      </Button>
                    )}
                  </div>
                )}
              </Noticia>
            </li>
          ))}
        </ul>
        </div>
      )}
      {hayMas && lista && (
        <HStack>
          <Button label="Ver más" isLoading={buscando} onClick={() => verMas(lista)} />
        </HStack>
      )}
      </VStack>
      <AlertDialog
        isOpen={!!quitando}
        onOpenChange={(abierto) => !abierto && setQuitando(undefined)}
        title="¿Quitar este aviso?"
        description={`"${quitando?.titulo}" dejará de verse para todos.`}
        cancelLabel="Cancelar"
        actionLabel="Quitar aviso"
        isActionLoading={enviando}
        onAction={() => quitando && !enviando && quitar(quitando)}
      />
    </Pagina>
  )
}
