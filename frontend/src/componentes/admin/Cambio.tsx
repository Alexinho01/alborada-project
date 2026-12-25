import { frase, tipos, type Registro } from '../../registro'
import { nombreRol } from '../../tipos'

export default function Cambio({ cambio: c }: { cambio: Registro }) {
  return (
    <div className="reg">
      <span className="s">{c.fecha.slice(11, 16)}</span>
      <div>
        <b>{frase(c.accion)}</b>
        {c.detalle && <span className="s">{c.detalle}</span>}
        <span className="s">
          {c.nombre ?? 'La app'}
          {c.rol && `, ${nombreRol[c.rol] ?? c.rol}`}
        </span>
      </div>
      {c.tipo && tipos[c.tipo] && <span className="et">{tipos[c.tipo]}</span>}
    </div>
  )
}
