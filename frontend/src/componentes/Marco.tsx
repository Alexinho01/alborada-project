import { useState } from 'react'
import { useLocation, useNavigate } from 'react-router'
import { AppShell } from '@astryxdesign/core/AppShell'
import { Banner } from '@astryxdesign/core/Banner'
import { DropdownMenu } from '@astryxdesign/core/DropdownMenu'
import { useMediaQuery } from '@astryxdesign/core/hooks'
import { HStack } from '@astryxdesign/core/Layout'
import { SideNav, SideNavItem } from '@astryxdesign/core/SideNav'
import { Text } from '@astryxdesign/core/Text'
import { TopNav, TopNavHeading } from '@astryxdesign/core/TopNav'
import { api, ErrorApi } from '../api'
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

  return (
    <AppShell
      contentPadding={0}
      mobileNav={{ isOpen: menuAbierto, onOpenChange: setMenuAbierto }}
      banner={error ? <Banner status="error" title={error} container="section" isDismissable onDismiss={() => setError('')} /> : undefined}
      topNav={
        <TopNav
          label="Cuenta"
          // En celular, con un rol de nombre largo no caben los dos
          heading={ancha || nombreRol[sesion.rol].length <= 13 ? <TopNavHeading heading="Alborada" headingHref="/" /> : undefined}
          endContent={
            <HStack gap={2} align="center">
              {ancha && <Text>{sesion.nombre}</Text>}
              <DropdownMenu
              button={{ label: nombreRol[sesion.rol], variant: 'ghost' }}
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
            </HStack>
          }
        />
      }
      sideNav={
        <SideNav>
          {paginas.map((p) => (
            <SideNavItem key={p.ruta} label={p.nombre} href={p.ruta} isSelected={pathname === p.ruta} onClick={() => setMenuAbierto(false)} />
          ))}
        </SideNav>
      }
    >
      {children}
    </AppShell>
  )
}
