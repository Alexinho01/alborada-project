import { Link } from 'react-router'
import type { Persona } from '../../dirigentes'
import { celular, rutConPuntos } from '../../formato'

export default function Contactos({ personas }: { personas: Persona[] }) {
  return (
    <table className="tabla tk">
      <thead>
        <tr>
          <th>Nombre</th>
          <th>RUT</th>
          <th>Nacimiento</th>
          <th>Dirección</th>
          <th>Contacto</th>
          <th>Número</th>
        </tr>
      </thead>
      <tbody>
        {personas.map((p) => (
          <tr key={p.id}>
            <td className="a">
              <Link className="lk" to={`/beneficiarios/${p.id}`}>
                <b>{p.nombre}</b>
              </Link>
            </td>
            <td data-l="RUT">{p.rut ? rutConPuntos(p.rut) : 'Faltan datos'}</td>
            <td data-l="Nacimiento">{p.fechaNacimiento?.split('-').reverse().join('-') ?? 'Faltan datos'}</td>
            <td data-l="Dirección">{p.direccion ?? 'Sin dirección'}</td>
            <td data-l="Contacto">{p.contacto?.nombre ?? 'Sin contacto'}</td>
            <td data-l="Número">
              {p.contacto ? (
                <a className="lk" href={`tel:${p.contacto.telefono}`} aria-label={`Llamar a ${p.contacto.nombre}, ${celular(p.contacto.telefono)}`}>
                  {celular(p.contacto.telefono)}
                </a>
              ) : (
                'Sin número'
              )}
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}
