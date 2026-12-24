import { useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import type { ISODateString } from '@astryxdesign/core/Calendar'
import { DateInput } from '@astryxdesign/core/DateInput'
import { Selector } from '@astryxdesign/core/Selector'
import { TextInput } from '@astryxdesign/core/TextInput'
import { api, type ErrorApi } from '../../api'
import type { Beneficio } from '../../beneficios'
import { Cargando, Fallo } from '../../componentes/Estados'
import Tope from '../../componentes/Tope'
import { hoyEnChile, monto } from '../../formato'
import { coincide } from '../../palabras'
import { pedirBeneficios } from '../../pedirCobros'
import type { Planilla } from '../../planilla'
import { useCarga } from '../../useCarga'
import { leerMonto } from './leerMonto'

interface Unidad {
  id: number
  nombre: string
}

const MAXIMO = 99999999

// Sin beneficio es uno nuevo; al corregir solo cambian el nombre y el plazo
function Forma({ beneficio, unidades = [], planilla }: { beneficio?: Beneficio; unidades?: Unidad[]; planilla?: Planilla }) {
  const irA = useNavigate()
  const hoy = hoyEnChile()
  const [nombre, setNombre] = useState(beneficio?.nombre ?? '')
  const [valor, setValor] = useState('')
  const [obligatorias, setObligatorias] = useState('2')
  const [vence, setVence] = useState(beneficio?.vence ?? '')
  const [destino, setDestino] = useState('')
  const [palabras, setPalabras] = useState('')
  const [revisado, setRevisado] = useState(false)
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)
  const enCurso = useRef(false)

  const cuanto = leerMonto(valor)
  // Vacío no es cero
  const cuantas = /^\s*\d+\s*$/.test(obligatorias) && Number(obligatorias) <= 100 ? Number(obligatorias) : undefined
  const cadaUno = cuanto && cuantas ? cuanto * cuantas : 0
  const todo = destino === 'grupo'
  const unidad = unidades.find((u) => String(u.id) === destino)?.nombre
  const personas = planilla?.personas.filter((p) => p.tipo === 'BENEFICIARIO' && p.activo && (todo || p.unidad === unidad)).length ?? 0
  const pidePalabras = todo && cadaUno > 0

  const problema = {
    nombre: !nombre.trim() ? 'Escribe el nombre.' : nombre.trim().length > 200 ? 'El nombre puede tener hasta 200 letras.' : '',
    // Al corregir, un plazo ya pasado se puede conservar
    vence: !vence || (vence < hoy && vence !== beneficio?.vence) ? 'Elige un plazo desde hoy.' : '',
    valor: beneficio || (cuanto && cuanto <= MAXIMO && cadaUno <= MAXIMO) ? '' : 'Escribe el valor, sin decimales.',
    obligatorias: beneficio || cuantas !== undefined ? '' : 'Escribe un número de 0 a 100. Puede ser 0.',
    destino: beneficio || destino ? '' : 'Elige para quién es.',
    palabras: pidePalabras && !coincide(palabras, cadaUno) ? `No coincide con ${monto(cadaUno)}.` : '',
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
      const comun = { nombre: nombre.trim(), vence }
      if (beneficio) await api('PUT', `/api/beneficios/${beneficio.id}`, comun)
      else await api('POST', '/api/beneficios', { ...comun, valorVenta: cuanto, obligatorias: cuantas, todoElGrupo: todo, unidadId: todo ? null : Number(destino) })
      irA('/beneficios', { state: { aviso: beneficio ? 'Beneficio corregido.' : 'Beneficio creado.' } })
    } catch (e) {
      setError((e as ErrorApi).message)
      enCurso.current = false
      setEnviando(false)
    }
  }

  const plazo = <DateInput label="Plazo" value={(vence || undefined) as ISODateString | undefined} min={hoy as ISODateString} onChange={(v) => setVence(v ?? '')} status={estado('vence')} />

  return (
    <form className="caja forma" onSubmit={guardar} noValidate>
      <div className="ancho">
        <TextInput label="Nombre" value={nombre} onChange={setNombre} status={estado('nombre')} />
      </div>
      {beneficio ? (
        plazo
      ) : (
        <>
          <TextInput label="Valor de cada venta" value={valor} onChange={setValor} inputMode="numeric" status={estado('valor')} />
          {/* La ayuda va debajo para que las dos casillas queden a la misma altura */}
          <div>
            <TextInput label="Cuántas son obligatorias" value={obligatorias} onChange={setObligatorias} inputMode="numeric" status={estado('obligatorias')} />
            <p className="s">Con 0, todo lo que vendan va a su saldo.</p>
          </div>
          {plazo}
          <Selector
            label="Para quién"
            placeholder="Elige para quién es"
            options={[{ value: 'grupo', label: 'Todo el grupo' }, ...unidades.map((u) => ({ value: String(u.id), label: u.nombre }))]}
            value={destino || undefined}
            onChange={(v) => setDestino(v ?? '')}
            status={estado('destino')}
          />
          <p className="ancho res" role="status">
            {!destino || !cuanto || cuantas === undefined ? (
              'Aquí verás cuánto debe cada uno.'
            ) : cadaUno ? (
              <>
                Cada uno debe <b>{monto(cadaUno)}</b>, aunque no venda. Son {personas} personas: <b>{monto(cadaUno * personas)}</b> para el grupo. Lo que vendan de más queda en su saldo.
              </>
            ) : (
              `Nadie queda debiendo. Todo lo que venda cada uno va a su saldo: ${monto(cuanto)} por venta. El grupo no recibe dinero.`
            )}
          </p>
          {pidePalabras && (
            <div className="ancho">
              <TextInput label="Escribe en palabras lo que debe cada uno" description="Se pide porque el cobro llega a todo el grupo." value={palabras} onChange={setPalabras} status={estado('palabras')} />
            </div>
          )}
        </>
      )}
      {error && (
        <div className="ancho" role="alert">
          <Banner status="error" title={error} />
        </div>
      )}
      <div className="ancho acc">
        <Button type="submit" variant="primary" label={beneficio ? 'Guardar cambios' : 'Crear beneficio'} isLoading={enviando} />
        <Button variant="ghost" label="Cancelar" href="/beneficios" />
      </div>
    </form>
  )
}

function Nuevo() {
  const unidades = useCarga<Unidad[]>('/api/unidades')
  const planilla = useCarga<Planilla>('/api/planilla')
  const error = unidades.error || planilla.error
  const reintentar = () => {
    unidades.reintentar()
    planilla.reintentar()
  }
  if (error) return <Fallo mensaje={error} reintentar={reintentar} />
  if (!unidades.datos || !planilla.datos) return <Cargando />
  return <Forma unidades={unidades.datos} planilla={planilla.datos} />
}

function Corregir({ id }: { id: string }) {
  const { datos, error, reintentar } = useCarga(pedirBeneficios)
  if (error) return <Fallo mensaje={error} reintentar={reintentar} />
  if (!datos) return <Cargando />
  const beneficio = datos.find((b) => String(b.id) === id)
  if (!beneficio || beneficio.anulado) return <p className="caja">No encontramos ese beneficio, o ya está anulado.</p>
  return <Forma key={id} beneficio={beneficio} />
}

export default function EditarBeneficio() {
  const { id } = useParams()
  return (
    <>
      <Tope titulo={id ? 'Corregir beneficio' : 'Nuevo beneficio'}>
        <Link className="lk" to="/beneficios">
          Volver a Beneficios
        </Link>
      </Tope>
      {id ? <Corregir id={id} /> : <Nuevo />}
    </>
  )
}
