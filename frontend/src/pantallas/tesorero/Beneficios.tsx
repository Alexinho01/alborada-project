import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { Button } from '@astryxdesign/core/Button'
import { api } from '../../api'
import { cuantasObligatorias, type Beneficio, type Saldo } from '../../beneficios'
import { Cargando, Fallo } from '../../componentes/Estados'
import Dia from '../../componentes/tesorero/Dia'
import DialogoMotivo from '../../componentes/tesorero/DialogoMotivo'
import { NombreUnidad } from '../../componentes/tesorero/Planilla'
import Saldos from '../../componentes/tesorero/Saldos'
import Tope from '../../componentes/Tope'
import { monto } from '../../formato'
import { pedirBeneficios } from '../../pedirCobros'
import { sumar } from '../../planilla'
import { useAviso } from '../../useAviso'
import { useCarga } from '../../useCarga'

function Fila({ b, anular }: { b: Beneficio; anular: () => void }) {
  return (
    <tr className={b.anulado ? 'tachado' : undefined}>
      <td className="q">
        <Dia iso={b.vence} />
      </td>
      <th scope="row" className="a">
        <b>{b.nombre}</b>
        <span className="s">
          {b.anulado ? 'Anulado' : `${monto(b.valorVenta)} cada una, ${cuantasObligatorias(b.obligatorias)}`}
        </span>
      </th>
      <td className="s">{b.unidad ? <NombreUnidad nombre={b.unidad} /> : 'Todo el grupo'}</td>
      <td className="progreso">
        {b.anulado ? null : b.obligatorias ? (
          <>
            {b.pagaron} de {b.personas}
            <div className="pg" aria-hidden>
              <i style={{ width: `${b.personas ? (b.pagaron / b.personas) * 100 : 0}%` }} />
            </div>
          </>
        ) : (
          <span className="s">Todo va a saldos</span>
        )}
      </td>
      <td className="r al-grupo">
        <b>{monto(b.alGrupo)}</b>
      </td>
      <td className="r a-saldos">
        <b>{monto(b.aSaldos)}</b>
      </td>
      <td>
        {!b.anulado && (
          <span className="acc">
            <Button className="borde" label="Anotar ventas" aria-label={`Anotar ventas de ${b.nombre}`} href={`/beneficios/${b.id}`} />
            <Link className="lk" to={`/beneficios/${b.id}/corregir`} aria-label={`Corregir ${b.nombre}`}>
              Corregir
            </Link>
            <button type="button" className="lk" onClick={anular} aria-label={`Anular ${b.nombre}`}>
              Anular
            </button>
          </span>
        )}
      </td>
    </tr>
  )
}

export default function Beneficios() {
  const [parametros, setParametros] = useSearchParams()
  const enSaldos = parametros.get('ver') === 'saldos'
  const beneficios = useCarga(pedirBeneficios)
  const saldos = useCarga<Saldo[]>('/api/saldos')
  const [aviso, setAviso] = useAviso()
  const [anulando, setAnulando] = useState<Beneficio>()
  const { datos, error, reintentar } = beneficios

  return (
    <>
      <Tope titulo="Beneficios" detalle="Rifas, platos únicos y lotas del comité" aviso={aviso}>
        <Button variant="primary" label="Nuevo beneficio" href="/beneficios/nuevo" />
      </Tope>
      <div className="filtros">
        <div className="tabs" role="group" aria-label="Elegir qué ver">
          <button type="button" aria-pressed={!enSaldos} onClick={() => setParametros({}, { replace: true })}>
            Ventas
          </button>
          <button type="button" aria-pressed={enSaldos} onClick={() => setParametros({ ver: 'saldos' }, { replace: true })}>
            Saldos{saldos.datos && ` (${monto(sumar(saldos.datos.map((s) => s.saldo)))})`}
          </button>
        </div>
      </div>
      {enSaldos ? (
        <Saldos datos={saldos.datos} error={saldos.error} reintentar={saldos.reintentar} />
      ) : (
        <section className="caja">
          {error ? (
            <Fallo mensaje={error} reintentar={reintentar} />
          ) : !datos ? (
            <Cargando />
          ) : !datos.length ? (
            <p>Todavía no hay beneficios.</p>
          ) : (
            <table className="tabla tc tb">
              <thead>
                <tr>
                  <th scope="col">Plazo</th>
                  <th scope="col">Beneficio</th>
                  <th scope="col">Para</th>
                  <th scope="col">Pagaron lo obligatorio</th>
                  <th scope="col" className="r">
                    Al grupo
                  </th>
                  <th scope="col" className="r">
                    A saldos
                  </th>
                  <th scope="col">
                    <span className="solo-lector">Acciones</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {datos.map((b) => (
                  <Fila key={b.id} b={b} anular={() => setAnulando(b)} />
                ))}
              </tbody>
            </table>
          )}
        </section>
      )}
      {anulando && (
        <DialogoMotivo
          titulo="¿Anular este beneficio?"
          texto={anulando.obligatorias ? `${anulando.nombre}. Lo obligatorio dejará de cobrarse.` : `${anulando.nombre}. Sale de la lista y queda en el registro de cambios.`}
          accion="Anular"
          enviar={async (motivo) => {
            await api('POST', `/api/beneficios/${anulando.id}/anular`, { motivo })
            setAviso('Beneficio anulado.')
            reintentar()
          }}
          cerrar={() => setAnulando(undefined)}
        />
      )}
    </>
  )
}
