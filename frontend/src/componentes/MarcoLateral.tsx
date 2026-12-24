import { Suspense, useEffect, useState } from 'react'
import { Link, useLocation } from 'react-router'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { Dialog } from '@astryxdesign/core/Dialog'
import { DropdownMenu, DropdownMenuRadioGroup, DropdownMenuRadioItem } from '@astryxdesign/core/DropdownMenu'
import { Icon } from '@astryxdesign/core/Icon'
import { MediaTheme } from '@astryxdesign/core/theme'
import insignia from '../tema/insignia.png'
import { nombreRol, type Sesion } from '../tipos'
import { useComputador } from '../useComputador'
import { useCuenta } from '../useCuenta'
import { Cargando } from './Estados'
import { Ajustes, Boleta, Casa, Credencial, Diario, Entrada, Grupo, Rayas, Tarjeta } from './Iconos'
import { EnLateral } from './Pagina'
import '../tesorero.css'

const paginas = [
  { ruta: '/', nombre: 'Inicio', icono: Casa },
  { ruta: '/noticias', nombre: 'Noticias', icono: Diario },
  { ruta: '/beneficiarios', nombre: 'Beneficiarios', corto: 'Personas', icono: Grupo },
  { ruta: '/pagos', nombre: 'Pagos', icono: Tarjeta },
  { ruta: '/cobros', nombre: 'Cobros', icono: Boleta },
  { ruta: '/beneficios', nombre: 'Beneficios', icono: Entrada },
  { ruta: '/valores', nombre: 'Valores', icono: Ajustes },
]
// En celular caben estas cuatro; lo demás va en Más
const abajo = ['/', '/beneficiarios', '/pagos', '/cobros']
const credencial = { ruta: '/mi-credencial', nombre: 'Mi credencial', icono: Credencial }

interface Props {
  sesion: Sesion
  cambiar: (sesion: Sesion | null) => void
  children: React.ReactNode
}

export default function MarcoLateral({ sesion, cambiar, children }: Props) {
  const { pathname } = useLocation()
  const { error, setError, cambiarRol, salir } = useCuenta(cambiar)
  const [mas, setMas] = useState(false)
  const pc = useComputador()
  const actual = pathname === '/' ? '/' : `/${pathname.split('/')[1]}`

  useEffect(() => {
    scrollTo(0, 0)
  }, [pathname])

  // La hoja tapa la pantalla nueva y también el aviso de error
  useEffect(() => setMas(false), [pathname, error])

  const enlace = (p: (typeof paginas)[number]) => (
    <Link key={p.ruta} to={p.ruta} aria-current={p.ruta === actual ? 'page' : undefined} onClick={() => setMas(false)}>
      <p.icono aria-hidden />
      {p.nombre}
    </Link>
  )

  const cuenta = (
    <div className="yo">
      <b>{sesion.nombre}</b>
      {sesion.roles.length > 1 ? (
        <DropdownMenu
          renderTrigger={(props) => (
            <Button {...props} variant="ghost" label={`${nombreRol[sesion.rol]}. Cambiar de rol`} endContent={<Icon icon="chevronDown" size="sm" />}>
              {nombreRol[sesion.rol]}
            </Button>
          )}
        >
          <DropdownMenuRadioGroup label="Cambiar de rol" value={sesion.rol} onChange={(rol) => rol !== sesion.rol && cambiarRol(rol)}>
            {sesion.roles.map((rol) => (
              <DropdownMenuRadioItem key={rol} value={rol} label={nombreRol[rol]} />
            ))}
          </DropdownMenuRadioGroup>
        </DropdownMenu>
      ) : (
        <span>{nombreRol[sesion.rol]}</span>
      )}
      {enlace(credencial)}
      <Button variant="ghost" label="Salir" onClick={salir} />
    </div>
  )

  const marca = (
    <div className="marca">
      <img src={insignia} alt="" width={62} height={51} />
      Alborada
    </div>
  )

  return (
    <EnLateral.Provider value>
      <div className="tes">
        <a className="saltar" href="#contenido">
          Saltar al contenido
        </a>
        <MediaTheme mode="dark">
          {pc ? (
            <header className="menu">
              {marca}
              <nav aria-label="Menú">{paginas.map(enlace)}</nav>
              {cuenta}
            </header>
          ) : (
            <header className="barra">{marca}</header>
          )}
        </MediaTheme>
        <main id="contenido" tabIndex={-1}>
          {error && <Banner status="error" title={error} isDismissable onDismiss={() => setError('')} />}
          <Suspense fallback={<Cargando />}>{children}</Suspense>
        </main>
        {!pc && (
          <>
            <nav className="abajo" aria-label="Menú">
              {abajo.map((ruta) => {
                const p = paginas.find((x) => x.ruta === ruta)!
                return enlace({ ...p, nombre: p.corto ?? p.nombre })
              })}
              <button type="button" aria-expanded={mas} aria-current={abajo.includes(actual) ? undefined : 'true'} onClick={() => setMas(true)}>
                <Rayas aria-hidden />
                Más
              </button>
            </nav>
            <Dialog isOpen={mas} onOpenChange={setMas} width="100vw" position={{ bottom: 0, start: 0 }} aria-label="Más opciones" padding={0} style={{ maxWidth: '100vw' }}>
              <MediaTheme mode="dark">
                <div className="menu hoja-mas">
                  <nav aria-label="Más">{paginas.filter((p) => !abajo.includes(p.ruta)).map(enlace)}</nav>
                  {cuenta}
                  <Button variant="ghost" label="Cerrar" onClick={() => setMas(false)} />
                </div>
              </MediaTheme>
            </Dialog>
          </>
        )}
      </div>
    </EnLateral.Provider>
  )
}
