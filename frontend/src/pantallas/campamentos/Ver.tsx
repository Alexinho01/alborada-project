import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { api } from '../../api'
import { cuando, cuentaDe, porque, type Campamento, type Costo, type GastoCampamento, type Persona } from '../../campamentos'
import { Dibujo, Portada, tipoDe } from '../../componentes/campamentos/Dibujos'
import { AnotarPago, PagoDeCosto } from '../../componentes/campamentos/Pagos'
import { APODERADOS, Barra, Unidad } from '../../componentes/campamentos/Partes'
import { Cargando, Fallo } from '../../componentes/Estados'
import VerBoleta from '../../componentes/rendiciones/VerBoleta'
import DialogoMotivo from '../../componentes/tesorero/DialogoMotivo'
import { fechaBreve, hoyEnChile, monto } from '../../formato'
import { unidades } from '../../tema/unidades'
import { useAviso } from '../../useAviso'
import { useCarga } from '../../useCarga'
import { useTitulo } from '../../useTitulo'
import '../../rendiciones.css'

const listo = (p: Persona) => p.falta <= 0

type Dialogo = { pago: Persona } | { costo: Costo } | { anular: GastoCampamento } | 'campamento'

function Detalle({ c, abrir }: { c: Campamento; abrir: (d: Dialogo) => void }) {
  const [abierta, setAbierta] = useState('')
  const meta = c.personas.reduce((s, p) => s + p.precio, 0)
  const terminaron = c.personas.filter(listo).length
  const hay = c.juntado - c.gastado
  const anio = hoyEnChile().slice(0, 4)
  const grupos = [...unidades, APODERADOS]
    .map((u) => ({ u, van: c.personas.filter((p) => (p.beneficiarioId ? p.unidad === u : u === APODERADOS)) }))
    .filter((g) => g.van.length)

  return (
    <>
      <Portada titulo={c.nombre} detalle={c.anulado ? 'Este campamento está anulado' : cuando(c)}>
        {!c.anulado && (
          <Link className="c-btn" to={`/campamentos/${c.id}/editar`}>
            Cambiar algo
          </Link>
        )}
      </Portada>

      {!c.anulado && (
        <section className="c-caja c-gran">
          <h2>¿Cuánto han pagado las familias?</h2>
          <p className="c-n">{monto(c.juntado)}</p>
          <p>
            de {monto(meta)}. {meta > c.juntado ? <>Faltan <b>{monto(meta - c.juntado)}</b>.</> : <b>Ya pagaron todo.</b>}
          </p>
          <Barra va={c.juntado} de={meta} />
          <p>
            {terminaron} de {c.personas.length} personas ya terminaron de pagar.
          </p>
        </section>
      )}

      <section className="c-sec">
        <h2>¿Qué tiene que pagar el grupo?</h2>
        <p className="c-s">Con lo que pagan las familias, el grupo paga estas cosas.</p>
        <div className="c-tres">
          {c.costos.map((x) => (
            <article key={x.id} className="c-caja c-cos">
              <Dibujo tipo={tipoDe(x.nombre)} />
              <h3>{x.nombre}</h3>
              <p className="c-n">{monto(x.previsto)}</p>
              <p className="c-s">{cuentaDe(x)}.</p>
              <Barra va={x.gastado} de={x.previsto} />
              <p>
                {x.gastado > x.previsto ? (
                  <b className="c-rojo">Se pagaron {monto(x.gastado - x.previsto)} de más</b>
                ) : x.gastado >= x.previsto ? (
                  <b className="c-bien">Ya está pagado</b>
                ) : x.gastado ? (
                  <>
                    Ya pagamos <b>{monto(x.gastado)}</b>. Faltan <b>{monto(x.previsto - x.gastado)}</b>.
                  </>
                ) : (
                  <b>Todavía no pagamos nada</b>
                )}
              </p>
              {!c.anulado && (
                <button type="button" className="c-btn2" aria-label={`Anotar un pago de ${x.nombre}`} onClick={() => abrir({ costo: x })}>
                  Anotar un pago
                </button>
              )}
            </article>
          ))}
        </div>
      </section>

      <section className="c-sec">
        <h2>¿Cuánto dinero hay ahora?</h2>
        <div className="c-caja c-resta">
          <div>
            <span>Pagaron las familias</span>
            <b className="c-n">{monto(c.juntado)}</b>
          </div>
          <i>menos</i>
          <div>
            <span>Ya pagó el grupo</span>
            <b className="c-n">{monto(c.gastado)}</b>
          </div>
          <i>quedan</i>
          <div className="res">
            <span>{hay < 0 ? 'Faltan' : 'Hay ahora'}</span>
            <b className="c-n">{monto(Math.abs(hay))}</b>
          </div>
        </div>
        {hay < 0 && <p className="c-rojo">Se pagó más de lo que han dado las familias. La diferencia la puso el grupo.</p>}
      </section>

      {c.gastos.length > 0 && (
        <section className="c-sec">
          <h2>¿Qué ha pagado el grupo?</h2>
          <div className="c-caja">
            {c.gastos.map((g) => (
              <div key={g.id} className={g.estado === 'ANULADO' ? 'c-compra tachado' : 'c-compra'}>
                <VerBoleta id={g.id} que={g.que} />
                <div className="t">
                  <b>{g.que}</b>
                  <span className="c-s">
                    {fechaBreve(g.fecha, anio)}, lo anotó {g.anotadoPor}
                  </span>
                  {g.estado === 'ANULADO' && <span className="c-s">Anulado: {g.motivo}</span>}
                </div>
                <b>{monto(g.monto)}</b>
                {g.estado !== 'ANULADO' && (
                  <button type="button" className="c-lk" aria-label={`Anular el pago de ${g.que} de ${monto(g.monto)}`} onClick={() => abrir({ anular: g })}>
                    Anular
                  </button>
                )}
              </div>
            ))}
          </div>
        </section>
      )}

      {!c.anulado && (
        <section className="c-sec">
          <h2>¿Quiénes van?</h2>
          <div className="c-precios">
            <p>
              Cada beneficiario paga <b>{monto(c.precio)}</b>
            </p>
            {c.personas.some((p) => !p.beneficiarioId) && (
              <p>
                Cada apoderado paga <b>{monto(c.precioApoderado)}</b>
              </p>
            )}
            {c.dirigentes > 0 && (
              <p>
                {c.dirigentes === 1 ? 'El dirigente' : `Los ${c.dirigentes} dirigentes`} <b>{c.dirigentes === 1 ? 'no paga' : 'no pagan'}</b>
              </p>
            )}
          </div>
          {c.personas.some((p) => !p.beneficiarioId) && <p className="c-s">{porque(c.precio, c.precioApoderado, c.costos.filter((x) => x.pagan === 'BENEFICIARIOS').map((x) => x.nombre))}</p>}
          <div className="c-unis">
            {grupos.map(({ u, van }) => {
              const pagaron = van.filter(listo).length
              return (
                <Unidad key={u} unidad={u} detalle={`${pagaron} de ${van.length} ya pagaron todo`} abierta={abierta === u} abrir={() => setAbierta(abierta === u ? '' : u)} barra={<Barra va={pagaron} de={van.length} />}>
                  {van.map((p) => (
                    <div key={p.deudaId} className="c-li">
                      <div>
                        <b>{p.nombre}</b>
                        <span className="c-s">
                          {!p.precio ? 'No tiene que pagar' : listo(p) ? 'Pagó todo' : p.abonado ? `Lleva ${monto(p.abonado)}, le faltan ${monto(p.falta)}` : `Le faltan ${monto(p.falta)}`}
                        </span>
                      </div>
                      {listo(p) ? (
                        <span className="c-et">Listo</span>
                      ) : (
                        <button type="button" className="c-btn2" aria-label={`Anotar un pago de ${p.nombre}`} onClick={() => abrir({ pago: p })}>
                          Anotar pago
                        </button>
                      )}
                    </div>
                  ))}
                </Unidad>
              )
            })}
          </div>
        </section>
      )}

      <p className="c-sec">
        <span className="c-acc">
          <Link className="c-lk" to="/campamentos">
            Volver a Campamentos
          </Link>
          {!c.anulado && (
            <button type="button" className="c-lk" onClick={() => abrir('campamento')}>
              Anular campamento
            </button>
          )}
        </span>
      </p>
    </>
  )
}

