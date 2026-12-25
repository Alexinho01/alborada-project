import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { CheckboxInput } from '@astryxdesign/core/CheckboxInput'
import { Selector } from '@astryxdesign/core/Selector'
import { TextInput } from '@astryxdesign/core/TextInput'
import { api, type ErrorApi } from '../../api'
import type { Saldo } from '../../beneficios'
import { Cargando, Fallo } from '../../componentes/Estados'
import Tope from '../../componentes/Tope'
import { fechaBreve, hoyEnChile, mesSolo, monto } from '../../formato'
import UsarSaldo from '../../componentes/tesorero/UsarSaldo'
import { clave, mediosDirectos, nombreMedio, porPagar, sumar, type MedioDirecto, type Persona, type Planilla } from '../../planilla'
import { concepto, falta as faltaDe, sumaFalta } from '../../resumen'
import type { Deuda } from '../../tipos'
import { sinTildes } from '../../palabras'
import { useCarga } from '../../useCarga'

interface Valor {
  tipo: Deuda['tipo']
  monto: number
  desde: string
}

const detalle = (p: Persona) => p.unidad ?? (p.tipo === 'APODERADO' ? 'Apoderado' : 'Dirigente')

function Elegir({ personas }: { personas: Persona[] }) {
  const [buscado, setBuscado] = useState('')
  const lista = personas.filter((p) => sinTildes(p.nombre).includes(sinTildes(buscado.trim())))
  return (
    <section className="caja">
      <TextInput label="Buscar por nombre" value={buscado} onChange={setBuscado} />
      <ul className="personas">
        {lista.map((p) => {
          const debe = Math.max(porPagar(p.deudas), p.atrasado)
          return (
            <li key={clave(p)}>
              <Link to={`/pagos/registrar?${clave(p)}`}>
                <span>
                  <b>{p.nombre}</b>
                  <span className="s">{detalle(p)}</span>
                </span>
                <span className="s debe">
                  {debe ? `${monto(debe)} por pagar` : 'Al día'}
                  {p.saldo > 0 && <b>{monto(p.saldo)} de saldo</b>}
                </span>
              </Link>
            </li>
          )
        })}
      </ul>
      {!lista.length && <p>No encontramos a nadie con ese nombre.</p>}
    </section>
  )
}

// Los meses que se pueden adelantar: hasta el próximo marzo
function mesesAdelantables(hoy: string) {
  const [anio, mes] = hoy.split('-').map(Number)
  const marzo = mes <= 3 ? anio : anio + 1
  const meses: string[] = []
  for (let a = anio, m = mes + 1; a < marzo || (a === marzo && m <= 3); m++) {
    if (m > 12) {
      a++
      m = 1
    }
    meses.push(`${a}-${String(m).padStart(2, '0')}`)
  }
  return meses
}

interface FormaProps {
  persona: Persona
  // Todas las de la persona, también las pagadas
  deudas: Deuda[]
  valores: Valor[]
  marcada: number
  // El propio y los de sus hermanos, solo los que tienen
  saldos: Omit<Saldo, 'unidad'>[]
  recargar: () => void
}

