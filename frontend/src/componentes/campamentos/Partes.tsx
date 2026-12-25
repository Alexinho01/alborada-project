import { logoDeUnidad } from '../../tema/unidades'
import { Persona } from '../Iconos'
import '../../campamentos.css'

export const APODERADOS = 'Apoderados'

export function Barra({ va, de }: { va: number; de: number }) {
  return (
    <div className="c-pg" aria-hidden>
      <i style={{ width: `${de ? Math.min(100, (va / de) * 100) : 0}%` }} />
    </div>
  )
}

interface Props {
  unidad: string
  detalle: string
  abierta: boolean
  abrir: () => void
  barra?: React.ReactNode
  children: React.ReactNode
}

// Una unidad cerrada; al tocarla se ven sus nombres
export function Unidad({ unidad, detalle, abierta, abrir, barra, children }: Props) {
  const logo = logoDeUnidad(unidad)
  return (
    <div className={abierta ? 'c-caja c-uni abierta' : 'c-caja c-uni'}>
      <button type="button" aria-expanded={abierta} onClick={abrir}>
        {logo ? (
          <img className="c-lu" src={logo} alt="" />
        ) : (
          <span className="c-lu ap">
            <Persona aria-hidden />
          </span>
        )}
        <span>
          <b>{unidad}</b>
          <span className="c-s">{detalle}</span>
        </span>
        <span className="c-ver">{abierta ? 'Cerrar' : 'Ver'}</span>
      </button>
      {barra}
      {abierta && <div className="c-gente">{children}</div>}
    </div>
  )
}
