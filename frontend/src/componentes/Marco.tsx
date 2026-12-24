import { useState } from 'react'
import { useLocation, useNavigate } from 'react-router'
import { AppShell } from '@astryxdesign/core/AppShell'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { DropdownMenu } from '@astryxdesign/core/DropdownMenu'
import { useMediaQuery } from '@astryxdesign/core/hooks'
import { Icon } from '@astryxdesign/core/Icon'
import { IconButton } from '@astryxdesign/core/IconButton'
import { HStack } from '@astryxdesign/core/Layout'
import { MobileNav } from '@astryxdesign/core/MobileNav'
import { SideNav, SideNavItem } from '@astryxdesign/core/SideNav'
import { Text } from '@astryxdesign/core/Text'
import { MediaTheme } from '@astryxdesign/core/theme'
import { TopNav, TopNavHeading } from '@astryxdesign/core/TopNav'
import { api, ErrorApi } from '../api'
import insignia from '../tema/insignia.png'
import { nombreRol, type Sesion } from '../tipos'

interface Props {
  sesion: Sesion
  cambiar: (sesion: Sesion | null) => void
  children: React.ReactNode
}

export default function Marco({ sesion, cambiar, children }: Props) {
  const { pathname } = useLocation()
  const irA = useNavigate()
  const [error, setError] = useState('')
  const [menuAbierto, setMenuAbierto] = useState(false)
  // En celular no cabe el nombre en la barra: queda dentro del menú del rol
  const ancha = useMediaQuery('(min-width: 768px)')

  const paginas = [
    { ruta: '/', nombre: sesion.rol === 'ROLE_APODERADO' ? 'Mis beneficiarios' : 'Inicio' },
    { ruta: '/mi-credencial', nombre: 'Mi credencial' },
  ]

  async function cambiarRol(rol: string) {
    setError('')
    try {
      cambiar(await api<Sesion>('PUT', '/api/sesion/rol', { rol }))
      irA('/')
    } catch (e) {
      setError((e as ErrorApi).message)
    }
  }

  async function salir() {
    setError('')
    try {
      await api('DELETE', '/api/sesion')
    } catch (e) {
      // Sin sesión ya estamos fuera; con cualquier otro error la sesión sigue abierta
      if ((e as ErrorApi).status !== 401) return setError((e as ErrorApi).message)
    }
    cambiar(null)
    irA('/entrar')
  }

  const enlaces = paginas.map((p) => (
    <SideNavItem key={p.ruta} label={p.nombre} href={p.ruta} isSelected={pathname === p.ruta} onClick={() => setMenuAbierto(false)} />
  ))

  return (
    <AppShell
      contentPadding={0}
      variant="section"
      // Cajón propio: el automático repite el encabezado de la barra, que es blanco
      mobileNav={
        <MobileNav isOpen={menuAbierto} onOpenChange={setMenuAbierto} header="Alborada">
          {enlaces}
        </MobileNav>
      }
      banner={error ? <Banner status="error" title={error} container="section" isDismissable onDismiss={() => setError('')} /> : undefined}
      topNav={
        // La barra es burdeo: cada cosa va en MediaTheme para verse clara, menos el menú que se despliega
        <TopNav
          label="Cuenta"
          heading={
            <MediaTheme mode="dark">
              <TopNavHeading
                logo={<img src={insignia} alt="" width={48} height={40} />}
                logoLabel="Alborada"
                // En celular, con un rol de nombre largo no cabe el texto
                heading={ancha || nombreRol[sesion.rol].length <= 13 ? 'Alborada' : undefined}
                headingHref="/"
              />
            </MediaTheme>
          }
          endContent={
            <HStack gap={2} align="center">
              <MediaTheme mode="dark">{ancha && <Text>{sesion.nombre}</Text>}</MediaTheme>
              <DropdownMenu
                renderTrigger={(props) => (
                  <MediaTheme mode="dark">
                    <Button {...props} variant="ghost" label={nombreRol[sesion.rol]} endContent={<Icon icon="chevronDown" size="sm" />} />
                  </MediaTheme>
                )}
                alignment="end"
                items={[
                  {
                    type: 'section',
                    title: sesion.nombre,
                    items: sesion.roles.length > 1
                      ? sesion.roles.map((rol) => ({
                          label: nombreRol[rol],
                          description: rol === sesion.rol ? 'Rol actual' : undefined,
                          onClick: () => rol !== sesion.rol && cambiarRol(rol),
                        }))
                      : [],
                  },
                  { label: 'Salir', onClick: salir },
                ]}
              />
              {!ancha && (
                <MediaTheme mode="dark">
                  <IconButton variant="ghost" label="Abrir menú" icon={<Icon icon="menu" />} onClick={() => setMenuAbierto(true)} />
                </MediaTheme>
              )}
            </HStack>
          }
        />
      }
      sideNav={ancha ? <SideNav>{enlaces}</SideNav> : undefined}
    >
      {children}
    </AppShell>
  )
}
