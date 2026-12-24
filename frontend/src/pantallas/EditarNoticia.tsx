import { useEffect, useRef, useState } from 'react'
import { useBlocker, useLocation, useNavigate, useParams } from 'react-router'
import { AlertDialog } from '@astryxdesign/core/AlertDialog'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { HStack, VStack } from '@astryxdesign/core/Layout'
import { useAnnounce } from '@astryxdesign/core/hooks'
import { Selector } from '@astryxdesign/core/Selector'
import { Text } from '@astryxdesign/core/Text'
import { TextArea } from '@astryxdesign/core/TextArea'
import { TextInput } from '@astryxdesign/core/TextInput'
import { api, ErrorApi } from '../api'
import { borrador } from '../borrador'
import { Cargando, Fallo } from '../componentes/Estados'
import Noticia from '../componentes/Noticia'
import Pagina from '../componentes/Pagina'
import type { Noticia as Datos, Sesion } from '../tipos'
import { useCarga } from '../useCarga'

interface Unidad {
  id: number
  nombre: string
}

const hoyEnChile = () => new Intl.DateTimeFormat('en-CA', { timeZone: 'America/Santiago' }).format(new Date())

// No hay cómo pedir una sola noticia: se busca de página en página
async function buscar(id: number) {
  for (let pagina = 0; ; pagina++) {
    const lista = await api<Datos[]>('GET', `/api/noticias?pagina=${pagina}`)
    const noticia = lista.find((n) => n.id === id)
    if (noticia || lista.length < 20) return noticia
  }
}

export default function EditarNoticia({ sesion }: { sesion: Sesion }) {
  const { id } = useParams()
  const { state } = useLocation()
  const [original, setOriginal] = useState<Datos | undefined>(state?.noticia)
  const [error, setError] = useState('')
  const [intento, setIntento] = useState(0)

  useEffect(() => {
    if (!id || original) return
    setError('')
    buscar(Number(id))
      .then((n) => (n?.puedeCorregir ? setOriginal(n) : setError('No encontramos una noticia tuya para corregir.')))
      .catch((e: ErrorApi) => setError(e.message))
  }, [id, original, intento])

  if (id && !original) {
    return (
      <Pagina titulo="Corregir noticia">
        {error ? <Fallo mensaje={error} reintentar={() => setIntento(intento + 1)} /> : <Cargando />}
      </Pagina>
    )
  }
  if (sesion.rol.endsWith('_UNIDAD') && !sesion.unidad) {
    return (
      <Pagina titulo="Publicar noticia">
        <Text display="block">Tu usuario no tiene una unidad asignada. Pide al administrador que la agregue.</Text>
      </Pagina>
    )
  }
  return <Formulario sesion={sesion} original={original} />
}

