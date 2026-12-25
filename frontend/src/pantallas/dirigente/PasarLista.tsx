import { useEffect, useState } from 'react'
import { Link, Navigate, useBlocker, useNavigate, useParams } from 'react-router'
import { AlertDialog } from '@astryxdesign/core/AlertDialog'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { CheckboxInput } from '@astryxdesign/core/CheckboxInput'
import { api, type ErrorApi } from '../../api'
import { borrador } from '../../borrador'
import { ordenar } from '../../componentes/dirigente/orden'
import { Cargando, Fallo } from '../../componentes/Estados'
import Tope from '../../componentes/Tope'
import type { Asistencia, Lista, Marca } from '../../dirigentes'
import { fecha as fechaLarga, hoyEnChile } from '../../formato'
import { useCarga } from '../../useCarga'
import '../../dirigentes.css'

const opciones: [Marca, string][] = [['VINO', 'Vino'], ['FALTO', 'Faltó'], ['JUSTIFICO', 'Justificó']]

function Forma({ fecha, asistencia, lista }: { fecha: string; asistencia: Asistencia; lista: Lista }) {
  const irA = useNavigate()
  const filas = ordenar(asistencia.beneficiarios, lista.beneficiarios)
  const reunion = asistencia.reuniones.find((r) => r.fecha === fecha)
  const [antes] = useState(() => ({
    marcas: Object.fromEntries(filas.flatMap((p) => p.marcas.filter((m) => m.fecha === fecha).map((m) => [p.id, m.marca]))) as Record<number, Marca>,
    sinActividad: reunion?.huboActividad === false,
  }))
  const [marcas, setMarcas] = useState(antes.marcas)
  const [sinActividad, setSinActividad] = useState(antes.sinActividad)
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)

  // Al corregir un día con marcas, quien entró después se puede dejar sin marcar
  const corrige = Object.keys(antes.marcas).length > 0
  const opcional = (id: number) => corrige && !antes.marcas[id]
  const faltan = sinActividad ? 0 : filas.filter((p) => !marcas[p.id] && !opcional(p.id)).length
  const marcados = filas.filter((p) => marcas[p.id]).length
  const cambiada = sinActividad !== antes.sinActividad || filas.some((p) => marcas[p.id] !== antes.marcas[p.id])

  borrador.marcas = cambiada
  const salida = useBlocker(({ currentLocation, nextLocation }) => borrador.marcas && currentLocation.pathname !== nextLocation.pathname && nextLocation.pathname !== '/entrar')

  useEffect(() => {
    const avisar = (e: BeforeUnloadEvent) => borrador.marcas && e.preventDefault()
    addEventListener('beforeunload', avisar)
    return () => {
      removeEventListener('beforeunload', avisar)
      borrador.marcas = false
    }
  }, [])

  async function guardar() {
    if (enviando || faltan) return
    setError('')
    setEnviando(true)
    try {
      await api('PUT', `/api/asistencia/${fecha}`, {
        huboActividad: !sinActividad,
        marcas: sinActividad ? [] : filas.filter((p) => marcas[p.id]).map((p) => ({ beneficiarioId: p.id, marca: marcas[p.id] })),
      })
      borrador.marcas = false
      irA('/asistencia', { state: { aviso: `Lista del ${fechaLarga(fecha)} guardada.` } })
    } catch (e) {
      setError((e as ErrorApi).message)
      setEnviando(false)
    }
  }

  return (
    <section className="caja angosta">
      <CheckboxInput label="Ese sábado no hubo actividad" description="No cuenta para el porcentaje de nadie." value={sinActividad} onChange={setSinActividad} />
      {!sinActividad && (
        <div style={{ width: '100%' }}>
          <div className="cab">
            <span className="s" role="status">{marcados} de {filas.length} marcados</span>
            <button type="button" className="lk" onClick={() => setMarcas((m) => ({ ...Object.fromEntries(filas.filter((p) => !opcional(p.id)).map((p) => [p.id, 'VINO'])), ...m }))}>
              Marcar a todos como Vino
            </button>
          </div>
          {filas.map((p) => (
            <div key={p.id} className="pasa">
              <span>
                <b>{p.nombre}</b>
                {p.patrulla && <span className="s">{p.patrulla.nombre}</span>}
                {opcional(p.id) && <span className="s">Sin marca ese día (entró después): es opcional.</span>}
              </span>
              <div className="tres-b" role="group" aria-label={p.nombre}>
                {opciones.map(([marca, texto]) => (
                  <button
                    key={marca}
                    type="button"
                    className={marca}
                    aria-pressed={marcas[p.id] === marca}
                    onClick={() => setMarcas(({ [p.id]: actual, ...resto }) => (actual === marca && opcional(p.id) ? resto : { ...resto, [p.id]: marca }))}
                  >
                    {texto}
                  </button>
                ))}
              </div>
            </div>
          ))}
        </div>
      )}
      {error && (
        <div role="alert">
          <Banner status="error" title={error} />
        </div>
      )}
      <div className="acc">
        <Button variant="primary" label="Guardar lista" isDisabled={faltan > 0} isLoading={enviando} onClick={guardar} />
        {faltan > 0 && <span className="s">{faltan === 1 ? 'Falta 1.' : `Faltan ${faltan}.`}</span>}
      </div>
      <AlertDialog
        isOpen={salida.state === 'blocked'}
        onOpenChange={(abierto) => !abierto && salida.reset?.()}
        title="¿Salir sin guardar?"
        description="Las marcas que hiciste se van a perder."
        cancelLabel="Seguir marcando"
        actionLabel="Salir sin guardar"
        onAction={() => {
          borrador.marcas = false
          salida.proceed?.()
        }}
      />
    </section>
  )
}

function Cargar({ fecha }: { fecha: string }) {
  const asistencia = useCarga<Asistencia>(`/api/asistencia?desde=${fecha}&hasta=${fecha}`)
  const lista = useCarga<Lista>('/api/lista')
  const error = asistencia.error || lista.error
  if (error) return <Fallo mensaje={error} reintentar={() => { asistencia.reintentar(); lista.reintentar() }} />
  if (!asistencia.datos || !lista.datos) return <Cargando />
  if (!asistencia.datos.beneficiarios.length) return <p>Esta unidad todavía no tiene beneficiarios.</p>
  return <Forma fecha={fecha} asistencia={asistencia.datos} lista={lista.datos} />
}

export default function PasarLista() {
  const { fecha = '' } = useParams()
  if (!/^\d{4}-\d{2}-\d{2}$/.test(fecha) || Number.isNaN(Date.parse(fecha)) || fecha > hoyEnChile()) return <Navigate to="/asistencia" replace />
  const sabado = new Date(fecha).getUTCDay() === 6

  return (
    <>
      <Tope titulo="Pasar lista" detalle={`${sabado ? 'Sábado ' : ''}${fechaLarga(fecha)}`}>
        <Link className="lk" to="/asistencia">Volver a Asistencia</Link>
      </Tope>
      <Cargar key={fecha} fecha={fecha} />
    </>
  )
}
