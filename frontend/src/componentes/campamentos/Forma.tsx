import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { api, type ErrorApi } from '../../api'
import { borrador } from '../../borrador'
import { cuentaDe, porque, precios, rango, type Campamento, type Pagan, type Posibles } from '../../campamentos'
import { hoyEnChile, monto } from '../../formato'
import { sinTildes } from '../../palabras'
import { leerMonto } from '../../pantallas/tesorero/leerMonto'
import SinGuardar from '../SinGuardar'
import { Dibujo, tipoDe, type TipoCosto } from './Dibujos'
import { APODERADOS, Unidad } from './Partes'

interface Fila {
  llave: number
  nombre: string
  valor: string
  cantidad: string
  porDia: boolean
  pagan: Pagan
}

const nuevos: [TipoCosto, string, boolean][] = [
  ['bus', 'Bus', false],
  ['camion', 'Camión', false],
  ['carpa', 'Estadía', true],
  ['comida', 'Comida', true],
  ['otro', 'Otro', false],
]
const pasos = ['¿Qué hay que pagar?', '¿Quiénes van?', 'Así queda']
const entero = (texto: string) => Number(texto.replace(/\D/g, ''))
const conPuntos = (texto: string) => (entero(texto) ? entero(texto).toLocaleString('es-CL') : '')
const diasEntre = (desde: string, hasta: string) => Math.round((Date.parse(hasta) - Date.parse(desde)) / 86_400_000) + 1

