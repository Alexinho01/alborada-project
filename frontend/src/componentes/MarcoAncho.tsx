import { useEffect } from 'react'
import { Link } from 'react-router'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { DropdownMenu, DropdownMenuRadioGroup, DropdownMenuRadioItem } from '@astryxdesign/core/DropdownMenu'
import { Icon } from '@astryxdesign/core/Icon'
import { MediaTheme } from '@astryxdesign/core/theme'
import insignia from '../tema/insignia.png'
import { nombreRol, type Sesion } from '../tipos'
import { useCuenta } from '../useCuenta'
import '../pc.css'

interface Props {
  sesion: Sesion
  cambiar: (sesion: Sesion | null) => void
  actual: string
  paginas: { ruta: string; nombre: string }[]
  // El apoderado no lo necesita; los demás roles sí
  conRol?: boolean
  children: React.ReactNode
}

export default function MarcoAncho({ sesion, cambiar, actual, paginas, conRol, children }: Props) {
  const { error, cambiarRol, salir } = useCuenta(cambiar)
  const quien = conRol ? (
    <span>
      {sesion.nombre}
      <span className="pc-rol">{nombreRol[sesion.rol]}</span>
    </span>
  ) : (
    sesion.nombre
  )

  useEffect(() => {
    scrollTo(0, 0)
  }, [actual])

  return (
    <div className="pc">
      <a className="pc-saltar" href="#contenido">
        Saltar al contenido
      </a>
      <MediaTheme mode="dark">
        <header className="pc-barra">
          <span className="pc-marca">
            <img src={insignia} alt="" width={62} height={51} />
            Alborada
          </span>
          <nav aria-label="Menú">
            {paginas.map((p) => (
              <Link key={p.ruta} to={p.ruta} aria-current={p.ruta === actual ? 'page' : undefined}>
                {p.nombre}
              </Link>
            ))}
          </nav>
          {sesion.roles.length > 1 ? (
            <DropdownMenu
              renderTrigger={(props) => (
                <MediaTheme mode="dark">
                  <Button {...props} variant="ghost" label={`${sesion.nombre}${conRol ? `, ${nombreRol[sesion.rol]}` : ''}. Cambiar de rol`} endContent={<Icon icon="chevronDown" size="sm" />}>
                    {quien}
                  </Button>
                </MediaTheme>
              )}
            >
              <DropdownMenuRadioGroup label="Cambiar de rol" value={sesion.rol} onChange={(rol) => rol !== sesion.rol && cambiarRol(rol)}>
                {sesion.roles.map((rol) => (
                  <DropdownMenuRadioItem key={rol} value={rol} label={nombreRol[rol]} />
                ))}
              </DropdownMenuRadioGroup>
            </DropdownMenu>
          ) : (
            <span className="pc-nombre">{quien}</span>
          )}
          <Button variant="ghost" label="Salir" onClick={salir} />
        </header>
      </MediaTheme>
      <main id="contenido" tabIndex={-1}>
        {error && (
          <div className="pc-sec">
            <Banner status="error" title={error} />
          </div>
        )}
        {children}
      </main>
      <footer className="pc-pie">
        <span>Grupo Guías y Scouts Alborada, San Antonio. Desde 1974.</span>
        <a href="https://www.ggsalborada.cl">www.ggsalborada.cl</a>
        <span>@ggs.alborada</span>
      </footer>
    </div>
  )
}
