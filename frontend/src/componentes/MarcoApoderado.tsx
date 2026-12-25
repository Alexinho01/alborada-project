import { createContext, useContext, useEffect, useRef, useState } from 'react'
import { useLocation } from 'react-router'
import { AppShell } from '@astryxdesign/core/AppShell'
import { Button } from '@astryxdesign/core/Button'
import { DropdownMenu, DropdownMenuRadioGroup, DropdownMenuRadioItem } from '@astryxdesign/core/DropdownMenu'
import { Icon } from '@astryxdesign/core/Icon'
import { HStack, VStack } from '@astryxdesign/core/Layout'
import { Link } from '@astryxdesign/core/Link'
import { Text } from '@astryxdesign/core/Text'
import { MediaTheme } from '@astryxdesign/core/theme'
import { TopNav } from '@astryxdesign/core/TopNav'
import { api } from '../api'
import { PROPIO, type ConDeudas } from '../resumen'
import insignia from '../tema/insignia.png'
import type { Beneficiario, Deuda, Sesion } from '../tipos'
import { useCarga } from '../useCarga'
import { useComputador } from '../useComputador'
import { Calendario, Casa, Diario, Persona, Peso } from './Iconos'
import MarcoAncho from './MarcoAncho'

// Si falla uno, falla todo: un total incompleto engaña
async function pedirPersonas(): Promise<ConDeudas[]> {
  const lista = await api<Beneficiario[]>('GET', '/api/beneficiarios')
  return Promise.all(lista.map(async (b) => ({ ...b, deudas: await api<Deuda[]>('GET', `/api/beneficiarios/${b.id}/deudas`) })))
}

function useDatos(sesion: Sesion, cambiar: (sesion: Sesion | null) => void) {
  const personas = useCarga(pedirPersonas)
  const mias = useCarga<Deuda[]>('/api/mis-deudas')
  // También llega el campamento de quien va; la credencial es solo la suya
  const credencial = { ...mias, datos: mias.datos?.filter((d) => d.tipo === 'REGISTRO') }
  const propias = mias.datos?.filter((d) => d.tipo !== 'REGISTRO') ?? []
  // Para lo que se debe y se ha pagado: lo propio cuenta como una persona más
  const conPropio = (lista: ConDeudas[]): ConDeudas[] => {
    const deudas = propias.filter((d) => d.estado !== 'ANULADA')
    if (!deudas.length) return lista
    return [...lista, { id: 0, nombre: PROPIO, unidad: '', activo: true, credencialPagada: true, deudaPendiente: null, deudas }]
  }
  const [elegido, elegir] = useState<number | null>(null)
  const unica = personas.datos?.length === 1 ? personas.datos[0] : undefined
  const persona = unica ?? personas.datos?.find((p) => p.id === elegido)
  return { sesion, cambiar, personas, credencial, propias, mias, conPropio, persona, elegir, vistas: persona ? [persona] : (personas.datos ?? []) }
}

const Datos = createContext<ReturnType<typeof useDatos> | null>(null)
export const useApoderado = () => useContext(Datos)!

const paginas = [
  { ruta: '/', nombre: 'Inicio', icono: Casa },
  { ruta: '/pagos', nombre: 'Pagos', icono: Peso },
  { ruta: '/calendario', nombre: 'Calendario', icono: Calendario },
  { ruta: '/noticias', nombre: 'Avisos', icono: Diario },
  { ruta: '/perfil', nombre: 'Mi perfil', icono: Persona },
]

function Nombre({ titulo, detalle }: { titulo: string; detalle?: string }) {
  return (
    <VStack style={{ minWidth: 0, textAlign: 'start' }}>
      <Text weight="bold" size="lg" maxLines={1} style={{ fontFamily: 'var(--font-family-heading)' }}>
        {titulo}
      </Text>
      {detalle && (
        <Text type="supporting" maxLines={1}>
          {detalle}
        </Text>
      )}
    </VStack>
  )
}

