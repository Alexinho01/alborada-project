import { useRef } from 'react'
import { Button } from '@astryxdesign/core/Button'
import { Card } from '@astryxdesign/core/Card'
import { Collapsible } from '@astryxdesign/core/Collapsible'
import { Grid } from '@astryxdesign/core/Grid'
import { Icon } from '@astryxdesign/core/Icon'
import { VStack } from '@astryxdesign/core/Layout'
import { List, ListItem } from '@astryxdesign/core/List'
import { Heading, Text } from '@astryxdesign/core/Text'
import MisCampamentos from '../componentes/campamentos/MisCampamentos'
import ConPersonas from '../componentes/ConPersonas'
import { Exclamacion, Visto } from '../componentes/Iconos'
import ListaDeudas from '../componentes/ListaDeudas'
import Pagina from '../componentes/Pagina'
import SaldoAFavor from '../componentes/SaldoAFavor'
import { fecha, fechaCorta, mes, mesCorto, monto } from '../formato'
import { cuantasAtrasadas, estadoDeCuenta, historial, nombreCorto, queSePago, ultimasCuotas, type ConDeudas, type Pago } from '../resumen'
import type { Deuda } from '../tipos'

function Resumen({ titulo, detalle, valor, children }: { titulo: string; detalle?: string; valor?: number; children?: React.ReactNode }) {
  return (
    <Card padding={3}>
      <VStack gap={2} height="100%">
        <Heading level={4} accessibilityLevel={2}>
          {titulo}
        </Heading>
        {detalle && <Text type="supporting">{detalle}</Text>}
        {valor !== undefined && (
          <Text size="2xl" weight="bold" hasTabularNumbers style={{ fontFamily: 'var(--font-family-heading)' }}>
            {monto(valor)}
          </Text>
        )}
        <VStack height="100%" justify="end">
          {children}
        </VStack>
      </VStack>
    </Card>
  )
}

const cuota = (d: Deuda) =>
  d.estado === 'PAGADO'
    ? { texto: 'Pagada', icono: Visto, fondo: 'var(--color-success-muted)', color: 'var(--color-on-success-muted)' }
    : d.estado === 'PERDONADA'
      ? { texto: 'Perdonada', icono: undefined, fondo: 'var(--color-background-muted)', color: 'var(--color-text-primary)' }
      : d.atrasada
      ? { texto: 'Debe', icono: Exclamacion, fondo: 'var(--color-background-error-inverted)', color: 'var(--color-on-dark)' }
      : { texto: 'Por pagar', icono: Exclamacion, fondo: 'var(--color-warning-muted)', color: 'var(--color-on-warning-muted)' }

function Cuotas({ deudas, nombre }: { deudas: Deuda[]; nombre: string }) {
  const cuotas = ultimasCuotas(deudas)
  if (!cuotas.length) return null
  return (
    <Card padding={3}>
      <VStack gap={3}>
        <Heading level={2}>Cuotas de {nombre}</Heading>
        <Grid columns={5} gap={1}>
          {cuotas.map((d) => {
            const c = cuota(d)
            return (
              <VStack key={d.id} gap={0.5} hAlign="center">
                <span
                  style={{
                    display: 'grid',
                    placeItems: 'center',
                    alignSelf: 'stretch',
                    height: 'var(--size-element-md)',
                    borderRadius: 'var(--radius-element)',
                    backgroundColor: c.fondo,
                    color: c.color,
                  }}
                >
                  {c.icono ? <Icon icon={c.icono} color="inherit" /> : <span aria-hidden>–</span>}
                </span>
                <Text type="supporting" color="primary" aria-hidden>
                  {mesCorto(d.mes!)}
                </Text>
                <Text type="supporting" color="primary" justify="center" display="block">
                  <span style={{ position: 'absolute', clipPath: 'inset(50%)' }}>{mes(d.mes!)}: </span>
                  {c.texto}
                </Text>
              </VStack>
            )
          })}
        </Grid>
      </VStack>
    </Card>
  )
}

