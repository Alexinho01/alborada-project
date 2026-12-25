import { Link } from 'react-router'
import { colorPatrulla, type Asistencia, type Marca, type Persona } from '../../dirigentes'
import { corto } from '../../eventos'
import { fecha } from '../../formato'
import { Equis, Visto } from '../Iconos'

const marcas: Record<Marca | 'SIN', [string, string, React.ReactNode]> = {
  VINO: ['tr', 'Vino', <Visto aria-hidden />],
  FALTO: ['fa', 'Faltó', <Equis aria-hidden />],
  JUSTIFICO: ['ef', 'Justificó', 'J'],
  SIN: ['no', 'Sin actividad', '–'],
}

type Fila = Asistencia['beneficiarios'][number] & { patrulla: Persona['patrulla'] }

interface Props {
  fechas: string[]
  reuniones: Asistencia['reuniones']
  filas: Fila[]
  hoy: string
  // Solo los de la unidad pasan lista
  corrige: boolean
}

export default function TablaAsistencia({ fechas, reuniones, filas, hoy, corrige }: Props) {
  const hubo = new Map(reuniones.map((r) => [r.fecha, r.huboActividad]))
  const diaMes = (f: string) => `${f.slice(8)}-${f.slice(5, 7)}`

  return (
    <>
      <div className="leyenda ley2 s">
        {Object.entries(marcas).map(([clave, [clase, nombre, dibujo]]) => (
          <span key={clave}>
            <i className={`ce ${clase}`} aria-hidden>{dibujo}</i>
            {nombre}
          </span>
        ))}
      </div>
      <div className="scroll" tabIndex={0} role="region" aria-label="Asistencia por sábado">
        <table className="hoja ha">
          <thead>
            <tr>
              <th className="nn">N°</th>
              <th>Nombre</th>
              {fechas.map((f) => {
                const texto = (
                  <>
                    {f.slice(8)}
                    <br />
                    {corto(f)}
                  </>
                )
                return (
                  <th key={f}>
                    {corrige && f <= hoy ? (
                      <Link to={`/asistencia/${f}`} aria-label={`Pasar lista del ${fecha(f)}`}>{texto}</Link>
                    ) : (
                      <span className={f > hoy ? 'futuro' : undefined}>{texto}</span>
                    )}
                  </th>
                )
              })}
              <th className="r">Porcentaje</th>
              <th className="r">Total</th>
            </tr>
          </thead>
          <tbody>
            {filas.map((p, i) => (
              <tr key={p.id} className="per" style={p.patrulla ? ({ '--pa': colorPatrulla(p.patrulla.color) } as React.CSSProperties) : undefined}>
                <td className="s nn">{i + 1}</td>
                <th scope="row">
                  <Link to={`/beneficiarios/${p.id}`}>{p.nombre}</Link>
                  {p.patrulla && <span className="solo-lector">Patrulla {p.patrulla.nombre}</span>}
                </th>
                {fechas.map((f) => {
                  const marca = hubo.get(f) === false ? 'SIN' : p.marcas.find((m) => m.fecha === f)?.marca
                  return (
                    <td key={f} data-l={diaMes(f)}>
                      {marca ? (
                        <span className={`ce ${marcas[marca][0]}`} role="img" aria-label={marcas[marca][1]}>{marcas[marca][2]}</span>
                      ) : (
                        <span className="ce no va" />
                      )}
                    </td>
                  )
                })}
                <td className="r" data-l="Porc.">
                  <b>{p.porcentaje === null ? '–' : `${p.porcentaje} %`}</b>
                </td>
                <td className="r" data-l="Total">
                  <b>{p.total}</b>
                </td>
              </tr>
            ))}
            <tr className="tot">
              <td className="nn" />
              <th scope="row">Vinieron</th>
              {fechas.map((f) => (
                <td key={f} className={hubo.get(f) ? undefined : 'vac'} data-l={diaMes(f)}>
                  {hubo.get(f) ? filas.filter((p) => p.marcas.some((m) => m.fecha === f && m.marca === 'VINO')).length : ''}
                </td>
              ))}
              <td className="vac" />
              <td className="vac" />
            </tr>
          </tbody>
        </table>
      </div>
      <p className="s" style={{ marginTop: 12 }}>
        El porcentaje no cuenta los sábados sin actividad.{corrige && ' Toca una fecha para pasar o corregir la lista.'}
      </p>
    </>
  )
}
