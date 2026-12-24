import { fechaBreve, monto } from '../formato'
import { concepto, type ConDeudas } from '../resumen'

// Lo pendiente de todos, por plazo. En el panel de Pagos el plazo va bajo el nombre
export default function ListaPorPagar({ personas, anio, enPanel }: { personas: ConDeudas[]; anio: string; enPanel?: boolean }) {
  const pendientes = personas
    .flatMap((persona) => persona.deudas.filter((d) => d.estado === 'PENDIENTE').map((d) => ({ d, persona })))
    .sort((a, b) => a.d.vence.localeCompare(b.d.vence))

  return (
    <ul className="pc-lista">
      {pendientes.map(({ d, persona }) => {
        const plazo = <span className={d.atrasada ? 'pc-atrasada' : 'pc-nota'}>Plazo: {fechaBreve(d.vence, anio)}</span>
        return (
          <li key={d.id}>
            <span>
              <b>{concepto(d, anio)}</b>
              <span className="pc-nota">{persona.nombre}</span>
              {enPanel && plazo}
            </span>
            <span>
              {monto(d.monto)}
              {!enPanel && plazo}
            </span>
          </li>
        )
      })}
    </ul>
  )
}