function PorPagar({ vistas }: { vistas: ConDeudas[] }) {
  const conPendientes = vistas
    .map((p) => ({ p, pendientes: p.deudas.filter((d) => d.estado === 'PENDIENTE') }))
    .filter(({ pendientes }) => pendientes.length)
  if (!conPendientes.length) return <Text display="block">No hay nada por pagar.</Text>
  return conPendientes.map(({ p, pendientes }) => (
    <VStack key={p.id} gap={1}>
      {vistas.length > 1 && <Heading level={3}>{p.nombre}</Heading>}
      <ListaDeudas deudas={pendientes} />
    </VStack>
  ))
}

function Historial({ pagos }: { pagos: Pago[] }) {
  return (
    <List hasDividers edge="flush">
      {pagos.map((pago) => (
        <ListItem
          key={`${pago.persona.id} ${pago.fechaPago}`}
          align="start"
          label={<Text weight="semibold">{queSePago(pago.deudas)}</Text>}
          description={
            <VStack>
              <Text type="supporting">{pago.persona.nombre}</Text>
              <Text type="supporting">{fecha(pago.fechaPago)}</Text>
            </VStack>
          }
          endContent={<Text hasTabularNumbers>{monto(pago.total)}</Text>}
        />
      ))}
    </List>
  )
}

function Seccion({ titulo, ref, children }: { titulo: string; ref: React.Ref<HTMLElement>; children: React.ReactNode }) {
  return (
    <section ref={ref} tabIndex={-1} aria-label={titulo}>
      <Card padding={3}>
        <VStack gap={2}>
          <Heading level={2}>{titulo}</Heading>
          {children}
        </VStack>
      </Card>
    </section>
  )
}

// Lleva a la sección y deja ahí el foco, para seguir con el teclado o el lector de pantalla
function irASeccion(seccion: HTMLElement | null) {
  const suave = !matchMedia('(prefers-reduced-motion: reduce)').matches
  seccion?.focus({ preventScroll: true })
  seccion?.scrollIntoView({ behavior: suave ? 'smooth' : 'auto' })
}

export function TodosLosCobros({ vistas, todas }: { vistas: ConDeudas[]; todas: ConDeudas[] }) {
  return vistas
    .filter((p) => p.deudas.length)
    .map((p) => (
      <Card key={p.id} padding={3}>
        <Collapsible defaultIsOpen={false} trigger={<Text weight="bold">Todos los cobros de {nombreCorto(p, todas)}</Text>}>
          <ListaDeudas deudas={p.deudas} />
        </Collapsible>
      </Card>
    ))
}

export default function Pagos() {
  const porPagar = useRef<HTMLElement>(null)
  const anteriores = useRef<HTMLElement>(null)
  return (
    <Pagina titulo="Pagos">
      <ConPersonas>
        {(vistas, todas, conPropio) => {
          const cuentas = conPropio(vistas)
          const { tipo, total, atrasadas, plazo } = estadoDeCuenta(cuentas.flatMap((p) => p.deudas))
          const pagos = historial(cuentas)
          return (
            <>
              <Grid columns={2} gap={3}>
                <Resumen
                  titulo="Por pagar"
                  valor={total}
                  detalle={tipo === 'atrasado' ? cuantasAtrasadas(atrasadas) : tipo === 'porPagar' ? `Plazo: ${fechaCorta(plazo)}` : 'Nada pendiente'}
                >
                  <Button variant={tipo === 'alDia' ? 'secondary' : 'primary'} label="Ver detalle" onClick={() => irASeccion(porPagar.current)} />
                </Resumen>
                <Resumen titulo="Último pago" valor={pagos[0]?.total} detalle={pagos[0] ? fechaCorta(pagos[0].fechaPago) : 'Todavía no hay pagos'}>
                  {pagos[0] && <Button label="Historial" onClick={() => irASeccion(anteriores.current)} />}
                </Resumen>
              </Grid>
              {vistas.map((p) => (
                <Cuotas key={p.id} deudas={p.deudas} nombre={nombreCorto(p, todas)} />
              ))}
              <Seccion titulo="Por pagar" ref={porPagar}>
                <PorPagar vistas={cuentas} />
              </Seccion>
              <MisCampamentos personas={vistas} />
              <SaldoAFavor personas={vistas} />
              {pagos.length > 0 && (
                <Seccion titulo="Historial" ref={anteriores}>
                  <Historial pagos={pagos} />
                </Seccion>
              )}
              <TodosLosCobros vistas={vistas} todas={todas} />
            </>
          )
        }}
      </ConPersonas>
    </Pagina>
  )
}
