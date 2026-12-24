import { Link } from 'react-router'
import { Button } from '@astryxdesign/core/Button'
import { VisuallyHidden } from '@astryxdesign/core/VisuallyHidden'
import { Cargando, Fallo } from '../../componentes/Estados'
import Dia from '../../componentes/tesorero/Dia'
import Tope from '../../componentes/Tope'
import { fechaBreve, hoyEnChile, mesCorto, mesSolo, monto } from '../../formato'
import { pedirCobros } from '../../pedirCobros'
import { deudasDe, pagado, porPagar, sumar, sumarReparto, type PagoHecho, type Planilla } from '../../planilla'
import { queSePago } from '../../resumen'
import { coloresDeUnidad } from '../../tema/unidades'
import { useCarga } from '../../useCarga'

const largo = new Intl.DateTimeFormat('es-CL', { dateStyle: 'full', timeZone: 'UTC' })

function Seccion({ titulo, clase, al, children }: { titulo: string; clase?: string; al?: React.ReactNode; children: React.ReactNode }) {
  return (
    <section className={clase}>
      <div className="cab">
        <h2>{titulo}</h2>
        {al}
      </div>
      {children}
    </section>
  )
}

function Parte({ titulo, total }: { titulo: string; total: number }) {
  return (
    <Seccion titulo={titulo}>
      <div className="caja parte">
        <p className="n">{monto(total)}</p>
        <p className="s">Un tercio de las cuotas pagadas (*)</p>
        <p className="s nota-parte">Los gastos todavía no se anotan</p>
      </div>
    </Seccion>
  )
}

export function Avance({ parte, total }: { parte: number; total: number }) {
  return (
    <>
      <div className="pg" aria-hidden>
        <i style={{ width: `${total ? (parte / total) * 100 : 0}%` }} />
      </div>
      <span className="s">
        {parte} de {total} pagaron
      </span>
    </>
  )
}

function Plazos() {
  const { datos, error, reintentar } = useCarga(pedirCobros)
  const hoy = hoyEnChile()
  const proximos = datos
    ?.filter((c) => !c.anulado && c.vence >= hoy)
    .sort((a, b) => a.vence.localeCompare(b.vence))
    .slice(0, 2)
  return (
    <Seccion titulo="Próximos plazos" al={<Link to="/cobros">Ver cobros</Link>}>
      <div className="caja">
        {error ? (
          <Fallo mensaje={error} reintentar={reintentar} />
        ) : !proximos ? (
          <Cargando />
        ) : !proximos.length ? (
          <p>No hay plazos próximos.</p>
        ) : (
          proximos.map((c) => (
            <div className="plazo" key={c.id}>
              <Dia iso={c.vence} />
              <div>
                <b>{c.motivo}</b>
                <br />
                <span className="s">
                  {monto(c.monto)}, {c.unidad ?? 'todo el grupo'}
                </span>
                <Avance parte={c.pagadas} total={c.deudas} />
              </div>
            </div>
          ))
        )}
      </div>
    </Seccion>
  )
}

function Ultimos() {
  const { datos, error, reintentar } = useCarga<PagoHecho[]>('/api/pagos?pagina=0')
  const anio = hoyEnChile().slice(0, 4)
  return (
    <Seccion titulo="Últimos pagos" clase="tres" al={<Link to="/pagos">Ver todos</Link>}>
      <div className="caja ult">
        {error ? (
          <Fallo mensaje={error} reintentar={reintentar} />
        ) : !datos ? (
          <Cargando />
        ) : !datos.length ? (
          <p>Todavía no hay pagos.</p>
        ) : (
          datos.slice(0, 6).map((p) => (
            <div className="li" key={p.id}>
              <span>
                <b>{p.nombre}</b>
                <span className="s">{queSePago(p.deudas as Parameters<typeof queSePago>[0], anio)}</span>
              </span>
              <span>
                <b>{monto(p.total)}</b>
                <span className="s">{fechaBreve(p.fecha, anio)}</span>
              </span>
            </div>
          ))
        )}
      </div>
    </Seccion>
  )
}

