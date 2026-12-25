import { useNavigate } from 'react-router'
import { Badge } from '@astryxdesign/core/Badge'
import { Button } from '@astryxdesign/core/Button'
import { Card } from '@astryxdesign/core/Card'
import { ClickableCard } from '@astryxdesign/core/ClickableCard'
import { Icon } from '@astryxdesign/core/Icon'
import { HStack, StackItem, VStack } from '@astryxdesign/core/Layout'
import { Heading, Text } from '@astryxdesign/core/Text'
import { situacionEnPalabras } from '../cambios'
import MisCampamentos from '../componentes/campamentos/MisCampamentos'
import ConPersonas from '../componentes/ConPersonas'
import { Exclamacion, Visto } from '../componentes/Iconos'
import { useApoderado } from '../componentes/MarcoApoderado'
import Pagina from '../componentes/Pagina'
import SeccionNoticias from '../componentes/SeccionNoticias'
import Unidad from '../componentes/Unidad'
import { fecha, monto } from '../formato'
import { cuantasAtrasadas, deQuien, estadoDeCuenta, etiquetaDeCuenta, historial, nombreCorto, tiene, type ConDeudas } from '../resumen'

const colores = {
  atrasado: ['var(--color-error-muted)', 'var(--color-on-error-muted)'],
  porPagar: ['var(--color-warning-muted)', 'var(--color-on-warning-muted)'],
  alDia: ['var(--color-success-muted)', 'var(--color-on-success-muted)'],
}

function Estado({ vistas, todas }: { vistas: ConDeudas[]; todas: ConDeudas[] }) {
  const irA = useNavigate()
  const { tipo, total, plazo } = estadoDeCuenta(vistas.flatMap((p) => p.deudas))
  const [fondo, color] = colores[tipo]

  function apoyo() {
    if (tipo === 'atrasado') {
      return vistas
        .map((p) => ({ p, atrasadas: estadoDeCuenta(p.deudas).atrasadas }))
        .filter(({ atrasadas }) => atrasadas.length)
        .map(({ p, atrasadas }) => `${tiene(nombreCorto(p, todas))} ${cuantasAtrasadas(atrasadas)}.`)
        .join(' ')
    }
    if (tipo === 'porPagar') {
      const quien = vistas.filter((p) => estadoDeCuenta(p.deudas).plazo === plazo).map((p) => deQuien(nombreCorto(p, todas)))
      return `El plazo más cercano es el ${fecha(plazo)}, de ${new Intl.ListFormat('es-CL').format(quien)}.`
    }
    const ultimo = historial(vistas)[0]
    return ultimo && `El último pago fue de ${monto(ultimo.total)}, el ${fecha(ultimo.fechaPago)}.`
  }

  const texto = apoyo()
  return (
    <Card padding={5}>
      <VStack gap={3} hAlign="center">
        <span
          style={{
            display: 'grid',
            placeItems: 'center',
            width: 'calc(var(--spacing-12) * 1.5)',
            height: 'calc(var(--spacing-12) * 1.5)',
            borderRadius: 'var(--radius-full)',
            backgroundColor: fondo,
            color,
          }}
        >
          <Icon icon={tipo === 'alDia' ? Visto : Exclamacion} size="lg" color="inherit" />
        </span>
        <Heading level={2} justify="center">
          {tipo === 'atrasado' ? `Debes ${monto(total)}` : tipo === 'porPagar' ? `Tienes ${monto(total)} por pagar` : '¡Estás al día!'}
        </Heading>
        {texto && (
          <Text type="supporting" justify="center" display="block">
            {texto}
          </Text>
        )}
        <Button
          variant={tipo === 'alDia' ? 'secondary' : 'primary'}
          label={tipo === 'alDia' ? 'Ver mis pagos' : 'Ver qué debo'}
          width="100%"
          onClick={() => irA('/pagos')}
        />
      </VStack>
    </Card>
  )
}

function Fila({ p }: { p: ConDeudas }) {
  const { elegir } = useApoderado()
  const irA = useNavigate()
  const cuenta = etiquetaDeCuenta(p.deudas)
  const credencial = p.credencialPagada ? 'Credencial pagada' : 'Credencial no pagada'
  const fuera = p.activo ? '' : situacionEnPalabras(p.situacion, p.desde)
  return (
    <ClickableCard
      label={`${p.nombre}, ${p.unidad}${fuera && `, ${fuera}`}. ${cuenta.texto}. ${credencial}. Ver sus pagos`}
      onClick={() => {
        elegir(p.id)
        irA('/pagos')
      }}
    >
      <HStack gap={3} align="center">
        <StackItem size="fill" style={{ minWidth: 0, overflowWrap: 'anywhere' }}>
          <VStack gap={0.5}>
            <Heading level={3}>{p.nombre}</Heading>
            <Unidad nombre={p.unidad} nota={fuera && `. ${fuera}`} />
            <Text type="supporting">{credencial}</Text>
          </VStack>
        </StackItem>
        <span style={{ flexShrink: 0 }}>
          <Badge variant={cuenta.variante} label={cuenta.texto} />
        </span>
      </HStack>
    </ClickableCard>
  )
}

export default function InicioApoderado() {
  return (
    <Pagina titulo="Inicio" sinTitulo>
      <ConPersonas>
        {(vistas, todas, conPropio) => (
          <>
            <Estado vistas={conPropio(vistas)} todas={todas} />
            <MisCampamentos personas={vistas} />
            <SeccionNoticias />
            <Heading level={2}>Mis beneficiarios</Heading>
            {vistas.map((p) => (
              <Fila key={p.id} p={p} />
            ))}
          </>
        )}
      </ConPersonas>
    </Pagina>
  )
}