export default function Ver() {
  const { id } = useParams()
  const { datos, error, reintentar } = useCarga<Campamento>(`/api/campamentos/${id}`)
  const [aviso, setAviso] = useAviso()
  const [dialogo, setDialogo] = useState<Dialogo>()
  useTitulo(datos?.nombre ?? 'Campamento')
  const cerrar = () => setDialogo(undefined)
  const hecho = (texto: string) => {
    cerrar()
    setAviso(texto)
    reintentar()
    scrollTo(0, 0)
  }
  const otro = dialogo && dialogo !== 'campamento' ? dialogo : undefined

  return (
    <>
      <div className="cam">
        <div role="status">{aviso && <p className="c-aviso">{aviso}</p>}</div>
        {error ? <Fallo mensaje={error} reintentar={reintentar} /> : !datos ? <Cargando /> : <Detalle c={datos} abrir={setDialogo} />}
      </div>
      {datos && otro && 'pago' in otro && <AnotarPago id={datos.id} persona={otro.pago} listo={hecho} cerrar={cerrar} />}
      {datos && otro && 'costo' in otro && <PagoDeCosto id={datos.id} costo={otro.costo} listo={hecho} cerrar={cerrar} />}
      {otro && 'anular' in otro && (
        <DialogoMotivo
          titulo="¿Anular este pago?"
          texto={`${otro.anular.que}, ${monto(otro.anular.monto)}. Queda anotado como anulado.`}
          accion="Anular"
          maximo={300}
          enviar={(motivo) => api('POST', `/api/gastos/${otro.anular.id}/anular`, { motivo }).then(() => hecho('Pago anulado.'))}
          cerrar={cerrar}
        />
      )}
      {datos && dialogo === 'campamento' && (
        <DialogoMotivo
          titulo="¿Anular este campamento?"
          texto={`${datos.nombre}. Las familias dejan de deberlo. Si ya tiene pagos, primero hay que anularlos.`}
          accion="Anular campamento"
          enviar={(motivo) => api('POST', `/api/campamentos/${datos.id}/anular`, { motivo }).then(() => hecho('Campamento anulado.'))}
          cerrar={cerrar}
        />
      )}
    </>
  )
}
