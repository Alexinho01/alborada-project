import { Link } from 'react-router'
import { mes as mesLargo, mesCorto, monto } from '../../formato'
import { clave, deudasDe, pagado, sumar, type DeudaPlanilla, type Persona, type Planilla as Datos } from '../../planilla'
import LogoUnidad from '../LogoUnidad'

export const SIN_UNIDAD = 'Apoderados'

const miles = (n: number) => (n ? n.toLocaleString('es-CL') : '–')

export function NombreUnidad({ nombre }: { nombre: string }) {
  return (
    <>
      {nombre !== SIN_UNIDAD && <LogoUnidad unidad={nombre} />}
      {nombre}
    </>
  )
}

const marcas = { EFECTIVO: ['ef', 'Efec.'], TRANSFERENCIA: ['tr', 'Transf.'], SALDO: ['sa', 'Saldo'] }

function Celda({ deuda, persona, que }: { deuda: DeudaPlanilla | undefined; persona: Persona; que: string }) {
  if (!deuda) return <span className="ce no" role="img" aria-label="Sin cobro">–</span>
  if (deuda.estado === 'PAGADO') {
    const [clase, corto] = marcas[deuda.medio ?? 'TRANSFERENCIA']
    return (
      <span className={`ce ${clase}`}>
        {deuda.monto.toLocaleString('es-CL')}
        <small>{corto}</small>
      </span>
    )
  }
  if (deuda.estado === 'VENCIDA') return <span className="ce no">Vencida</span>
  if (deuda.estado === 'PERDONADA') return <span className="ce pe">Perdonada</span>
  return (
    <Link className={`ce ${deuda.atrasada ? 'de' : 'pp'}`} to={`/pagos/registrar?${clave(persona)}&deuda=${deuda.id}`} aria-label={`${deuda.atrasada ? 'Debe' : 'Falta'}: registrar el pago de ${que}, ${persona.nombre}`}>
      {deuda.atrasada ? 'Debe' : 'Falta'}
    </Link>
  )
}

interface Props {
  datos: Datos
  grupos: { nombre: string; personas: Persona[] }[]
  cobros: Datos['cobros']
  // Sin totales cuando se busca o se ven solo los atrasados
  totales: boolean
  // Fila final con todo el grupo
  general: boolean
  // El administrador abre la ficha del beneficiario
  fichas: boolean
}

