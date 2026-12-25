import { cuando, corto, faltan, yaPaso, type Evento } from '../../eventos'
import insignia from '../../tema/insignia.png'
import { coloresDeUnidad, logoDeUnidad } from '../../tema/unidades'

export const Logo = ({ unidad }: { unidad: string | null }) => <img className="lg" src={(unidad && logoDeUnidad(unidad)) || insignia} alt="" />

export const DeQuien = ({ unidad }: { unidad: string | null }) => (
  <span className="un">
    <Logo unidad={unidad} />
    {unidad ?? 'Todo el grupo'}
  </span>
)

export const colorDe = (unidad: string | null) => (unidad ? coloresDeUnidad(unidad).fondo : 'var(--marca-burdeo, #5d111c)')

function HojaCalendario({ evento: { fecha, fechaFin, unidad } }: { evento: Evento }) {
  const otro = fechaFin && fechaFin !== fecha
  // Sobre celeste y amarillo el blanco no se lee
  const letra = unidad === 'Guías' || unidad === 'Lobatos' ? '#2e1d15' : '#fff'
  return (
    <span className="hj" style={{ '--c': colorDe(unidad), '--t': letra } as React.CSSProperties} aria-hidden>
      {fecha ? (
        <>
          <b>{Number(fecha.slice(8))}</b>
          <i>{corto(fecha)}</i>
          {otro && (
            <small>
              al {Number(fechaFin.slice(8))}
              {corto(fechaFin) !== corto(fecha) && ` ${corto(fechaFin)}`}
            </small>
          )}
        </>
      ) : (
        <b>?</b>
      )}
    </span>
  )
}

export interface Acciones {
  corregir: (e: Evento) => void
  quitar: (e: Evento) => void
}

interface Props {
  evento: Evento
  hoy: string
  grande?: boolean
  acciones?: Acciones
  children?: React.ReactNode
}

export function FilaEvento({ evento, hoy, grande, acciones, children }: Props) {
  return (
    <div className={grande ? 'evt gr1' : 'evt'}>
      <HojaCalendario evento={evento} />
      <div>
        <b className="q">{evento.nombre}</b>
        <span className="s">
          <DeQuien unidad={evento.unidad} />
        </span>
        <span className="s oc">{cuando(evento, hoy)}</span>
        {children}
        {!yaPaso(evento, hoy) && <span className={evento.fecha ? 'fal' : 'fal sf'}>{faltan(evento, hoy)}</span>}
        {acciones && evento.puedeCorregir && <BotonesEvento evento={evento} {...acciones} />}
      </div>
    </div>
  )
}

export function BotonesEvento({ evento, corregir, quitar }: Acciones & { evento: Evento }) {
  return (
    <span className="acciones">
      <button type="button" aria-label={`Corregir: ${evento.nombre}`} onClick={() => corregir(evento)}>
        Corregir
      </button>
      <button type="button" aria-label={`Quitar: ${evento.nombre}`} onClick={() => quitar(evento)}>
        Quitar
      </button>
    </span>
  )
}
