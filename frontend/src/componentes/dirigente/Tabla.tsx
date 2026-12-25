import { Link } from 'react-router'
import { colorPatrulla, porObjetivos, type Lista, type Persona } from '../../dirigentes'
import { diaMesAnio, monto, rutConPuntos } from '../../formato'

const Si = ({ si, texto = 'Sí' }: { si: boolean; texto?: string }) => <span className={si ? 'ce tr' : 'ce pp'}>{si ? texto : 'Falta'}</span>
const Raya = () => <span className="ce no">–</span>
export const Patrulla = ({ patrulla }: { patrulla: NonNullable<Persona['patrulla']> }) => (
  <span className="et" style={{ background: colorPatrulla(patrulla.color), color: 'light-dark(#2e1d15, #fff)' }}>{patrulla.nombre}</span>
)

interface Props {
  personas: Persona[]
  cobros: Lista['cobros']
  conUnidad: boolean
  conMontos: boolean
}

export default function Tabla({ personas, cobros, conUnidad, conMontos }: Props) {
  const conPatrulla = personas.some((p) => p.patrulla)
  const columnas = cobros.filter((c) => personas.some((p) => p.pagos.some((x) => x.cobroId === c.id)))

  return (
    <>
      <div className="scroll" tabIndex={0} role="region" aria-label="Lista de beneficiarios">
        <table className="hoja">
          <thead>
            <tr>
              <th className="nn">N°</th>
              <th>Nombre</th>
              {conUnidad && <th>Unidad</th>}
              {conPatrulla && <th>Patrulla</th>}
              <th>RUT</th>
              <th>Nacimiento</th>
              <th>Edad</th>
              <th>Cred.</th>
              {columnas.map((c) => (
                <th key={c.id} className="cb">
                  {c.motivo} {c.monto !== null && monto(c.monto)}
                </th>
              ))}
              <th className="cb">Etapa actual</th>
              <th className="cb">Le corresponde</th>
              <th className="cb">Ficha médica</th>
              <th className="cb">Autoriza imagen</th>
              {conMontos && <th className="r">Atrasado</th>}
            </tr>
          </thead>
          <tbody>
            {personas.map((p, i) => {
              const distinta = !!p.etapaCorresponde && p.etapa !== p.etapaCorresponde
              return (
                <tr key={p.id} className="per" style={p.patrulla ? ({ '--pa': colorPatrulla(p.patrulla.color) } as React.CSSProperties) : undefined}>
                  <td className="s nn">{i + 1}</td>
                  <th scope="row">
                    <Link to={`/beneficiarios/${p.id}`}>{p.nombre}</Link>
                    {(!p.rut || !p.fechaNacimiento) && <span className="et">Faltan datos</span>}
                  </th>
                  {conUnidad && <td data-l="Unidad">{p.unidad}</td>}
                  {conPatrulla && <td data-l="Patrulla">{p.patrulla ? <Patrulla patrulla={p.patrulla} /> : <Raya />}</td>}
                  <td className="ap" data-l="RUT">{p.rut ? rutConPuntos(p.rut) : <Raya />}</td>
                  <td data-l="Nacimiento">{p.fechaNacimiento ? diaMesAnio(p.fechaNacimiento) : <Raya />}</td>
                  <td data-l="Edad">{p.edad ?? <Raya />}</td>
                  <td data-l="Credencial">
                    <Si si={p.credencialPagada} />
                  </td>
                  {columnas.map((c) => {
                    const pagado = p.pagos.find((x) => x.cobroId === c.id)?.pagado
                    return (
                      <td key={c.id} data-l={c.motivo}>
                        {pagado === undefined || pagado === null ? <Raya /> : <Si si={pagado} texto="Pagó" />}
                      </td>
                    )
                  })}
                  <td data-l="Etapa actual">{p.etapa ?? 'No tiene'}</td>
                  <td data-l="Le corresponde">
                    {p.etapaCorresponde ? (
                      <b className={distinta ? 'rojo' : undefined}>
                        {p.etapaCorresponde}
                        {distinta && <span className="solo-lector"> (distinta de la actual)</span>}
                      </b>
                    ) : porObjetivos(p.unidad) ? (
                      <span className="s">Por objetivos</span>
                    ) : (
                      <Raya />
                    )}
                  </td>
                  <td data-l="Ficha médica">
                    <Si si={p.fichaMedica} />
                  </td>
                  <td data-l="Autoriza imagen">
                    <Si si={p.autorizaImagen} />
                  </td>
                  {conMontos && (
                    <td className="r" data-l="Atrasado">
                      <b className={p.atrasado ? 'rojo' : undefined}>{monto(p.atrasado ?? 0)}</b>
                    </td>
                  )}
                </tr>
              )
            })}
          </tbody>
        </table>
      </div>
      <p className="s" style={{ marginTop: 12 }}>En rojo: su etapa actual no es la que corresponde a su edad.</p>
    </>
  )
}
