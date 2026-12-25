import { useState } from 'react'
import { useLocation } from 'react-router'
import { AlertDialog } from '@astryxdesign/core/AlertDialog'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { api, type ErrorApi } from '../api'
import FormaEvento from '../componentes/calendario/FormaEvento'
import Mes from '../componentes/calendario/Mes'
import MiUnidad from '../componentes/calendario/MiUnidad'
import { Cargando, Fallo } from '../componentes/Estados'
import Pagina from '../componentes/Pagina'
import { deUnidad } from '../dirigentes'
import type { Evento } from '../eventos'
import { hoyEnChile } from '../formato'
import { unidades as todas } from '../tema/unidades'
import type { Sesion } from '../tipos'
import { useCarga } from '../useCarga'
import '../calendario.css'
import '../dirigentes.css'

interface Props {
  sesion: Sesion
  titulo: string
  // El apoderado ve solo las de sus beneficiarios
  unidades?: string[]
}

function Calendario({ sesion, titulo, unidades = todas }: Props) {
  const hoy = hoyEnChile()
  const apoderado = sesion.rol === 'ROLE_APODERADO'
  const unidad = deUnidad(sesion.rol) ? sesion.unidad : null
  const puedeCrear = !apoderado && (!deUnidad(sesion.rol) || !!sesion.unidad)
  const [vista, setVista] = useState<'unidad' | 'grupo'>(unidad ? 'unidad' : 'grupo')
  const [mes, setMes] = useState(hoy.slice(0, 7))
  const [editando, setEditando] = useState<Evento | 'nuevo'>()
  const [quitando, setQuitando] = useState<Evento>()
  const [enviando, setEnviando] = useState(false)
  const [aviso, setAviso] = useState('')
  const [error, setError] = useState('')
  // Al guardar o quitar se piden de nuevo todas las listas
  const [version, setVersion] = useState(0)

  const corregir = (e: Evento) => {
    setAviso('')
    setError('')
    setEditando(e)
    scrollTo(0, 0)
  }

  async function quitar(e: Evento) {
    setEnviando(true)
    setError('')
    setAviso('')
    try {
      await api('DELETE', `/api/eventos/${e.id}`)
      setAviso('Evento quitado.')
    } catch (err) {
      setError((err as ErrorApi).message)
    }
    // También si falló: puede que otro ya lo haya cambiado
    setVersion((v) => v + 1)
    setEnviando(false)
    setQuitando(undefined)
  }

  function volver(texto?: string, fecha?: string) {
    setEditando(undefined)
    if (!texto) return
    setAviso(texto)
    if (fecha) setMes(fecha.slice(0, 7))
    setVersion((v) => v + 1)
  }

  const de = unidad ? `la unidad ${unidad}` : 'todo el grupo'
  const detalle = apoderado
    ? `${unidades.length ? `Los eventos de ${unidades.join(' y ')} y ` : 'Los eventos '}de todo el grupo`
    : vista === 'unidad'
      ? `Los de ${unidad} y los de todo el grupo`
      : 'Los eventos de todas las unidades. Lo ven todos los dirigentes'

  if (editando) {
    const evento = editando === 'nuevo' ? undefined : editando
    return (
      <Pagina titulo={evento ? 'Corregir evento' : 'Nuevo evento'} detalle={`De ${evento ? (evento.unidad ? `la unidad ${evento.unidad}` : 'todo el grupo') : de}`} suelta ancha accion={<Button variant="ghost" label={`Volver a ${titulo}`} onClick={() => volver()} />}>
        <div className="calen angosta">
          <FormaEvento evento={evento} unidad={unidad} hoy={hoy} volver={volver} />
        </div>
      </Pagina>
    )
  }

  return (
    <Pagina titulo={titulo} detalle={detalle} suelta ancha accion={puedeCrear && <Button variant="primary" label="Nuevo evento" onClick={() => { setAviso(''); setEditando('nuevo') }} />}>
      <div className="calen">
        <div role="status">{aviso && <p className="aviso">{aviso}</p>}</div>
        {error && (
          <div role="alert">
            <Banner status="error" title={error} />
          </div>
        )}
        {unidad && (
          <div className="tabs" role="group" aria-label="Elegir calendario">
            <button type="button" aria-pressed={vista === 'unidad'} onClick={() => setVista('unidad')}>Mi unidad</button>
            <button type="button" aria-pressed={vista === 'grupo'} onClick={() => setVista('grupo')}>Todo el grupo</button>
          </div>
        )}
        <Contenido key={version} {...{ vista, unidad, unidades, mes, hoy, apoderado }} cambiarMes={setMes} acciones={apoderado ? undefined : { corregir, quitar: setQuitando }} />
      </div>
      <AlertDialog
        isOpen={!!quitando}
        onOpenChange={(abierto) => !abierto && setQuitando(undefined)}
        title="¿Quitar este evento?"
        description={`"${quitando?.nombre}" dejará de verse en el calendario.`}
        cancelLabel="Cancelar"
        actionLabel="Quitar evento"
        isActionLoading={enviando}
        onAction={() => quitando && !enviando && quitar(quitando)}
      />
    </Pagina>
  )
}

interface PropsContenido {
  vista: 'unidad' | 'grupo'
  unidad: string | null
  unidades: string[]
  mes: string
  hoy: string
  apoderado: boolean
  cambiarMes: (mes: string) => void
  acciones?: { corregir: (e: Evento) => void; quitar: (e: Evento) => void }
}

function Contenido({ vista, unidad, unidades, mes, hoy, apoderado, cambiarMes, acciones }: PropsContenido) {
  // Sin fechas llegan los que vienen y los que no tienen fecha
  const { datos, error, reintentar } = useCarga<Evento[]>('/api/eventos')
  if (error) return <Fallo mensaje={error} reintentar={reintentar} />
  if (!datos) return <Cargando />
  if (vista === 'unidad' && unidad && acciones) return <MiUnidad unidad={unidad} hoy={hoy} proximos={datos} acciones={acciones} />
  return <Mes key={mes} {...{ mes, hoy, unidades, acciones }} proximos={datos} avisarCoincidencias={!apoderado} cambiar={cambiarMes} />
}

// Volver a tocar el menú lleva al comienzo, aunque se esté en el formulario
export default function Pantalla(props: Props) {
  return <Calendario key={useLocation().key} {...props} />
}
