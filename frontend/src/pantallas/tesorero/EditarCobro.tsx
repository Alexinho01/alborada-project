import { useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import type { ISODateString } from '@astryxdesign/core/Calendar'
import { DateInput } from '@astryxdesign/core/DateInput'
import { Selector } from '@astryxdesign/core/Selector'
import { TextInput } from '@astryxdesign/core/TextInput'
import { api, type ErrorApi } from '../../api'
import { Cargando, Fallo } from '../../componentes/Estados'
import Tope from '../../componentes/Tope'
import { hoyEnChile, monto } from '../../formato'
import { coincide } from '../../palabras'
import { pedirCobros } from '../../pedirCobros'
import type { Cobro, Planilla } from '../../planilla'
import { useCarga } from '../../useCarga'
import { leerMonto } from './leerMonto'

interface Unidad {
  id: number
  nombre: string
}

function Forma({ cobro, unidades, planilla }: { cobro?: Cobro; unidades: Unidad[]; planilla: Planilla }) {
  const irA = useNavigate()
  const hoy = hoyEnChile()
  const [motivo, setMotivo] = useState(cobro?.motivo ?? '')
  const [valor, setValor] = useState(cobro ? String(cobro.monto) : '')
  const [vence, setVence] = useState(cobro?.vence ?? '')
  const [destino, setDestino] = useState(cobro ? (cobro.unidad ? String(unidades.find((u) => u.nombre === cobro.unidad)?.id) : 'grupo') : '')
  const [palabras, setPalabras] = useState('')
  const [revisado, setRevisado] = useState(false)
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)
  const enCurso = useRef(false)

  const cuanto = leerMonto(valor)
  const todo = destino === 'grupo'
  const unidad = unidades.find((u) => String(u.id) === destino)?.nombre
  const personas = planilla.personas.filter((p) => p.tipo === 'BENEFICIARIO' && p.activo && (todo || p.unidad === unidad)).length

  const problema = {
    motivo: !motivo.trim() ? 'Escribe el motivo.' : motivo.trim().length > 200 ? 'El motivo puede tener hasta 200 letras.' : '',
    monto: !cuanto || cuanto > 99999999 ? 'Escribe un monto válido, sin decimales.' : '',
    // Al corregir, un plazo ya pasado se puede conservar
    vence: !vence || (vence < hoy && vence !== cobro?.vence) ? 'Elige un plazo desde hoy en adelante.' : '',
    destino: !destino ? 'Elige a quién se le cobra.' : '',
    palabras: todo && cuanto && !coincide(palabras, cuanto) ? `El monto en palabras no coincide con ${monto(cuanto)}.` : '',
  }
  const estado = (campo: keyof typeof problema) => (revisado && problema[campo] ? { type: 'error' as const, message: problema[campo] } : undefined)

  async function guardar(evento: React.FormEvent) {
    evento.preventDefault()
    setRevisado(true)
    setError('')
    if (Object.values(problema).some(Boolean) || enCurso.current) return
    enCurso.current = true
    setEnviando(true)
    try {
      const datos = { motivo: motivo.trim(), monto: cuanto, vence }
      if (cobro) await api('PUT', `/api/cobros/${cobro.id}`, datos)
      else await api('POST', '/api/cobros', { ...datos, todoElGrupo: todo, unidadId: todo ? null : Number(destino) })
      irA('/cobros', { state: { aviso: cobro ? 'Cobro corregido.' : 'Cobro creado.' } })
    } catch (e) {
      setError((e as ErrorApi).message)
      enCurso.current = false
      setEnviando(false)
    }
  }

  return (
    <form className="caja forma" onSubmit={guardar} noValidate>
      {!!cobro?.pagadas && <p className="ancho">Este cobro ya tiene pagos: puedes cambiar el motivo y el plazo. Para cambiar el monto, primero anula esos pagos.</p>}
      <div className="ancho">
        <TextInput label="Motivo" value={motivo} onChange={setMotivo} status={estado('motivo')} />
      </div>
      <TextInput label="Monto por persona" value={valor} onChange={setValor} inputMode="numeric" status={estado('monto')} />
      <DateInput label="Plazo" value={(vence || undefined) as ISODateString | undefined} min={hoy as ISODateString} onChange={(v) => setVence(v ?? '')} status={estado('vence')} />
      <div className="ancho">
        <Selector
          label="Para quién"
          placeholder="Elige a quién se le cobra"
          options={[{ value: 'grupo', label: 'Todo el grupo' }, ...unidades.map((u) => ({ value: String(u.id), label: u.nombre }))]}
          value={destino || undefined}
          onChange={(v) => setDestino(v ?? '')}
          isDisabled={!!cobro}
          status={estado('destino')}
        />
      </div>
      {todo && (
        <div className="ancho">
          <TextInput label="Escribe el monto en palabras" description="Se pide porque el cobro llega a todo el grupo." value={palabras} onChange={setPalabras} status={estado('palabras')} />
        </div>
      )}
      <p className="ancho s" role="status">
        {!cobro && destino && cuanto ? `Se cobrará ${monto(cuanto)} a ${personas} personas: ${monto(cuanto * personas)} en total.` : ''}
      </p>
      {error && (
        <div className="ancho" role="alert">
          <Banner status="error" title={error} />
        </div>
      )}
      <div className="ancho acc">
        <Button type="submit" variant="primary" label={cobro ? 'Guardar cambios' : 'Crear cobro'} isLoading={enviando} />
        <Button variant="ghost" label="Cancelar" href="/cobros" />
      </div>
    </form>
  )
}

export default function EditarCobro() {
  const { id } = useParams()
  const unidades = useCarga<Unidad[]>('/api/unidades')
  const planilla = useCarga<Planilla>('/api/planilla')
  const cobros = useCarga(pedirCobros)
  const cobro = cobros.datos?.find((c) => String(c.id) === id && !c.beneficio)
  const error = unidades.error || planilla.error || cobros.error

  return (
    <>
      <Tope titulo={id ? 'Corregir cobro' : 'Nuevo cobro'}>
        <Link className="lk" to="/cobros">
          Volver a Cobros
        </Link>
      </Tope>
      {error ? (
        <Fallo
          mensaje={error}
          reintentar={() => {
            unidades.reintentar()
            planilla.reintentar()
            cobros.reintentar()
          }}
        />
      ) : !unidades.datos || !planilla.datos || !cobros.datos ? (
        <Cargando />
      ) : id && (!cobro || cobro.anulado) ? (
        <p className="caja">No encontramos ese cobro, o ya está anulado.</p>
      ) : (
        <Forma key={id ?? 'nuevo'} cobro={cobro} unidades={unidades.datos} planilla={planilla.datos} />
      )}
    </>
  )
}
