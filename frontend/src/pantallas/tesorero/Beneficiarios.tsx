import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { Button } from '@astryxdesign/core/Button'
import { Selector } from '@astryxdesign/core/Selector'
import { TextInput } from '@astryxdesign/core/TextInput'
import { Cargando, Fallo } from '../../componentes/Estados'
import Credenciales from '../../componentes/tesorero/Credenciales'
import Planilla, { NombreUnidad, SIN_UNIDAD } from '../../componentes/tesorero/Planilla'
import Tope from '../../componentes/Tope'
import { monto } from '../../formato'
import { sumarReparto, type Persona, type Planilla as Datos } from '../../planilla'
import { useAviso } from '../../useAviso'
import { sinTildes } from '../../palabras'
import { useCarga } from '../../useCarga'


// Los dirigentes van al final de su unidad
const delGrupo = (personas: Persona[], nombre: string) =>
  personas.filter((p) => (p.unidad ?? SIN_UNIDAD) === nombre).sort((a, b) => Number(a.tipo !== 'BENEFICIARIO') - Number(b.tipo !== 'BENEFICIARIO'))

function Contenido({ datos, fichas, listo }: { datos: Datos; fichas: boolean; listo: (aviso: string) => void }) {
  const [parametros, setParametros] = useSearchParams()
  const [buscado, setBuscado] = useState('')
  const unidades = datos.reparto.map((r) => r.unidad)
  const pedida = parametros.get('unidad') ?? ''
  const unidad = [...unidades, SIN_UNIDAD].includes(pedida) ? pedida : ''
  const atrasados = parametros.get('atrasados') === '1'

  function cambiar(nombre: string, valor: string) {
    setParametros(
      (p) => {
        if (valor) p.set(nombre, valor)
        else p.delete(nombre)
        return p
      },
      { replace: true },
    )
  }

  const pestanas = (
    <div className="hojas" role="group" aria-label="Elegir unidad">
      {['', ...unidades, SIN_UNIDAD].map((u) => (
        <button key={u} type="button" aria-pressed={unidad === u} onClick={() => cambiar('unidad', u)}>
          {u ? <NombreUnidad nombre={u} /> : 'Todos'}
        </button>
      ))}
    </div>
  )

  if (unidad === SIN_UNIDAD) {
    return (
      <>
        {pestanas}
        <Credenciales personas={delGrupo(datos.personas, SIN_UNIDAD)} temporada={datos.temporada} listo={listo} />
      </>
    )
  }

  const enVista = datos.personas.filter((p) => !unidad || p.unidad === unidad)
  const deben = enVista.filter((p) => p.tipo === 'BENEFICIARIO' && p.atrasado).length
  const busca = sinTildes(buscado.trim())
  const visibles = enVista.filter((p) => (!atrasados || p.atrasado) && sinTildes(p.nombre).includes(busca))
  const grupos = (unidad ? [unidad] : [...unidades, SIN_UNIDAD]).map((nombre) => ({ nombre, personas: delGrupo(visibles, nombre) })).filter((g) => g.personas.length)
  const cobros = datos.cobros.filter((c) => !c.unidad || c.unidad === unidad)
  const todo = !busca && !atrasados
  const reparto = sumarReparto(datos.reparto.filter((r) => !unidad || r.unidad === unidad))

  return (
    <>
      {pestanas}
      <section className="caja plan">
        <div className="filtros">
          <div className="acc">
            <TextInput label="Buscar por nombre" value={buscado} onChange={setBuscado} />
            <Button className="borde solo-atrasados" label={`Solo atrasados (${deben})`} aria-pressed={atrasados} onClick={() => cambiar('atrasados', atrasados ? '' : '1')} />
          </div>
          <div className="leyenda s">
            <span>
              <i className="ce ef" />
              Efectivo
            </span>
            <span>
              <i className="ce tr" />
              Transferencia
            </span>
            <span>
              <i className="ce sa" />
              Saldo
            </span>
            <span>
              <i className="ce de" />
              Debe
            </span>
            <span>
              <i className="ce pe" />
              Perdonada
            </span>
            <span>
              <i className="ce pp" />
              Falta, aún en plazo
            </span>
          </div>
        </div>
        <p className="solo-lector" role="status">
          {busca ? `${visibles.length} personas encontradas` : ''}
        </p>
        {grupos.length ? (
          <Planilla datos={datos} grupos={grupos} cobros={cobros} totales={todo} general={todo && !unidad} fichas={fichas} />
        ) : (
          <p>{busca ? 'No encontramos a nadie con ese nombre.' : atrasados ? 'Nadie tiene pagos atrasados aquí.' : 'Todavía no hay personas aquí.'}</p>
        )}
      </section>
      <section className="rep">
        <h2>Reparto de {unidad || 'todas las unidades'}</h2>
        <div className="caja">
          {[
            ['Total de cuotas', reparto.total],
            ['Grupo', reparto.grupo],
            ['Formación', reparto.formacion],
            [unidad ? 'Unidad' : 'Unidades', reparto.parteUnidad],
          ].map(([titulo, n]) => (
            <div key={titulo}>
              <span className="s">{titulo}</span>
              <p className="n">{monto(Number(n))}</p>
            </div>
          ))}
        </div>
      </section>
    </>
  )
}

export default function Beneficiarios({ fichas }: { fichas: boolean }) {
  const [parametros, setParametros] = useSearchParams()
  const anio = parametros.get('anio')
  const [aviso, setAviso] = useAviso()
  const { datos, error, reintentar } = useCarga<Datos>(anio ? `/api/planilla?anio=${encodeURIComponent(anio)}` : '/api/planilla')

  return (
    <>
      <Tope titulo="Beneficiarios" detalle={datos ? `Cuotas de ${datos.anio}. Toca un nombre o un "Debe" para registrar el pago` : undefined} aviso={aviso}>
        <div className="acc">
          {datos && datos.anios.length > 1 && (
            <Selector
              label="Año"
              isLabelHidden
              options={datos.anios.map((a) => ({ value: String(a), label: String(a) }))}
              value={String(datos.anio)}
              onChange={(v) =>
                v &&
                setParametros(
                  (p) => {
                    p.set('anio', v)
                    return p
                  },
                  { replace: true },
                )
              }
            />
          )}
          {/* El administrador también inscribe */}
          {fichas && <Button variant="secondary" label="Inscribir" href="/beneficiarios/inscribir" />}
          <Button variant="primary" label="Registrar pago" href="/pagos/registrar" />
        </div>
      </Tope>
      {error ? (
        <Fallo mensaje={error} reintentar={reintentar} />
      ) : !datos ? (
        <Cargando />
      ) : (
        <Contenido
          datos={datos}
          fichas={fichas}
          listo={(texto) => {
            setAviso(texto)
            reintentar()
          }}
        />
      )}
    </>
  )
}