export default function Planilla({ datos, grupos, cobros, totales, general, fichas }: Props) {
  const meses = Array.from({ length: 12 }, (_, i) => `${datos.anio}-${String(i + 1).padStart(2, '0')}`)
  const columnas = meses.length + cobros.length + 6
  const credencial = (d: DeudaPlanilla) => d.tipo === 'REGISTRO'
  const cuota = (d: DeudaPlanilla) => d.tipo === 'CUOTA_MENSUAL'

  const total = (titulo: string, personas: Persona[], clase: string) => {
    const deudas = deudasDe(personas)
    const atrasado = sumar(personas.map((p) => p.atrasado))
    return (
      <tr className={clase}>
        <td className="vac" />
        <th scope="row">{titulo}</th>
        <td data-l="Cred.">{miles(pagado(deudas.filter(credencial)))}</td>
        {meses.map((m) => {
          const delMes = deudas.filter((d) => cuota(d) && d.mes === m)
          return (
            <td key={m} className={delMes.length ? undefined : 'vac'} data-l={mesCorto(m)}>
              {miles(pagado(delMes))}
            </td>
          )
        })}
        <td className="r" data-l="Cuotas">
          <b>{monto(pagado(deudas.filter(cuota)))}</b>
        </td>
        <td className="r" data-l="Atrasado">
          <b className={atrasado ? 'rojo' : undefined}>{monto(atrasado)}</b>
        </td>
        <td className="r" data-l="Saldo">
          <b>{monto(sumar(personas.map((p) => p.saldo)))}</b>
        </td>
        {cobros.map((c) => (
          <td key={c.id} data-l={c.motivo}>
            {miles(pagado(deudas.filter((d) => d.cobroId === c.id)))}
          </td>
        ))}
      </tr>
    )
  }

  return (
    <div className="scroll" role="region" aria-label="Planilla" tabIndex={0}>
      <table className="planilla">
        <thead>
          <tr>
            <th scope="col">N°</th>
            <th scope="col">Nombre</th>
            <th scope="col">Cred.</th>
            {meses.map((m) => (
              <th key={m} scope="col" abbr={mesLargo(m)}>
                {mesCorto(m)}
              </th>
            ))}
            <th scope="col" className="r">
              Cuotas
            </th>
            <th scope="col" className="r">
              Atrasado
            </th>
            <th scope="col" className="r">
              Saldo
            </th>
            {cobros.map((c) => (
              <th key={c.id} scope="col" className="cb">
                {c.motivo}
              </th>
            ))}
          </tr>
        </thead>
        {grupos.map((g) => (
          <tbody key={g.nombre}>
            <tr className="uni">
              <th colSpan={columnas} scope="rowgroup">
                <NombreUnidad nombre={g.nombre} />
              </th>
            </tr>
            {g.personas.map((p, i) => (
              <tr className="per" key={clave(p)}>
                <td className="s nn">{i + 1}</td>
                <th scope="row">
                  <Link to={`/pagos/registrar?${clave(p)}`} aria-label={`Registrar pago de ${p.nombre}`}>
                    {p.nombre}
                  </Link>
                  {(p.tipo !== 'BENEFICIARIO' || !p.activo) && <span className="s rl">{p.tipo === 'DIRIGENTE' ? 'Dirigente' : p.tipo === 'APODERADO' ? 'Apoderado' : 'Inactivo'}</span>}
                  {!fichas && p.tipo === 'BENEFICIARIO' && p.beneficiarioId && (
                    <Link className="lk s" to={`/beneficiarios/${p.beneficiarioId}/cambios`} aria-label={`${p.activo ? 'Receso o retiro' : 'Vuelta'} de ${p.nombre}`}>
                      {p.activo ? 'Receso o retiro' : 'Vuelta'}
                    </Link>
                  )}
                  {fichas && p.tipo === 'BENEFICIARIO' && p.beneficiarioId && (
                    <Link className="lk s" to={`/beneficiarios/${p.beneficiarioId}`} aria-label={`Ficha de ${p.nombre}`}>
                      Ficha
                    </Link>
                  )}
                </th>
                <td data-l="Cred.">
                  <Celda deuda={p.deudas.find(credencial)} persona={p} que="la credencial" />
                </td>
                {meses.map((m) => (
                  <td key={m} data-l={mesCorto(m)}>
                    <Celda deuda={p.deudas.find((d) => cuota(d) && d.mes === m)} persona={p} que={`la cuota de ${mesLargo(m)}`} />
                  </td>
                ))}
                <td className="r" data-l="Cuotas">
                  {p.tipo === 'BENEFICIARIO' ? <b>{monto(pagado(p.deudas.filter(cuota)))}</b> : <span className="s">–</span>}
                </td>
                <td className="r" data-l="Atrasado">
                  {p.tipo === 'BENEFICIARIO' || p.atrasado ? <b className={p.atrasado ? 'rojo' : undefined}>{monto(p.atrasado)}</b> : <span className="s">–</span>}
                </td>
                <td className="r" data-l="Saldo">
                  {p.beneficiarioId ? <b>{monto(p.saldo)}</b> : <span className="s">–</span>}
                </td>
                {cobros.map((c) => (
                  <td key={c.id} data-l={c.motivo}>
                    <Celda deuda={p.deudas.find((d) => d.cobroId === c.id)} persona={p} que={c.motivo} />
                  </td>
                ))}
              </tr>
            ))}
            {totales && total(`Total ${g.nombre}`, g.personas, 'tot')}
          </tbody>
        ))}
        {general && <tbody>{total('Total', datos.personas, 'tot fin')}</tbody>}
      </table>
    </div>
  )
}