function Resumen({ datos }: { datos: Planilla }) {
  const total = sumarReparto(datos.reparto)
  const deudas = deudasDe(datos.personas)
  const mesActual = hoyEnChile().slice(0, 7)
  const delMes = deudas.filter((d) => d.tipo === 'CUOTA_MENSUAL' && d.mes === mesActual)
  const pagadas = delMes.filter((d) => d.estado === 'PAGADO').length
  const parte = delMes.length ? pagadas / delMes.length : 0
  const angulo = Math.PI * (1 - parte)
  const meses = [...new Set(deudas.filter((d) => d.tipo === 'CUOTA_MENSUAL' && d.mes?.startsWith(String(datos.anio))).map((d) => d.mes!))].sort()
  const porMes = meses.map((m) => {
    const lista = deudas.filter((d) => d.tipo === 'CUOTA_MENSUAL' && d.mes === m)
    return { mes: m, pagado: pagado(lista), falta: porPagar(lista) }
  })
  const mayor = Math.max(1, ...porMes.map((m) => m.pagado + m.falta))

  return (
    <div className="g">
      <Seccion titulo={`Total de cuotas ${datos.anio}`}>
        <div className="caja burdeo">
          <p className="n">{monto(total.total)}</p>
          <p className="bajada">Se reparte entre grupo, formación y unidades</p>
          <div className="li">
            <span>Cobros extraordinarios</span>
            <b>{monto(pagado(deudas.filter((d) => d.tipo === 'BENEFICIOS')))}</b>
          </div>
          <div className="li">
            <span>Credenciales, para la Asociación</span>
            <b>{monto(pagado(deudas.filter((d) => d.tipo === 'REGISTRO')))}</b>
          </div>
        </div>
      </Seccion>
      <Parte titulo="Dinero del grupo" total={total.grupo} />
      <Parte titulo="Dinero para formación" total={total.formacion} />
      <Seccion
        titulo="Dinero de cada unidad"
        clase="dos"
        al={
          <span>
            <b>{monto(total.parteUnidad)}</b> <span className="s">en total</span>
          </span>
        }
      >
        <div className="caja seis">
          {datos.reparto.map((r) => {
            const deben = sumar(datos.personas.filter((p) => p.tipo === 'BENEFICIARIO' && p.unidad === r.unidad).map((p) => p.atrasado))
            const color = coloresDeUnidad(r.unidad)
            return (
              <Link key={r.unidad} to={`/beneficiarios?unidad=${encodeURIComponent(r.unidad)}`}>
                <span className="s">
                  <span aria-hidden className="pto" style={{ background: color.fondo, borderColor: color.borde }} />
                  {r.unidad}
                </span>
                <span className="n">{monto(r.parteUnidad)}</span>
                <span className={deben ? 'rojo' : 's'}>{deben ? `Deben ${monto(deben)}` : 'Al día'}</span>
              </Link>
            )
          })}
        </div>
      </Seccion>
      <Seccion titulo={`Cuotas de ${mesSolo(mesActual)}`}>
        <div className="caja medidor">
          {delMes.length ? (
            <>
              <svg viewBox="0 0 240 130" aria-hidden>
                <path d="M20 120A100 100 0 0 1 220 120" fill="none" stroke="var(--suave)" strokeWidth="24" />
                {pagadas > 0 && <path d={`M20 120A100 100 0 0 1 ${120 + 100 * Math.cos(angulo)} ${120 - 100 * Math.sin(angulo)}`} fill="none" stroke="var(--tit)" strokeWidth="24" />}
              </svg>
              <p className="n">{Math.round(parte * 100)}%</p>
              <p className="s">
                {pagadas} de {delMes.length} pagadas
              </p>
              <div className="par">
                <span>
                  <b>{monto(pagado(delMes))}</b>
                  <span className="s">Pagado</span>
                </span>
                <span>
                  <b>{monto(porPagar(delMes))}</b>
                  <span className="s">Falta</span>
                </span>
              </div>
            </>
          ) : (
            <p>Todavía no hay cuotas de este mes.</p>
          )}
        </div>
      </Seccion>
      <Seccion
        titulo="Cuotas por mes"
        clase="dos"
        al={
          <div className="ley s">
            <span>
              <i />
              Pagado
            </span>
            <span>
              <i className="falta" />
              Falta
            </span>
          </div>
        }
      >
        <div className="caja">
          {porMes.length ? (
            <>
              <ul className="barras">
                {porMes.map((m) => (
                  <li key={m.mes} title={`${mesSolo(m.mes)}: ${monto(m.pagado)} pagado, ${monto(m.falta)} falta`}>
                    <span className="palo" aria-hidden>
                      {m.falta > 0 && <u style={{ height: `${(m.falta / mayor) * 100}%` }} />}
                      <i style={{ height: `${(m.pagado / mayor) * 100}%` }} />
                    </span>
                    <span aria-hidden>{mesCorto(m.mes)}</span>
                    <span className="s" aria-hidden>
                      {Math.round(m.pagado / 1000)}
                      <span className="mil"> mil</span>
                    </span>
                    <VisuallyHidden>
                      {mesSolo(m.mes)}: {monto(m.pagado)} pagado, {monto(m.falta)} falta
                    </VisuallyHidden>
                  </li>
                ))}
              </ul>
              <p className="s enmil">En miles de pesos</p>
            </>
          ) : (
            <p>Todavía no hay cuotas este año.</p>
          )}
        </div>
      </Seccion>
      <Plazos />
      <Ultimos />
    </div>
  )
}

export default function Inicio({ nombre }: { nombre: string }) {
  const { datos, error, reintentar } = useCarga<Planilla>('/api/planilla')
  const texto = largo.format(new Date(hoyEnChile())).replace(',', '')
  return (
    <>
      <Tope titulo={`Hola, ${nombre.split(' ')[0]}`} pestana="Inicio" detalle={texto[0].toUpperCase() + texto.slice(1)}>
        <Button variant="primary" label="Registrar pago" href="/pagos/registrar" />
      </Tope>
      {error ? <Fallo mensaje={error} reintentar={reintentar} /> : !datos ? <Cargando /> : <Resumen datos={datos} />}
      <p className="s nota">(*) Un tercio para cada parte, como en 2025. El Consejo define los porcentajes. Los montos son lo recibido, sin descontar gastos.</p>
    </>
  )
}
