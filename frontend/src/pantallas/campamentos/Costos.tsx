import { Link, useParams } from 'react-router'
import { cuando, juntar, type Desglose } from '../../campamentos'
import { Dibujo, Portada, tipoDe } from '../../componentes/campamentos/Dibujos'
import { Barra } from '../../componentes/campamentos/Partes'
import { Cargando, Fallo } from '../../componentes/Estados'
import { useApoderado } from '../../componentes/MarcoApoderado'
import { fechaBreve, hoyEnChile, monto } from '../../formato'
import { useCarga } from '../../useCarga'
import { useComputador } from '../../useComputador'
import { useTitulo } from '../../useTitulo'
import '../../campamentos.css'

type Propio = Desglose['mios'][number]

interface Quien {
  p: Propio
  nombre: string
  unidad?: string
  yo: boolean
}

function Total({ quien: { p, nombre, yo }, vence, varios }: { quien: Quien; vence: string; varios: boolean }) {
  const hoy = hoyEnChile()
  const deQuien = yo ? '' : nombre.split(' ')[0]
  return (
    <aside className="c-total">
      <span>
        {p.falta <= 0 ? (deQuien ? `${deQuien} ya pagó todo` : 'Ya pagaste todo') : varios && deQuien ? `Te falta pagar de ${deQuien}` : 'Te falta pagar'}
      </span>
      <p className="c-n">{monto(p.falta)}</p>
      <Barra va={p.abonado} de={p.precio} />
      <p>
        Llevas {monto(p.abonado)} de {monto(p.precio)}.
      </p>
      {p.abonos.length > 0 && (
        <dl>
          {p.abonos.map((a, i) => (
            <div key={i}>
              <dt>Pagaste el {fechaBreve(a.fecha, hoy.slice(0, 4))}</dt>
              <dd>{monto(a.monto)}</dd>
            </div>
          ))}
        </dl>
      )}
      {p.falta > 0 && (
        <p>
          {vence >= hoy ? `Puedes pagar de a poco hasta el ${fechaBreve(vence, hoy.slice(0, 4))}.` : `El plazo terminó el ${fechaBreve(vence, hoy.slice(0, 4))}.`} Entrégale el dinero al tesorero.
        </p>
      )}
    </aside>
  )
}

// Beneficiarios y apoderados no pagan lo mismo: cada grupo tiene su reparto
function EnQue({ d, deQuienes, apoderado }: { d: Desglose; deQuienes: Quien[]; apoderado: boolean }) {
  // La respuesta no dice quién paga cada costo: los de apoderados son los que se dividen entre más
  const mayor = Math.max(...d.costos.map((c) => c.entre))
  const costos = apoderado ? d.costos.filter((c) => c.entre === mayor) : d.costos
  const precio = apoderado ? d.precioApoderado : d.precio
  if (!precio) return null
  const nombres = juntar(deQuienes.map((q) => (q.yo ? 'ti' : q.nombre.split(' ')[0])))
  return (
    <section className="c-caja c-borde">
      <h2>¿En qué se usa lo que pagas?</h2>
      <p className="c-s">
        De los {monto(precio)} de {nombres}:
      </p>
      <div className="c-rec gr">
        {costos.map((c) => (
          <div key={c.nombre}>
            <Dibujo tipo={tipoDe(c.nombre)} />
            <div>
              <p className="c-n">{monto(Math.round(c.total / c.entre))}</p>
              <b>{c.nombre}</b>
              <p className="c-s">
                Cuesta {monto(c.total)} y se divide entre {c.entre} {c.entre === 1 ? 'persona' : 'personas'}.
              </p>
            </div>
          </div>
        ))}
      </div>
      <p className="c-s">El precio sube a la centena siguiente. Los dirigentes no pagan: su estadía se divide entre todos.</p>
    </section>
  )
}

export default function Costos() {
  const { id } = useParams()
  const { datos, error, reintentar } = useCarga<Desglose>(`/api/campamentos/${id}/desglose`)
  const { sesion, personas } = useApoderado()
  const pc = useComputador()
  useTitulo(datos?.nombre ?? 'Campamento')

  const quienes: Quien[] = (datos?.mios ?? []).map((p) => {
    const b = personas.datos?.find((x) => x.id === p.beneficiarioId)
    return p.beneficiarioId ? { p, nombre: b?.nombre ?? 'tu beneficiario', unidad: b?.unidad, yo: false } : { p, nombre: sesion.nombre, yo: true }
  })
  const van = juntar(quienes.map((q) => (q.yo ? 'vas tú' : `va ${q.nombre}${q.unidad ? `, de ${q.unidad}` : ''}`)))
  const hijos = quienes.filter((q) => !q.yo)
  const yo = quienes.filter((q) => q.yo)

  // La portada ya lleva el título: sin la franja de las demás páginas
  return (
    <div className={pc ? 'pc-sec' : undefined} style={pc ? undefined : { padding: 'var(--spacing-4)' }}>
      <div className="cam">
        {error ? (
          <Fallo mensaje={error} reintentar={reintentar} />
        ) : !datos || !personas.datos ? (
          <Cargando />
        ) : (
          <>
            <Portada titulo={datos.nombre} detalle={quienes.length ? `${cuando(datos)}. ${van.charAt(0).toUpperCase()}${van.slice(1)}` : cuando(datos)} />
            <div className="c-dos c-fam">
              <div className="c-pila">
                {hijos.length > 0 && <EnQue d={datos} deQuienes={hijos} apoderado={false} />}
                {yo.length > 0 && <EnQue d={datos} deQuienes={yo} apoderado />}
              </div>
              <div className="c-lado c-pila">
                {quienes.map((q, i) => (
                  <Total key={i} quien={q} vence={datos.vence} varios={quienes.length > 1} />
                ))}
              </div>
            </div>
            <p className="c-sec">
              <Link className="c-lk" to="/pagos">
                Volver a Pagos
              </Link>
            </p>
          </>
        )}
      </div>
    </div>
  )
}