function Formulario({ sesion, original }: { sesion: Sesion; original?: Datos }) {
  const irA = useNavigate()
  const clave = `${sesion.id} ${sesion.rol} ${original?.id ?? 'nueva'}`
  const guardado = borrador.actual?.clave === clave ? borrador.actual : null
  const [titulo, setTitulo] = useState(guardado?.titulo ?? original?.titulo ?? '')
  const [texto, setTexto] = useState(guardado?.texto ?? original?.texto ?? '')
  const [destino, setDestino] = useState(guardado?.destino ?? '')
  const [revisado, setRevisado] = useState(false)
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)
  const enCurso = useRef(false)
  const anunciar = useAnnounce()

  const deUnidad = sesion.rol.endsWith('_UNIDAD')
  const eligeDestino = !original && !deUnidad
  const unidades = useCarga<Unidad[]>('/api/unidades')
  const paraUnidad = original ? original.unidad : deUnidad ? sesion.unidad : (unidades.datos?.find((u) => String(u.id) === destino)?.nombre ?? null)
  const elegido = !eligeDestino || destino !== ''
  const aQuien = !elegido ? '' : ` para ${paraUnidad ?? 'todo el grupo'}`

  function cambiar(cambios: { titulo?: string; texto?: string; destino?: string }) {
    const nuevo = { titulo, texto, destino, ...cambios }
    setTitulo(nuevo.titulo)
    setTexto(nuevo.texto)
    setDestino(nuevo.destino)
    const igual = nuevo.titulo === (original?.titulo ?? '') && nuevo.texto === (original?.texto ?? '') && !nuevo.destino
    borrador.actual = igual ? null : { clave, ...nuevo }
  }

  useEffect(() => {
    borrador.abierto = true
    const avisar = (e: BeforeUnloadEvent) => borrador.actual && e.preventDefault()
    addEventListener('beforeunload', avisar)
    return () => {
      borrador.abierto = false
      removeEventListener('beforeunload', avisar)
    }
  }, [])

  // Si la sesión venció se va a Entrar sin preguntar: el borrador queda guardado
  const salida = useBlocker(({ nextLocation }) => !!borrador.actual && nextLocation.pathname !== '/entrar')

  function problema(valor: string, maximo: number, falta: string) {
    const sobra = valor.trim().length - maximo
    if (sobra > 0) return { type: 'error' as const, message: `Te pasaste por ${sobra} letras.` }
    if (revisado && !valor.trim()) return { type: 'error' as const, message: falta }
  }

  async function guardar(evento: React.FormEvent) {
    evento.preventDefault()
    setRevisado(true)
    setError('')
    const malo = !titulo.trim() || titulo.trim().length > 100 || !texto.trim() || texto.trim().length > 2000 || !elegido
    if (malo || enCurso.current) return
    enCurso.current = true
    setEnviando(true)
    try {
      if (original) await api('PUT', `/api/noticias/${original.id}`, { titulo, texto })
      else await api('POST', '/api/noticias', { titulo, texto, unidadId: Number(destino) || null })
      borrador.actual = null
      irA('/noticias', { state: { aviso: original ? 'Cambios guardados.' : 'Noticia publicada.' } })
    } catch (e) {
      setError((e as ErrorApi).message)
      anunciar((e as ErrorApi).message, 'assertive')
      enCurso.current = false
      setEnviando(false)
    }
  }

  return (
    <Pagina titulo={original ? 'Corregir noticia' : 'Publicar noticia'} ancha>
      <div className="editor">
        <form onSubmit={guardar} noValidate>
          <VStack gap={4}>
            {eligeDestino ? (
              <>
                {unidades.error && <Fallo mensaje={unidades.error} reintentar={unidades.reintentar} />}
                <Selector
                  label="Para quién"
                  placeholder="Elige a quién le llega"
                  options={[{ value: 'grupo', label: 'Todo el grupo' }, ...(unidades.datos ?? []).map((u) => ({ value: String(u.id), label: u.nombre }))]}
                  value={destino || undefined}
                  onChange={(v) => cambiar({ destino: v })}
                  status={revisado && !destino ? { type: 'error', message: 'Elige a quién le llega.' } : undefined}
                />
              </>
            ) : (
              <Text display="block" weight="bold">
                {original ? `Para ${original.unidad ?? 'todo el grupo'}. Esto no se puede cambiar.` : `Para tu unidad: ${sesion.unidad}`}
              </Text>
            )}
            <TextInput
              label="Título"
              value={titulo}
              onChange={(v) => cambiar({ titulo: v })}
              description={`${titulo.trim().length} de 100 letras`}
              status={problema(titulo, 100, 'Escribe un título.')}
            />
            <Banner status="warning" title="No escribas nombres de quienes deben dinero ni datos de salud." />
            <TextArea
              label="Texto"
              rows={10}
              value={texto}
              onChange={(v) => cambiar({ texto: v })}
              description={`${texto.trim().length} de 2000 letras`}
              status={problema(texto, 2000, 'Escribe el texto de la noticia.')}
            />
            {error && <Banner status="error" title={error} />}
            <HStack gap={2} wrap="wrap">
              <Button type="submit" variant="primary" label={`${original ? 'Guardar' : 'Publicar'}${aQuien}`} isLoading={enviando} />
              <Button variant="ghost" label="Cancelar" onClick={() => irA('/noticias')} />
            </HStack>
          </VStack>
        </form>
        <section className="editor-previa" aria-label="Vista previa">
          <h2>Vista previa</h2>
          <Noticia
            nivel={3}
            noticia={{
              titulo: titulo.trim() || 'Sin título todavía',
              texto: texto.trim() || 'Aquí va el texto.',
              unidad: paraUnidad,
              autor: original?.autor ?? sesion.nombre,
              fecha: original?.fecha ?? hoyEnChile(),
            }}
          />
        </section>
      </div>
      <AlertDialog
        isOpen={salida.state === 'blocked'}
        onOpenChange={(abierto) => !abierto && salida.reset?.()}
        title="¿Salir sin guardar?"
        description="Lo que escribiste se va a perder."
        cancelLabel="Seguir escribiendo"
        actionLabel="Salir sin guardar"
        onAction={() => {
          borrador.actual = null
          salida.proceed?.()
        }}
      />
    </Pagina>
  )
}
