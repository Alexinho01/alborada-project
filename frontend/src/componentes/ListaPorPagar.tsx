import { useState } from 'react'
import { Link } from 'react-router'
import { Button } from '@astryxdesign/core/Button'
import { fechaBreve, monto } from '../formato'
import { concepto, falta, type ConDeudas } from '../resumen'

// Lo pendiente de todos, por plazo. En el panel de Pagos el plazo va bajo el nombre
export default function ListaPorPagar({ personas, anio, enPanel }: { personas: ConDeudas[]; anio: string; enPanel?: boolean }) {
  const pendientes = personas
    .flatMap((persona) => persona.deudas.filter((d) => d.estado === 'PENDIENTE').map((d) => ({ d, persona })))
    .sort((a, b) => a.d.vence.localeCompare(b.d.vence))
  const [todos, setTodos] = useState(false)
  // Con muchos cobros quedan a la vista los 6 de plazo más antiguo
  const sobran = pendientes.length > 6

  return (
    <>
      <ul className="pc-lista">
        {(todos ? pendientes : pendientes.slice(0, 6)).map(({ d, persona }) => {
          const plazo = <span className={d.atrasada ? 'pc-atrasada' : 'pc-nota'}>Plazo: {fechaBreve(d.vence, anio)}</span>
          return (
            <li key={d.id}>
              <span>
                <b>{concepto(d, anio)}</b>
                <span className="pc-nota">{persona.nombre}</span>
                {!!d.abonado && <span className="pc-nota">Llevas {monto(d.abonado)} de {monto(d.monto)}</span>}
                {d.campamentoId && (
                  <Link className="pc-ver" to={`/campamentos/${d.campamentoId}/costos`}>
                    Ver en qué se usa
                  </Link>
                )}
                {enPanel && plazo}
              </span>
              <span>
                {monto(falta(d))}
                {!enPanel && plazo}
              </span>
            </li>
          )
        })}
      </ul>
      {sobran && (
        <p className="pc-mas">
          <Button label={todos ? 'Ver solo 6 cobros' : `Ver los ${pendientes.length} cobros`} aria-expanded={todos} onClick={() => setTodos(!todos)} />
        </p>
      )}
    </>
  )
}