function Forma({ persona, deudas, valores, marcada, saldos, recargar }: FormaProps) {
  const irA = useNavigate()
  const hoy = hoyEnChile()
  const anio = hoy.slice(0, 4)
  const pendientes = deudas.filter((d) => d.estado === 'PENDIENTE').sort((a, b) => a.vence.localeCompare(b.vence))
  const esCuota = (d: Deuda) => d.tipo === 'CUOTA_MENSUAL'
  // Con una cuota van las anteriores
  const conAnteriores = (d: Deuda) => (esCuota(d) ? pendientes.filter((x) => esCuota(x) && x.mes! <= d.mes!) : [d]).map((x) => x.id)

  const [elegidas, setElegidas] = useState(() => {
    const atrasadas = pendientes.filter((d) => d.atrasada)
    const inicial = atrasadas.length || persona.tipo === 'BENEFICIARIO' ? atrasadas : pendientes
    const pedida = pendientes.find((d) => d.id === marcada)
    return new Set([...inicial.map((d) => d.id), ...(pedida ? conAnteriores(pedida) : [])])
  })
  const [hasta, setHasta] = useState('')
  const [medio, setMedio] = useState<MedioDirecto>()
  // Sin elegir, se propone el propio
  const [elegido, setElegido] = useState<number>()
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)
  const enCurso = useRef(false)

  const vigentes = deudas.filter((d) => esCuota(d) && d.estado !== 'ANULADA')
  const adelantables = persona.beneficiarioId && persona.activo ? mesesAdelantables(hoy).filter((m) => !vigentes.some((d) => d.mes === m && (d.estado === 'PAGADO' || d.estado === 'PERDONADA'))) : []
  const valorDe = (mes: string) =>
    valores.filter((v) => v.tipo === 'CUOTA_MENSUAL' && v.desde.slice(0, 7) <= mes).sort((a, b) => b.desde.localeCompare(a.desde))[0]?.monto ?? 0
  // Las cuotas que todavía no existen y que el servidor creará
  const porCrear = (ultimo: string) => adelantables.filter((m) => m <= ultimo && !vigentes.some((d) => d.mes === m))

  const marcadas = pendientes.filter((d) => elegidas.has(d.id))
  const total = sumaFalta(marcadas) + sumar(porCrear(hasta).map(valorDe))
  const cuantas = marcadas.length + porCrear(hasta).length
  const de = saldos.find((s) => s.beneficiarioId === (elegido ?? persona.beneficiarioId))
  const usado = Math.min(de?.saldo ?? 0, total)
  const falta = total - usado
  const listo = cuantas > 0 && (!falta || !!medio)

  function marcar(d: Deuda, si: boolean) {
    const nuevas = new Set(elegidas)
    if (si) conAnteriores(d).forEach((id) => nuevas.add(id))
    else {
      pendientes.filter((x) => (esCuota(d) ? esCuota(x) && x.mes! >= d.mes! : x.id === d.id)).forEach((x) => nuevas.delete(x.id))
      if (esCuota(d)) setHasta('')
    }
    setElegidas(nuevas)
  }

  function adelantar(mes: string) {
    setHasta(mes)
    if (mes) setElegidas(new Set([...elegidas, ...pendientes.filter(esCuota).map((d) => d.id)]))
  }

  async function guardar() {
    if (enCurso.current || !listo) return
    enCurso.current = true
    setEnviando(true)
    setError('')
    try {
      const pago = await api<{ total: number }>('POST', '/api/pagos', {
        beneficiarioId: persona.beneficiarioId,
        usuarioId: persona.beneficiarioId ? null : persona.usuarioId,
        deudaIds: marcadas.map((d) => d.id),
        adelantarHasta: hasta || null,
        ...(falta > 0 && { medio }),
        ...(usado > 0 && { saldoDe: de!.beneficiarioId, saldoUsado: usado }),
      })
      const resto = pago.total - usado
      const conSaldo = usado > 0 ? `: ${monto(usado)} con saldo${resto > 0 && medio ? ` y ${monto(resto)} en ${nombreMedio[medio].toLowerCase()}` : ''}` : ''
      irA('/pagos', { state: { aviso: `Pago de ${monto(pago.total)} registrado a ${persona.nombre}${conSaldo}.` } })
    } catch (e) {
      setError((e as ErrorApi).message)
      enCurso.current = false
      setEnviando(false)
      // Si las deudas cambiaron mientras tanto, se ven las nuevas
      if ((e as ErrorApi).status === 409) recargar()
    }
  }

  return (
    <div className="pagar">
      <div className="pila">
        <section className="caja quien-paga">
          <span>
            <h2>{persona.nombre}</h2>
            <span className="s">{detalle(persona)}</span>
          </span>
          <Button className="borde" label="Elegir a otra persona" href="/pagos/registrar" />
        </section>
        <section className="caja">
          <h3 id="que-paga">Qué paga</h3>
          {pendientes.length ? (
            <ul className="opciones" aria-labelledby="que-paga">
              {pendientes.map((d) => (
                <li key={d.id}>
                  <CheckboxInput label={concepto(d, anio)} description={`${d.atrasada ? 'Atrasada. ' : ''}Plazo: ${fechaBreve(d.vence, anio)}${d.abonado ? `. Lleva ${monto(d.abonado)} de ${monto(d.monto)}` : ''}`} value={elegidas.has(d.id)} onChange={(si) => marcar(d, si)} />
                  <b>{monto(faltaDe(d))}</b>
                </li>
              ))}
            </ul>
          ) : (
            <p>No tiene nada pendiente.</p>
          )}
          {persona.beneficiarioId && <p className="s">Las cuotas se pagan en orden: al marcar una, se marcan las anteriores.</p>}
          {adelantables.length > 0 && (
            <Selector
              label="Adelantar cuotas"
              options={[
                { value: 'no', label: 'No adelantar' },
                ...adelantables.map((m) => ({ value: m, label: `Hasta ${mesSolo(m)} de ${m.slice(0, 4)}${porCrear(m).length ? ` (${monto(sumar(porCrear(m).map(valorDe)))} más)` : ''}` })),
              ]}
              value={hasta || 'no'}
              onChange={(v) => adelantar(!v || v === 'no' ? '' : v)}
            />
          )}
        </section>
        {persona.beneficiarioId && <UsarSaldo persona={persona.beneficiarioId} saldos={saldos} elegido={de?.beneficiarioId} elegir={setElegido} />}
        {(!total || falta > 0) && (
          <section className="caja">
            <h3 id="como-paga">{usado ? `Cómo paga los ${monto(falta)} que faltan` : 'Cómo paga'}</h3>
            <div className="medio" role="group" aria-labelledby="como-paga">
              {mediosDirectos.map((m) => (
                <button key={m} type="button" aria-pressed={medio === m} onClick={() => setMedio(m)}>
                  {nombreMedio[m]}
                </button>
              ))}
            </div>
          </section>
        )}
      </div>
      <aside className="total">
        <span>Total</span>
        <p className="n">{monto(total)}</p>
        <p role="status">{cuantas ? `${cuantas} ${cuantas > 1 ? 'cobros marcados' : 'cobro marcado'}${medio && falta > 0 ? `, ${usado ? 'el resto ' : ''}en ${nombreMedio[medio].toLowerCase()}` : ''}` : 'Marca lo que paga'}</p>
        {usado > 0 && (
          <dl>
            <div>
              <dt>Con saldo</dt>
              <dd>{monto(usado)}</dd>
            </div>
            <div>
              <dt>{falta ? 'Paga ahora' : 'No paga nada más'}</dt>
              <dd>{falta ? monto(falta) : ''}</dd>
            </div>
            <div>
              <dt>Saldo que queda</dt>
              <dd>{monto(de!.saldo - usado)}</dd>
            </div>
          </dl>
        )}
        {error && (
          <div role="alert">
            <Banner status="error" title={error} />
          </div>
        )}
        <Button variant="primary" label="Registrar pago" isDisabled={!listo} isLoading={enviando} onClick={guardar} />
        {cuantas > 0 && !listo && <span>Falta elegir cómo paga.</span>}
      </aside>
    </div>
  )
}

