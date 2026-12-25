import { useState } from 'react'
import { Link } from 'react-router'
import { Cargando, Fallo } from '../../componentes/Estados'
import LogoUnidad from '../../componentes/LogoUnidad'
import Tope from '../../componentes/Tope'
import { cuantos, deGrupo, type Atrasado } from '../../dirigentes'
import { fechaBreve, hoyEnChile, monto } from '../../formato'
import { unidades } from '../../tema/unidades'
import { falta } from '../../resumen'
import type { Sesion } from '../../tipos'
import { useCarga } from '../../useCarga'
import '../../dirigentes.css'

export default function Atrasados({ sesion }: { sesion: Sesion }) {
  const { datos, error, reintentar } = useCarga<Atrasado[]>('/api/atrasados')
  const [uni, setUni] = useState('')
  const [abierto, setAbierto] = useState<number>()
  const grupo = deGrupo(sesion.rol)
  const anio = hoyEnChile().slice(0, 4)
  const lista = (datos ?? []).filter((a) => !uni || a.unidad === uni)

  return (
    <>
      <Tope titulo="Atrasados" detalle="Quienes tienen un plazo vencido, de mayor a menor" />
      {grupo && (
        <div className="hojas" role="group" aria-label="Elegir unidad">
          {['', ...unidades].map((u) => (
            <button key={u} type="button" aria-pressed={uni === u} onClick={() => setUni(u)}>
              {u && <LogoUnidad unidad={u} />}
              {u || 'Todos'}
            </button>
          ))}
        </div>
      )}
      <section className={grupo ? 'caja plan' : 'caja'}>
        {error ? (
          <Fallo mensaje={error} reintentar={reintentar} />
        ) : !datos ? (
          <Cargando />
        ) : !lista.length ? (
          <p>Nadie está atrasado.</p>
        ) : (
          <>
            <p style={{ marginBottom: 10 }}>
              <b className="n" style={{ fontSize: 26 }}>{monto(lista.reduce((s, a) => s + a.total, 0))}</b>{' '}
              <span className="s">entre {cuantos(lista.length, 'beneficiario')}</span>
            </p>
            {lista.map((a) => (
              <div key={a.beneficiarioId}>
                <button type="button" className="pers" aria-expanded={abierto === a.beneficiarioId} onClick={() => setAbierto(abierto === a.beneficiarioId ? undefined : a.beneficiarioId)}>
                  <span>
                    <b>{a.nombre}</b>
                    <span className="s">
                      {grupo && `${a.unidad}, `}
                      {cuantos(a.deudas.length, 'cobro')}
                    </span>
                  </span>
                  <b className="rojo">{monto(a.total)}</b>
                </button>
                {abierto === a.beneficiarioId && (
                  <div className="movs">
                    {a.deudas.map((d) => (
                      <div key={d.id} className="li">
                        <span>
                          {d.motivo}
                          <span className="s">Plazo: {fechaBreve(d.vence, anio)}</span>
                        </span>
                        <b>{monto(falta(d))}</b>
                      </div>
                    ))}
                    <div className="li">
                      <Link className="lk" to={`/beneficiarios/${a.beneficiarioId}`}>Ver a {a.nombre.split(' ')[0]} y sus apoderados</Link>
                    </div>
                  </div>
                )}
              </div>
            ))}
          </>
        )}
      </section>
    </>
  )
}