function Selector({ datos }: { datos: ReturnType<typeof useDatos> }) {
  const { personas, persona, elegir } = datos
  const { pathname } = useLocation()
  const lista = personas.datos
  // En Mi perfil y Mi credencial no hay nada que filtrar
  const filtra = pathname === '/' || pathname === '/pagos'
  if (!filtra || !lista?.length) {
    return (
      <MediaTheme mode="dark">
        <Nombre titulo="Alborada" />
      </MediaTheme>
    )
  }

  const titulo = persona?.nombre ?? 'Mis beneficiarios'
  const detalle = persona?.unidad ?? 'Todos'
  if (lista.length === 1) {
    return (
      <MediaTheme mode="dark">
        <Nombre titulo={titulo} detalle={detalle} />
      </MediaTheme>
    )
  }

  return (
    <DropdownMenu
      renderTrigger={(props) => (
        <MediaTheme mode="dark">
          <Button {...props} variant="ghost" label={`${titulo}, ${detalle}. Elegir beneficiario`} endContent={<Icon icon="chevronDown" size="sm" />} style={{ minWidth: 0, maxWidth: '100%' }}>
            <Nombre titulo={titulo} detalle={detalle} />
          </Button>
        </MediaTheme>
      )}
    >
      <DropdownMenuRadioGroup label="Elegir beneficiario" value={String(persona?.id ?? 'todos')} onChange={(v) => elegir(v === 'todos' ? null : Number(v))}>
        <DropdownMenuRadioItem value="todos" label="Todos mis beneficiarios" />
        {lista.map((p) => (
          <DropdownMenuRadioItem key={p.id} value={String(p.id)} label={p.nombre} description={p.unidad} />
        ))}
      </DropdownMenuRadioGroup>
    </DropdownMenu>
  )
}

function Barra({ actual }: { actual: string }) {
  return (
    <nav
      aria-label="Menú"
      style={{
        display: 'grid',
        gridTemplateColumns: `repeat(${paginas.length}, 1fr)`,
        borderTop: 'var(--border-width) solid var(--color-border)',
        backgroundColor: 'var(--color-background-surface)',
        paddingTop: 'var(--spacing-2)',
        paddingBottom: 'calc(var(--spacing-2) + env(safe-area-inset-bottom))',
      }}
    >
      {paginas.map((p) => {
        const aqui = p.ruta === actual
        return (
          <Link key={p.ruta} href={p.ruta} aria-current={aqui ? 'page' : undefined} color="inherit" display="block" style={{ justifyContent: 'center' }}>
            <VStack gap={0.5} hAlign="center">
              <span
                style={{
                  display: 'flex',
                  padding: 'var(--spacing-1) var(--spacing-5)',
                  borderRadius: 'var(--radius-full)',
                  backgroundColor: aqui ? 'var(--color-accent-muted)' : undefined,
                  color: aqui ? 'var(--color-text-accent)' : 'var(--color-text-secondary)',
                }}
              >
                <Icon icon={p.icono} color="inherit" />
              </span>
              <Text type="supporting" weight={aqui ? 'bold' : undefined} color={aqui ? 'primary' : 'secondary'}>
                {p.nombre}
              </Text>
            </VStack>
          </Link>
        )
      })}
    </nav>
  )
}

interface Props {
  sesion: Sesion
  cambiar: (sesion: Sesion | null) => void
  children: React.ReactNode
}

function MarcoCelular({ datos, actual, children }: { datos: ReturnType<typeof useDatos>; actual: string; children: React.ReactNode }) {
  const inicio = useRef<HTMLDivElement>(null)

  useEffect(() => {
    inicio.current?.scrollIntoView({ block: 'end' })
  }, [actual])

  return (
    <VStack height="100dvh">
      <AppShell
        contentPadding={0}
        variant="section"
        mobileNav={false}
        style={{ flex: '1 1 0', minHeight: 0, height: 'auto' }}
        topNav={
          <TopNav
            label="Beneficiario"
            heading={
              <HStack gap={2} align="center" style={{ minWidth: 0, maxWidth: 'calc(100vw - var(--spacing-8))' }}>
                <img src={insignia} alt="Alborada" width={48} height={40} style={{ flexShrink: 0 }} />
                <Selector datos={datos} />
              </HStack>
            }
          />
        }
      >
        <div ref={inicio} />
        {children}
      </AppShell>
      <Barra actual={actual} />
    </VStack>
  )
}

// Los datos viven aquí, así que pasar de celular a computador no los pide de nuevo
export default function MarcoApoderado({ sesion, cambiar, children }: Props) {
  const datos = useDatos(sesion, cambiar)
  const { pathname } = useLocation()
  const pc = useComputador()
  // Mi credencial se abre desde Mi perfil
  const actual = pathname === '/mi-credencial' || pathname === '/perfil/datos' ? '/perfil' : pathname.startsWith('/noticias') ? '/noticias' : pathname

  return (
    <Datos.Provider value={datos}>
      {pc ? (
        <MarcoAncho sesion={sesion} cambiar={cambiar} actual={actual} paginas={paginas}>
          {children}
        </MarcoAncho>
      ) : (
        <MarcoCelular datos={datos} actual={actual}>
          {children}
        </MarcoCelular>
      )}
    </Datos.Provider>
  )
}