function DeBeneficiario({ persona, valores, marcada }: { persona: Persona; valores: Valor[]; marcada: number }) {
  const deudas = useCarga<Deuda[]>(`/api/beneficiarios/${persona.beneficiarioId}/deudas`)
  const saldos = useCarga<FormaProps['saldos']>(`/api/saldos/disponibles?beneficiarioId=${persona.beneficiarioId}`)
  const recargar = () => {
    deudas.reintentar()
    saldos.reintentar()
  }
  const error = deudas.error || saldos.error
  if (error) return <Fallo mensaje={error} reintentar={recargar} />
  if (!deudas.datos || !saldos.datos) return <Cargando />
  return <Forma persona={persona} deudas={deudas.datos} valores={valores} marcada={marcada} saldos={saldos.datos} recargar={recargar} />
}

export default function RegistrarPago() {
  const [parametros] = useSearchParams()
  const planilla = useCarga<Planilla>('/api/planilla')
  const valores = useCarga<Valor[]>('/api/valores')
  const beneficiario = Number(parametros.get('beneficiario'))
  const usuario = Number(parametros.get('usuario'))
  const marcada = Number(parametros.get('deuda'))
  const elegida = !!(beneficiario || usuario)
  const persona = planilla.datos?.personas.find((p) => (beneficiario ? p.beneficiarioId === beneficiario : p.usuarioId === usuario))

  useEffect(() => {
    scrollTo(0, 0)
  }, [beneficiario, usuario])

  // Un usuario solo debe su credencial, que viene en la planilla
  const credenciales = (p: Persona): Deuda[] => {
    const temporada = Number(planilla.datos!.temporada.slice(0, 4))
    return p.deudas
      .filter((d) => d.tipo === 'REGISTRO')
      .map((d) => ({ ...d, motivo: 'Credencial', mes: d.mes ?? planilla.datos!.temporada, vence: `${temporada + 1}-01-31`, fechaPago: null }))
  }

  const error = planilla.error || valores.error
  return (
    <>
      <Tope titulo="Registrar pago" detalle={elegida ? undefined : 'Elige a la persona que paga'}>
        <Link className="lk" to="/pagos">
          Volver a Pagos
        </Link>
      </Tope>
      {error ? (
        <Fallo
          mensaje={error}
          reintentar={() => {
            planilla.reintentar()
            valores.reintentar()
          }}
        />
      ) : !planilla.datos || !valores.datos ? (
        <Cargando />
      ) : !elegida ? (
        <Elegir personas={planilla.datos.personas} />
      ) : !persona ? (
        <p className="caja">
          No encontramos a esa persona. <Link to="/pagos/registrar">Elegir a otra</Link>
        </p>
      ) : persona.beneficiarioId ? (
        <DeBeneficiario key={clave(persona)} persona={persona} valores={valores.datos} marcada={marcada} />
      ) : (
        <Forma key={clave(persona)} persona={persona} deudas={credenciales(persona)} valores={valores.datos} marcada={marcada} saldos={[]} recargar={planilla.reintentar} />
      )}
    </>
  )
}
