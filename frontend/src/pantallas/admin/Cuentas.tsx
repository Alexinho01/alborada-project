import { useState } from 'react'
import { Link } from 'react-router'
import { Button } from '@astryxdesign/core/Button'
import { TextInput } from '@astryxdesign/core/TextInput'
import { Cargando, Fallo } from '../../componentes/Estados'
import LogoUnidad from '../../componentes/LogoUnidad'
import Tope from '../../componentes/Tope'
import { estados, grupos, type Cuenta } from '../../cuentas'
import { celular } from '../../formato'
import { sinTildes } from '../../palabras'
import { nombreRol } from '../../tipos'
import { useCarga } from '../../useCarga'
import '../../dirigentes.css'
import '../../admin.css'

const filtrosDeEstado = [
  ['SIN_CONTRASENA', 'Falta crear su contraseña'],
  ['DESACTIVADA', 'Desactivadas'],
] as const

function Lista({ cuentas }: { cuentas: Cuenta[] }) {
  const [grupo, setGrupo] = useState('Todas')
  const [estado, setEstado] = useState('')
  const [buscado, setBuscado] = useState('')
  const es = grupos.find(([t]) => t === grupo)?.[1] ?? (() => true)
  const busca = sinTildes(buscado.trim())
  const fuera = (c: Cuenta) => Number(c.estado === 'DESACTIVADA')
  const visibles = cuentas
    .filter((c) => es(c) && (!estado || c.estado === estado) && sinTildes(`${c.nombre} ${c.correo ?? ''} ${c.telefono ?? ''} ${c.telefono ? celular(c.telefono) : ''}`).includes(busca))
    .sort((a, b) => fuera(a) - fuera(b) || a.nombre.localeCompare(b.nombre, 'es'))

  return (
    <>
      <div className="tabs" role="group" aria-label="Qué cuentas ver">
        {['Todas', ...grupos.map(([t]) => t)].map((t) => (
          <button key={t} type="button" aria-pressed={grupo === t} onClick={() => setGrupo(t)}>
            {t}
          </button>
        ))}
      </div>
      <section className="caja">
        <div className="filtros">
          <div className="buscar">
            <TextInput label="Buscar por nombre, correo o teléfono" value={buscado} onChange={setBuscado} autoComplete="off" />
          </div>
          <div className="acc">
            {filtrosDeEstado.map(([valor, texto]) => (
              <button key={valor} type="button" className="fil" aria-pressed={estado === valor} onClick={() => setEstado(estado === valor ? '' : valor)}>
                {texto} ({cuentas.filter((c) => c.estado === valor).length})
              </button>
            ))}
          </div>
        </div>
        <p className="solo-lector" role="status">
          {busca ? `${visibles.length} cuentas encontradas` : ''}
        </p>
        {visibles.length ? (
          <table className="tabla tcu">
            <thead>
              <tr>
                {['Nombre', 'Roles', 'Unidad', 'Entra con', 'Estado'].map((t) => (
                  <th key={t} scope="col">
                    {t}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {visibles.map((c) => (
                <tr key={c.id} className={c.estado === 'DESACTIVADA' ? 'off' : undefined}>
                  <td className="a">
                    <Link className="lk0" to={`/cuentas/${c.id}`}>
                      <b>{c.nombre}</b>
                    </Link>
                  </td>
                  <td data-l="Roles">
                    <span className="rs">
                      {c.roles.map((r) => (
                        <span key={r} className="et">
                          {nombreRol[r] ?? r}
                        </span>
                      ))}
                    </span>
                  </td>
                  <td data-l="Unidad">
                    {c.unidad && (
                      <span className="un">
                        <LogoUnidad unidad={c.unidad} />
                        {c.unidad}
                      </span>
                    )}
                  </td>
                  <td data-l="Entra con" className="s">
                    <span>{c.correo ?? (c.telefono && celular(c.telefono))}</span>
                  </td>
                  <td data-l="Estado">
                    <span className={estados[c.estado].clase}>{estados[c.estado].texto}</span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <p>No hay cuentas con esos datos.</p>
        )}
      </section>
    </>
  )
}

export default function Cuentas() {
  const { datos, error, reintentar } = useCarga<Cuenta[]>('/api/usuarios')
  return (
    <>
      <Tope titulo="Cuentas" detalle={datos && `${datos.filter((c) => c.estado !== 'DESACTIVADA').length} activas`}>
        <Button variant="primary" label="Crear cuenta" href="/cuentas/nueva" />
      </Tope>
      {error ? <Fallo mensaje={error} reintentar={reintentar} /> : !datos ? <Cargando /> : <Lista cuentas={datos} />}
    </>
  )
}
