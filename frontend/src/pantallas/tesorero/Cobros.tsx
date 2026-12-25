import { useState } from 'react'
import { Link } from 'react-router'
import { Button } from '@astryxdesign/core/Button'
import { api } from '../../api'
import { Cargando, Fallo } from '../../componentes/Estados'
import Dia from '../../componentes/tesorero/Dia'
import DialogoMotivo from '../../componentes/tesorero/DialogoMotivo'
import { NombreUnidad } from '../../componentes/tesorero/Planilla'
import Tope from '../../componentes/Tope'
import { hoyEnChile, monto } from '../../formato'
import { pedirCobros } from '../../pedirCobros'
import type { Cobro } from '../../planilla'
import { useAviso } from '../../useAviso'
import { useCarga } from '../../useCarga'

export default function Cobros() {
  const { datos: todos, error, reintentar } = useCarga(pedirCobros)
  // Los beneficios se ven en su sección
  const datos = todos?.filter((c) => !c.beneficio)
  const [aviso, setAviso] = useAviso()
  const [anulando, setAnulando] = useState<Cobro>()
  const hoy = hoyEnChile()

  return (
    <>
      <Tope titulo="Cobros extraordinarios" pestana="Cobros" detalle="Lo que no es cuota ni credencial" aviso={aviso}>
        <Button variant="primary" label="Nuevo cobro" href="/cobros/nuevo" />
      </Tope>
      <section className="caja">
        {error ? (
          <Fallo mensaje={error} reintentar={reintentar} />
        ) : !datos ? (
          <Cargando />
        ) : !datos.length ? (
          <p>Todavía no hay cobros.</p>
        ) : (
          <table className="tabla tc">
            <thead>
              <tr>
                <th scope="col">Plazo</th>
                <th scope="col">Cobro</th>
                <th scope="col">Para</th>
                <th scope="col">Avance</th>
                <th scope="col" className="r">
                  Monto
                </th>
                <th scope="col">
                  <span className="solo-lector">Acciones</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {datos.map((c) => {
                const atrasados = !c.anulado && c.vence < hoy ? c.deudas - c.pagadas : 0
                return (
                  <tr key={c.id} className={c.anulado ? 'tachado' : undefined}>
                    <td className="q">
                      <Dia iso={c.vence} />
                    </td>
                    <th scope="row" className="a">
                      <b>{c.motivo}</b>
                      {c.anulado ? <span className="s">Anulado</span> : atrasados > 0 && <span className="rojo">{atrasados} {atrasados > 1 ? 'atrasados' : 'atrasado'}</span>}
                    </th>
                    <td className="s iz">{c.unidad ? <NombreUnidad nombre={c.unidad} /> : 'Todo el grupo'}</td>
                    <td className="avance">
                      {!c.anulado && (
                        <>
                          {c.pagadas} de {c.deudas} pagaron
                          <div className="pg" aria-hidden>
                            <i style={{ width: `${c.deudas ? (c.pagadas / c.deudas) * 100 : 0}%` }} />
                          </div>
                        </>
                      )}
                    </td>
                    <td className="r mto">
                      <b>{monto(c.monto)}</b>
                    </td>
                    <td>
                      {!c.anulado && (
                        <span className="acc">
                          {c.campamento ? (
                            <Link className="lk" to={`/campamentos/${c.id}`} aria-label={`Ver el campamento ${c.motivo}`}>
                              Ver campamento
                            </Link>
                          ) : (
                            <>
                              <Link className="lk" to={`/cobros/${c.id}/corregir`} aria-label={`Corregir ${c.motivo}`}>
                                Corregir
                              </Link>
                              <button type="button" className="lk" onClick={() => setAnulando(c)} aria-label={`Anular ${c.motivo}`}>
                                Anular
                              </button>
                            </>
                          )}
                        </span>
                      )}
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        )}
      </section>
      {anulando && (
        <DialogoMotivo
          titulo="¿Anular este cobro?"
          texto={`${anulando.motivo}, ${monto(anulando.monto)} por persona. Dejará de cobrarse.`}
          accion="Anular"
          enviar={async (motivo) => {
            await api('POST', `/api/cobros/${anulando.id}/anular`, { motivo })
            setAviso('Cobro anulado.')
            reintentar()
          }}
          cerrar={() => setAnulando(undefined)}
        />
      )}
    </>
  )
}
