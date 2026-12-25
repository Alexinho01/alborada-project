import { useNavigate } from 'react-router'
import { Button } from '@astryxdesign/core/Button'
import { Link } from '@astryxdesign/core/Link'
import ConPersonas from '../componentes/ConPersonas'
import Franja from '../componentes/Franja'
import { useApoderado } from '../componentes/MarcoApoderado'
import { Persona } from '../componentes/TablaCuotas'
import { nombreRol } from '../tipos'

export default function PerfilAncho() {
  const { sesion, credencial, elegir } = useApoderado()
  const irA = useNavigate()

  function miCredencial() {
    if (credencial.error) return 'No pudimos revisarla'
    if (!credencial.datos) return 'Cargando'
    return credencial.datos.some((d) => d.estado === 'PENDIENTE') ? 'Tienes una por pagar' : 'No tienes una por pagar'
  }

  const datos = [
    ['Teléfono', sesion.telefono],
    ['Correo', sesion.correo],
    ['Rol', sesion.roles.length > 1 ? nombreRol[sesion.rol] : null],
  ]

  return (
    <>
      <Franja titulo={sesion.nombre} pestana="Mi perfil" />
      <div className="pc-sec pc-dos">
        <section>
          <div className="pc-cab">
            <h2>Mis datos</h2>
            <Button variant="secondary" label="Corregir mis datos" href="/perfil/datos" />
          </div>
          <dl className="pc-lista">
            {datos.map(
              ([nombre, valor]) =>
                valor && (
                  <div key={nombre}>
                    <dt className="pc-nota">{nombre}</dt>
                    <dd>{valor}</dd>
                  </div>
                ),
            )}
            <div>
              <dt className="pc-nota">Mi credencial</dt>
              <dd>
                {miCredencial()}
                {(credencial.error || !!credencial.datos?.length) && <Link href="/mi-credencial">Ver mi credencial</Link>}
              </dd>
            </div>
          </dl>
        </section>
        <section>
          <div className="pc-cab">
            <h2>Mis beneficiarios</h2>
          </div>
          <ConPersonas>
            {(_, todas) => (
              <ul className="pc-lista">
                {todas.map((p) => (
                  <li key={p.id} className="pc-centrado">
                    <span>
                      <Persona persona={p} />
                    </span>
                    <Button
                      variant="ghost"
                      className="pc-subrayado"
                      label={`Ver pagos de ${p.nombre}`}
                      onClick={() => {
                        elegir(p.id)
                        irA('/pagos')
                      }}
                    >
                      Ver pagos
                    </Button>
                  </li>
                ))}
              </ul>
            )}
          </ConPersonas>
        </section>
      </div>
    </>
  )
}
