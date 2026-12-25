import { Badge } from '@astryxdesign/core/Badge'
import { VStack } from '@astryxdesign/core/Layout'
import { Link } from '@astryxdesign/core/Link'
import { List, ListItem } from '@astryxdesign/core/List'
import { Text } from '@astryxdesign/core/Text'
import { fecha, mes, monto } from '../formato'
import { falta } from '../resumen'
import type { Deuda } from '../tipos'

function estado(d: Deuda) {
  if (d.estado === 'PAGADO') return <Badge variant="success" label="Pagada" />
  if (d.estado === 'VENCIDA') return <Badge variant="warning" label="Vencida" />
  if (d.estado === 'ANULADA') return <Badge label="Anulada" />
  if (d.estado === 'PERDONADA') return <Badge label="Perdonada" />
  if (d.atrasada) return <Badge variant="error" label="Atrasada" />
  return <Badge variant="warning" label="Pendiente" />
}

// La credencial es por temporada; lo demás, por mes
function periodo(d: Deuda) {
  if (!d.mes) return ''
  return d.tipo === 'REGISTRO' ? `, temporada ${d.mes.slice(0, 4)}` : `, ${mes(d.mes)}`
}

function detalle(d: Deuda) {
  if (d.estado === 'PAGADO' && d.fechaPago) return [`Plazo: ${fecha(d.vence)}`, `Pagada el ${fecha(d.fechaPago)}`]
  if (d.estado === 'VENCIDA') return [`El plazo terminó el ${fecha(d.vence)}`, 'Ya no se paga']
  if (d.estado === 'ANULADA' || d.estado === 'PERDONADA') return [`Plazo: ${fecha(d.vence)}`, 'No hay que pagarla']
  return d.abonado ? [`Plazo: ${fecha(d.vence)}`, `Llevas ${monto(d.abonado)} de ${monto(d.monto)}`] : [`Plazo: ${fecha(d.vence)}`]
}

export default function ListaDeudas({ deudas }: { deudas: Deuda[] }) {
  // Primero lo que falta pagar, por plazo; después el resto, lo más nuevo arriba
  const pendientes = deudas.filter((d) => d.estado === 'PENDIENTE')
  const resto = deudas.filter((d) => d.estado !== 'PENDIENTE').reverse()

  return (
    <List hasDividers edge="flush">
      {[...pendientes, ...resto].map((d) => (
        <ListItem
          key={d.id}
          align="start"
          label={<Text weight="semibold">{d.motivo + periodo(d)}</Text>}
          description={
            <VStack>
              {detalle(d).map((linea) => (
                <Text key={linea} type="supporting">
                  {linea}
                </Text>
              ))}
              {d.campamentoId && d.estado !== 'ANULADA' && (
                <Link href={`/campamentos/${d.campamentoId}/costos`} style={{ minHeight: 44, display: 'inline-flex', alignItems: 'center' }}>
                  Ver en qué se usa
                </Link>
              )}
            </VStack>
          }
          endContent={
            <VStack gap={1} hAlign="end">
              <Text hasTabularNumbers>{monto(d.estado === 'PENDIENTE' ? falta(d) : d.monto)}</Text>
              {estado(d)}
            </VStack>
          }
        />
      ))}
    </List>
  )
}
