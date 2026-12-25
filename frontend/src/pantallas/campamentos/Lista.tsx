import { Link } from 'react-router'
import { Barra } from '../../componentes/campamentos/Partes'
import { Dibujo } from '../../componentes/campamentos/Dibujos'
import { Cargando, Fallo } from '../../componentes/Estados'
import Tope from '../../componentes/Tope'
import { cuando, type Resumen } from '../../campamentos'
import { monto } from '../../formato'
import { useAviso } from '../../useAviso'
import { useCarga } from '../../useCarga'

function Tarjeta({ c }: { c: Resumen }) {
  const meta = c.precio * c.beneficiarios + c.precioApoderado * c.apoderados
  return (
    <Link className="c-caja" to={`/campamentos/${c.id}`}>
      <Dibujo tipo="carpa" />
      <h2>{c.nombre}</h2>
      {c.anulado ? (
        <p className="c-s">Anulado</p>
      ) : (
        <>
          <p>{cuando(c)}</p>
          <p>
            Han pagado <b>{monto(c.juntado)}</b> de {monto(meta)}.
          </p>
          <Barra va={c.juntado} de={meta} />
        </>
      )}
    </Link>
  )
}

export default function Lista() {
  const { datos, error, reintentar } = useCarga<Resumen[]>('/api/campamentos')
  const [aviso] = useAviso()
  const vigentes = datos?.filter((c) => !c.anulado) ?? []
  const anulados = datos?.filter((c) => c.anulado) ?? []
  const crear = (
    <Link className="c-btn" to="/campamentos/nuevo">
      Crear campamento
    </Link>
  )

  return (
    <>
      <Tope titulo="Campamentos" aviso={aviso}>
        <div className="cam">{crear}</div>
      </Tope>
      <div className="cam">
        {error ? (
          <Fallo mensaje={error} reintentar={reintentar} />
        ) : !datos ? (
          <Cargando />
        ) : (
          <>
            {vigentes.length ? (
              <div className="c-lista">
                {vigentes.map((c) => (
                  <Tarjeta key={c.id} c={c} />
                ))}
              </div>
            ) : (
              <p className="c-caja">Todavía no hay campamentos. Toca “Crear campamento” para armar el primero.</p>
            )}
            {anulados.length > 0 && (
              <details className="c-sec">
                <summary>Campamentos anulados ({anulados.length})</summary>
                <div className="c-lista">
                  {anulados.map((c) => (
                    <Tarjeta key={c.id} c={c} />
                  ))}
                </div>
              </details>
            )}
          </>
        )}
      </div>
    </>
  )
}
