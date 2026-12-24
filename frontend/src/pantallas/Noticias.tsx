import { useEffect, useState } from 'react'
import { useLocation, useNavigate } from 'react-router'
import { AlertDialog } from '@astryxdesign/core/AlertDialog'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { HStack } from '@astryxdesign/core/Layout'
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

  // El aviso de publicada no debe volver a salir al recargar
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
      setAviso('Noticia quitada.')
    } catch (e) {
      setError((e as ErrorApi).message)
    }
    setEnviando(false)
    setQuitando(undefined)
  }

  const publicar = (texto: string) => <Button variant="primary" label={texto} onClick={() => irA('/noticias/nueva')} />

  return (
    <Pagina titulo="Noticias" accion={publica && !!lista?.length && publicar('Publicar noticia')}>
      {aviso && <Banner status="success" title={aviso} />}
      {error && <Banner status="error" title={error} />}
      {primera.error ? (
        <Fallo mensaje={primera.error} reintentar={primera.reintentar} />
      ) : !lista ? (
        <Cargando />
      ) : lista.length === 0 ? (
        <>
          <Text display="block">Todavía no hay noticias.</Text>
          {publica && <HStack>{publicar('Publicar la primera noticia')}</HStack>}
        </>
      ) : (
        <ul className="noticias-lista">
          {lista.map((n) => (
            <li key={n.id}>
              <Noticia noticia={n}>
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
      )}
      {hayMas && lista && (
        <HStack>
          <Button label="Ver más" isLoading={buscando} onClick={() => verMas(lista)} />
        </HStack>
      )}
      <AlertDialog
        isOpen={!!quitando}
        onOpenChange={(abierto) => !abierto && setQuitando(undefined)}
        title="¿Quitar esta noticia?"
        description={`"${quitando?.titulo}" dejará de verse para todos.`}
        cancelLabel="Cancelar"
        actionLabel="Quitar noticia"
        isActionLoading={enviando}
        onAction={() => quitando && !enviando && quitar(quitando)}
      />
    </Pagina>
  )
}
