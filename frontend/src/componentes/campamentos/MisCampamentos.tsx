import { Link } from '@astryxdesign/core/Link'
import { monto } from '../../formato'
import { falta, type ConDeudas } from '../../resumen'
import { useApoderado } from '../MarcoApoderado'
import { Dibujo } from './Dibujos'
import '../../campamentos.css'

// Los campamentos de la familia y lo del propio apoderado si va, con su enlace
export default function MisCampamentos({ personas }: { personas: ConDeudas[] }) {
  const { propias } = useApoderado()
  const lista = [
    ...personas.flatMap((p) => p.deudas.filter((d) => d.campamentoId).map((d) => ({ d, quien: p.nombre }))),
    ...propias.map((d) => ({ d, quien: 'Tú' })),
  ].filter(({ d }) => d.estado !== 'ANULADA')
  if (!lista.length) return null

  return (
    <section className="cam" aria-labelledby="mis-campamentos">
      <div className="c-caja c-borde">
        <h2 id="mis-campamentos">Campamentos</h2>
        <div>
          {lista.map(({ d, quien }) => (
            <div key={d.id} className="c-compra">
              <Dibujo tipo="carpa" chico />
              <div className="t">
                <b>{d.motivo}</b>
                <span className="c-s">
                  {quien}. {d.estado === 'PAGADO' ? 'Pagado' : `Falta pagar ${monto(falta(d))} de ${monto(d.monto)}`}
                </span>
              </div>
              {d.campamentoId && (
                <Link href={`/campamentos/${d.campamentoId}/costos`} style={{ minHeight: 44, display: 'inline-flex', alignItems: 'center' }}>
                  Ver en qué se usa
                </Link>
              )}
            </div>
          ))}
        </div>
      </div>
    </section>
  )
}
