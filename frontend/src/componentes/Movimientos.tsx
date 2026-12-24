import type { Movimiento } from '../beneficios'
import { fechaBreve, hoyEnChile, monto } from '../formato'
import '../movimientos.css'

export default function Movimientos({ lista }: { lista: Movimiento[] }) {
  const anio = hoyEnChile().slice(0, 4)
  return (
    <div className="movs">
      <ul>
        {lista.map((m) => (
          <li key={m.id}>
            <span>
              {m.motivo}
              <span>{fechaBreve(m.fecha, anio)}</span>
            </span>
            <b className={m.monto > 0 ? 'entra' : undefined}>
              {m.monto > 0 ? '+' : '-'}
              {monto(Math.abs(m.monto))}
            </b>
          </li>
        ))}
      </ul>
    </div>
  )
}