export default function Forma({ posibles, campamento }: { posibles: Posibles; campamento?: Campamento }) {
  const irA = useNavigate()
  const [hoy] = useState(hoyEnChile)
  const conPagos = !!campamento?.personas.some((p) => p.abonado > 0)
  const yaPago = new Set(campamento?.personas.filter((p) => p.abonado > 0).map((p) => (p.beneficiarioId ? `b${p.beneficiarioId}` : `u${p.usuarioId}`)))

  // Quien ya va y dejó de estar activo tampoco se pierde de la lista
  const [grupos] = useState(() => {
    const lista = [
      ...posibles.unidades.map((u) => ({ unidad: u.unidad, gente: u.beneficiarios.map((b) => ({ clave: `b${b.id}`, nombre: b.nombre })) })),
      { unidad: APODERADOS, gente: posibles.apoderados.map((a) => ({ clave: `u${a.id}`, nombre: a.nombre })) },
    ]
    for (const p of campamento?.personas ?? []) {
      const clave = p.beneficiarioId ? `b${p.beneficiarioId}` : `u${p.usuarioId}`
      const grupo = lista.find((g) => g.unidad === (p.beneficiarioId ? p.unidad : APODERADOS))
      if (grupo && !grupo.gente.some((x) => x.clave === clave)) grupo.gente.push({ clave, nombre: p.nombre })
    }
    return lista
  })

  const [inicial] = useState(() => ({
    eventoId: campamento?.eventoId ? String(campamento.eventoId) : '',
    nombre: campamento?.nombre ?? '',
    dias: String(
      campamento?.costos.find((c) => c.dias)?.dias ?? (campamento?.desde && campamento.hasta ? diasEntre(campamento.desde, campamento.hasta) : ''),
    ),
    costos: (campamento?.costos ?? []).map(
      (c): Fila => ({ llave: c.id, nombre: c.nombre, valor: conPuntos(String(c.valor)), cantidad: String(c.cantidad), porDia: !!c.dias, pagan: c.pagan }),
    ),
    // Al crear van todos los beneficiarios y se desmarca: así el precio se ve desde el primer paso
    van: campamento
      ? campamento.personas.map((p) => (p.beneficiarioId ? `b${p.beneficiarioId}` : `u${p.usuarioId}`))
      : grupos.filter((g) => g.unidad !== APODERADOS).flatMap((g) => g.gente.map((p) => p.clave)),
    dirigentes: String(campamento?.dirigentes ?? 0),
    vence: campamento?.vence ?? '',
  }))
  const [datos, setDatos] = useState(inicial)
  const [paso, setPaso] = useState(1)
  const [abierta, setAbierta] = useState('')
  const [revisado, setRevisado] = useState(false)
  const [error, setError] = useState('')
  const [enviando, setEnviando] = useState(false)
  const enCurso = useRef(false)
  const titulo = useRef<HTMLHeadingElement>(null)
  const llave = useRef(-1)
  const [recien, setRecien] = useState<number>()
  const { nombre, dias, costos, van, dirigentes, vence, eventoId } = datos
  const cambiar = (nuevo: Partial<typeof inicial>) => setDatos((d) => ({ ...d, ...nuevo }))
  const cambiarCosto = (llave: number, nuevo: Partial<Fila>) => setDatos((d) => ({ ...d, costos: d.costos.map((c) => (c.llave === llave ? { ...c, ...nuevo } : c)) }))

  useEffect(() => {
    scrollTo(0, 0)
    if (paso > 1) titulo.current?.focus()
  }, [paso])

  const beneficiarios = van.filter((c) => c.startsWith('b')).length
  const apoderados = van.length - beneficiarios
  const personas = van.length + entero(dirigentes)
  const total = (c: Fila) => leerMonto(c.valor) * (c.porDia ? personas * entero(dias) : entero(c.cantidad))
  // Con pagos el precio ya no cambia: se muestra el guardado
  const precio = conPagos
    ? { beneficiario: campamento!.precio, apoderado: campamento!.precioApoderado }
    : precios(costos.map((c) => ({ total: total(c), todos: c.pagan === 'TODOS' })), beneficiarios, apoderados)
  const motivo = porque(precio.beneficiario, precio.apoderado, costos.filter((c) => c.pagan === 'BENEFICIARIOS' && total(c)).map((c) => c.nombre || 'otro'))

  const repetido = (c: Fila) => costos.some((x) => x !== c && x.nombre.trim().toLowerCase() === c.nombre.trim().toLowerCase())
  const malNombre = !nombre.trim() ? 'Escribe cómo se llama.' : ''
  const malDias = costos.some((c) => c.porDia) && !(entero(dias) >= 1 && entero(dias) <= 365) ? 'Escribe cuántos días dura.' : ''
  const malCosto = (c: Fila) =>
    !c.nombre.trim()
      ? 'Escribe qué es.'
      : repetido(c)
        ? 'Hay dos con el mismo nombre.'
        : !leerMonto(c.valor)
          ? 'Escribe cuánto cuesta.'
          : !c.porDia && !entero(c.cantidad)
            ? 'Escribe cuántos son.'
            : ''
  const problemas = [
    malNombre || (!conPagos && (malDias || (!costos.length ? 'Agrega al menos un costo.' : costos.map(malCosto).find(Boolean)))) || '',
    !beneficiarios ? 'Marca al menos a un beneficiario.' : '',
    !vence ? 'Elige hasta cuándo se puede pagar.' : vence < hoy && vence !== campamento?.vence ? 'Elige una fecha desde hoy.' : '',
  ]

  function seguir() {
    setRevisado(true)
    if (problemas[paso - 1]) return
    setRevisado(false)
    setAbierta('')
    setPaso(paso + 1)
  }

  async function guardar(e: React.FormEvent) {
    e.preventDefault()
    if (paso < 3) return seguir()
    setRevisado(true)
    setError('')
    if (problemas.some(Boolean) || enCurso.current) return
    enCurso.current = true
    setEnviando(true)
    const cuerpo = {
      nombre: nombre.trim(),
      vence,
      dirigentes: entero(dirigentes),
      eventoId: Number(eventoId) || null,
      beneficiarioIds: van.filter((c) => c.startsWith('b')).map((c) => Number(c.slice(1))),
      usuarioIds: van.filter((c) => c.startsWith('u')).map((c) => Number(c.slice(1))),
      // Con pagos van tal como estaban
      costos: conPagos
        ? campamento!.costos.map((c) => ({ nombre: c.nombre, valor: c.valor, cantidad: c.cantidad, dias: c.dias, pagan: c.pagan }))
        : costos.map((c) => ({ nombre: c.nombre.trim(), valor: leerMonto(c.valor), cantidad: c.porDia ? null : entero(c.cantidad), dias: c.porDia ? entero(dias) : null, pagan: c.pagan })),
    }
    try {
      const guardado = await api<Campamento>(campamento ? 'PUT' : 'POST', campamento ? `/api/campamentos/${campamento.id}` : '/api/campamentos', cuerpo)
      borrador.sinGuardar = ''
      irA(`/campamentos/${guardado.id}`, { state: { aviso: campamento ? 'Cambios guardados.' : 'Listo. Las familias ya pueden ver el campamento y cuánto deben pagar.' } })
    } catch (err) {
      setError((err as ErrorApi).message)
      enCurso.current = false
      setEnviando(false)
    }
  }

  const eventos = posibles.eventos
  const nombreEvento = (ev: NonNullable<typeof eventos>[number]) => `${ev.nombre}${ev.unidad ? ` (${ev.unidad})` : ''}, ${rango(ev.fecha, ev.fechaFin ?? ev.fecha, hoy.slice(0, 4)).toLowerCase()}`
  function elegirEvento(id: string) {
    const ev = eventos?.find((x) => String(x.id) === id)
    cambiar({ eventoId: id, ...(ev && { nombre: ev.nombre, dias: String(diasEntre(ev.fecha, ev.fechaFin ?? ev.fecha)) }) })
  }

  const agregar = ([tipo, texto, porDia]: (typeof nuevos)[number]) => {
    const repite = costos.filter((c) => sinTildes(c.nombre).startsWith(sinTildes(texto))).length
    const id = llave.current--
    cambiar({ costos: [...costos, { llave: id, nombre: tipo === 'otro' ? '' : repite ? `${texto} ${repite + 1}` : texto, valor: '', cantidad: '1', porDia, pagan: 'TODOS' }] })
    setRecien(id)
  }
  const marcar = (claves: string[], si: boolean) => cambiar({ van: si ? [...new Set([...van, ...claves])] : van.filter((c) => !claves.includes(c)) })

  return (
    <form className="cam" onSubmit={guardar} noValidate>
      <SinGuardar hay={JSON.stringify(datos) !== JSON.stringify(inicial)} aviso="Lo que cambiaste en este campamento se pierde." seguir="Seguir aquí" />
      <h1>{campamento ? 'Cambiar campamento' : 'Crear campamento'}</h1>
      <p className="c-s">Paso {paso} de 3</p>
      <div className="c-pasos" aria-hidden>
        {pasos.map((t, i) => (
          <i key={t} className={i < paso ? 'ya' : undefined} />
        ))}
      </div>
      <div className="c-dos">
        <div className="c-pila">
          <h2 ref={titulo} tabIndex={-1}>
            {pasos[paso - 1]}
          </h2>

          {paso === 1 && (
            <>
              <div className="c-caja">
                {eventos && (
                  <>
                    <label>
                      ¿Qué campamento es?
                      <select value={eventoId} onChange={(e) => elegirEvento(e.target.value)}>
                        <option value="" disabled>
                          Elige uno
                        </option>
                        {campamento?.eventoId && !eventos.some((ev) => ev.id === campamento.eventoId) && <option value={campamento.eventoId}>El que ya tenía en el calendario</option>}
                        {eventos.map((ev) => (
                          <option key={ev.id} value={ev.id}>
                            {nombreEvento(ev)}
                          </option>
                        ))}
                        <option value="no">Todavía no está en el calendario</option>
                      </select>
                    </label>
                    {!eventos.length && (
                      <Link className="c-lk" to="/calendario">
                        Agregarlo en el Calendario
                      </Link>
                    )}
                  </>
                )}
                <div className="c-form">
                  <label>
                    ¿Cómo se llama?
                    <input value={nombre} maxLength={200} onChange={(e) => cambiar({ nombre: e.target.value })} aria-invalid={revisado && !!malNombre} />
                  </label>
                  {!conPagos && (
                    <label>
                      ¿Cuántos días dura?
                      <input value={dias} inputMode="numeric" onChange={(e) => cambiar({ dias: e.target.value })} aria-invalid={revisado && !!malDias} />
                    </label>
                  )}
                </div>
              </div>

              {conPagos ? (
                <>
                  <p className="c-caja">Ya hay pagos, así que los costos, los días y los dirigentes no se cambian. Puedes cambiar el nombre, hasta cuándo se paga y quiénes van. El precio de cada persona queda igual.</p>
                  <div className="c-caja">
                    <div className="c-rec">
                      {campamento!.costos.map((c) => (
                        <div key={c.id}>
                          <Dibujo tipo={tipoDe(c.nombre)} chico />
                          <div>
                            <b>
                              {c.nombre}: {monto(c.previsto)}
                            </b>
                            <p className="c-s">{cuentaDe(c)}.</p>
                          </div>
                        </div>
                      ))}
                    </div>
                  </div>
                </>
              ) : (
                <>
                  {costos.map((c) => (
                    <fieldset key={c.llave} className="c-caja">
                      <legend className="solo-lector">{c.nombre || 'Costo'}</legend>
                      <div className="c-cabeza">
                        <Dibujo tipo={tipoDe(c.nombre)} chico />
                        <label>
                          ¿Qué es?
                          <input value={c.nombre} maxLength={200} autoFocus={c.llave === recien && !c.nombre} onChange={(e) => cambiarCosto(c.llave, { nombre: e.target.value })} />
                        </label>
                      </div>
                      <div className="c-ops" role="group" aria-label="Cómo se cobra">
                        <button type="button" aria-pressed={!c.porDia} onClick={() => cambiarCosto(c.llave, { porDia: false })}>
                          Precio fijo
                        </button>
                        <button type="button" aria-pressed={c.porDia} onClick={() => cambiarCosto(c.llave, { porDia: true })}>
                          Por persona cada día
                        </button>
                      </div>
                      <div className="c-form">
                        <label>
                          {c.porDia ? '¿Cuánto cuesta cada persona por día?' : '¿Cuánto cuesta cada uno?'}
                          <input value={c.valor} inputMode="numeric" autoComplete="off" autoFocus={c.llave === recien && !!c.nombre} onChange={(e) => cambiarCosto(c.llave, { valor: e.target.value })} onBlur={() => cambiarCosto(c.llave, { valor: conPuntos(c.valor) })} />
                        </label>
                        {!c.porDia && (
                          <label>
                            ¿Cuántos son?
                            <input value={c.cantidad} inputMode="numeric" onChange={(e) => cambiarCosto(c.llave, { cantidad: e.target.value })} />
                          </label>
                        )}
                      </div>
                      <p className="c-q">¿Quién lo paga?</p>
                      <div className="c-ops" role="group" aria-label="Quién lo paga">
                        <button type="button" aria-pressed={c.pagan === 'TODOS'} onClick={() => cambiarCosto(c.llave, { pagan: 'TODOS' })}>
                          Beneficiarios y apoderados
                        </button>
                        <button type="button" aria-pressed={c.pagan === 'BENEFICIARIOS'} onClick={() => cambiarCosto(c.llave, { pagan: 'BENEFICIARIOS' })}>
                          Solo beneficiarios
                        </button>
                      </div>
                      {revisado && malCosto(c) && <p className="c-rojo">{malCosto(c)}</p>}
                      <div className="c-li c-pie">
                        <span>
                          En total <b>{monto(total(c))}</b>
                        </span>
                        <button type="button" className="c-lk" aria-label={`Quitar ${c.nombre}`} onClick={() => cambiar({ costos: costos.filter((x) => x.llave !== c.llave) })}>
                          Quitar
                        </button>
                      </div>
                    </fieldset>
                  ))}
                  {costos.length < 20 && (
                    <>
                      <p className="c-q">{costos.length ? 'Agregar otro costo' : 'Agregar un costo'}</p>
                      <div className="c-agregar">
                        {nuevos.map((n) => (
                          <button key={n[0]} type="button" onClick={() => agregar(n)}>
                            <Dibujo tipo={n[0]} chico />
                            {n[1]}
                          </button>
                        ))}
                      </div>
                    </>
                  )}
                </>
              )}
            </>
          )}

          {paso === 2 && (
            <>
              <p>Marca a quienes van. Toca una unidad para ver los nombres.</p>
              <div className="c-unis">
                {grupos.map((g) => {
                  const marcados = g.gente.filter((p) => van.includes(p.clave)).length
                  // Quien ya pagó algo no se puede quitar
                  const libres = g.gente.filter((p) => !yaPago.has(p.clave)).map((p) => p.clave)
                  return (
                    <Unidad key={g.unidad} unidad={g.unidad} detalle={`Van ${marcados} de ${g.gente.length}`} abierta={abierta === g.unidad} abrir={() => setAbierta(abierta === g.unidad ? '' : g.unidad)}>
                      {g.gente.length > 1 && (
                        <label className="c-check c-q" style={{ gridColumn: '1 / -1' }}>
                          <input type="checkbox" checked={marcados === g.gente.length} onChange={(e) => marcar(e.target.checked ? g.gente.map((p) => p.clave) : libres, e.target.checked)} />
                          Van todos
                        </label>
                      )}
                      {g.gente.map((p) => (
                        <label key={p.clave} className="c-check">
                          <input type="checkbox" checked={van.includes(p.clave)} disabled={yaPago.has(p.clave)} onChange={(e) => marcar([p.clave], e.target.checked)} />
                          <span>
                            {p.nombre}
                            {yaPago.has(p.clave) && <span className="c-s">Ya pagó algo</span>}
                          </span>
                        </label>
                      ))}
                      {!g.gente.length && <p>No hay nadie aquí.</p>}
                    </Unidad>
                  )
                })}
              </div>
              <div className="c-caja">
                <label className="c-corto">
                  ¿Cuántos dirigentes van?
                  <input value={dirigentes} inputMode="numeric" disabled={conPagos} onChange={(e) => cambiar({ dirigentes: String(Math.min(1000, entero(e.target.value))) })} />
                </label>
                <p className="c-s">No pagan. Su estadía se divide entre los demás.</p>
              </div>
            </>
          )}

          {paso === 3 && (
            <>
              <div className="c-caja">
                <h3>Todo cuesta {monto(costos.reduce((s, c) => s + total(c), 0))}</h3>
                <div className="c-rec">
                  {costos.map((c) => {
                    const entre = c.pagan === 'TODOS' ? van.length : beneficiarios
                    return (
                      <div key={c.llave}>
                        <Dibujo tipo={tipoDe(c.nombre)} chico />
                        <div>
                          <b>
                            {c.nombre}: {monto(total(c))}
                          </b>
                          {!conPagos && entre > 0 && (
                            <p className="c-s">
                              Se divide entre {entre} {entre === 1 ? 'persona' : 'personas'}. A cada una le tocan {monto(Math.round(total(c) / entre))}.
                            </p>
                          )}
                        </div>
                      </div>
                    )
                  })}
                </div>
              </div>
              <div className="c-caja">
                <p>
                  Pagan {beneficiarios} {beneficiarios === 1 ? 'beneficiario' : 'beneficiarios'}
                  {apoderados > 0 && ` y ${apoderados} ${apoderados === 1 ? 'apoderado' : 'apoderados'}`}. {entero(dirigentes) === 1 ? '1 dirigente va' : `${entero(dirigentes)} dirigentes van`} sin pagar.
                </p>
                {apoderados > 0 && <p>{motivo}</p>}
                <p className="c-s">El precio sube a la centena siguiente, para que no falte dinero.</p>
                <label className="c-corto">
                  ¿Hasta cuándo se puede pagar?
                  <input type="date" value={vence} min={hoy} onChange={(e) => cambiar({ vence: e.target.value })} aria-invalid={revisado && !!problemas[2]} />
                </label>
              </div>
            </>
          )}

          <p className="c-rojo" role="alert">
            {error || (revisado && (paso < 3 ? problemas[paso - 1] : problemas.find(Boolean)))}
          </p>
          <div className="c-acc c-nav">
            {paso > 1 ? (
              <button type="button" className="c-btn2" onClick={() => setPaso(paso - 1)}>
                Volver
              </button>
            ) : (
              <Link className="c-lk" to={campamento ? `/campamentos/${campamento.id}` : '/campamentos'}>
                Cancelar
              </Link>
            )}
            {paso < 3 ? (
              <button key="seguir" type="button" className="c-btn" onClick={seguir}>
                Seguir
              </button>
            ) : (
              <button key="guardar" type="submit" className="c-btn" disabled={enviando}>
                {enviando ? 'Guardando' : campamento ? 'Guardar cambios' : 'Crear campamento'}
              </button>
            )}
          </div>
        </div>
        <div className="c-lado">
          <aside className="c-total" aria-live="polite">
            <span>Cada beneficiario paga</span>
            <p className="c-n">{monto(precio.beneficiario)}</p>
            {apoderados > 0 && (
              <>
                <div className="sep">
                  <span>Cada apoderado</span>
                  <b>{monto(precio.apoderado)}</b>
                </div>
                <p>{motivo}</p>
              </>
            )}
            <p>
              Van {beneficiarios} {beneficiarios === 1 ? 'beneficiario' : 'beneficiarios'}
              {apoderados > 0 && ` y ${apoderados} ${apoderados === 1 ? 'apoderado' : 'apoderados'}`}.
            </p>
          </aside>
        </div>
      </div>
    </form>
  )
}
