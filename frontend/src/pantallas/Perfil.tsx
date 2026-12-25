import { useNavigate } from 'react-router'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { Card } from '@astryxdesign/core/Card'
import { ClickableCard } from '@astryxdesign/core/ClickableCard'
import { Collapsible } from '@astryxdesign/core/Collapsible'
import { Icon } from '@astryxdesign/core/Icon'
import { HStack, StackItem, VStack } from '@astryxdesign/core/Layout'
import { MetadataList, MetadataListItem } from '@astryxdesign/core/MetadataList'
import { Text } from '@astryxdesign/core/Text'
import { Cambio, Credencial, Grupo, Persona, Puerta } from '../componentes/Iconos'
import { useApoderado } from '../componentes/MarcoApoderado'
import Pagina from '../componentes/Pagina'
import { nombreCorto } from '../resumen'
import { nombreRol } from '../tipos'
import { useCuenta } from '../useCuenta'

function Opcion({ icono, titulo, detalle, flecha }: { icono: typeof Persona; titulo: string; detalle?: string; flecha?: boolean }) {
  return (
    <HStack gap={3} align="center">
      <Icon icon={icono} />
      <StackItem size="fill">
        <VStack hAlign="start">
          <Text weight="bold">{titulo}</Text>
          {detalle && <Text type="supporting">{detalle}</Text>}
        </VStack>
      </StackItem>
      {flecha && <Icon icon="chevronRight" />}
    </HStack>
  )
}

export default function Perfil() {
  const { sesion, cambiar, personas, credencial, elegir } = useApoderado()
  const { error, cambiarRol, salir } = useCuenta(cambiar)
  const irA = useNavigate()

  function beneficiarios() {
    if (personas.error) return 'No pudimos cargarlos'
    if (!personas.datos) return 'Cargando'
    if (!personas.datos.length) return 'No tienes beneficiarios a tu cargo'
    return new Intl.ListFormat('es-CL').format(personas.datos.map((p) => nombreCorto(p, personas.datos!)))
  }

  function miCredencial() {
    if (credencial.error) return 'No pudimos revisarla'
    if (!credencial.datos) return 'Cargando'
    return credencial.datos.some((d) => d.estado === 'PENDIENTE') ? 'Tienes una por pagar' : 'No tienes una por pagar'
  }

  const datos = [
    ['Nombre', sesion.nombre],
    ['Teléfono', sesion.telefono],
    ['Correo', sesion.correo],
  ]

  return (
    <Pagina titulo={sesion.nombre} pestana="Mi perfil">
      {error && <Banner status="error" title={error} />}
      <Card>
        <Collapsible defaultIsOpen={false} trigger={<Opcion icono={Persona} titulo="Mis datos" detalle="Nombre y contacto" />}>
          <MetadataList label={{ position: 'top' }}>
            {datos.map(
              ([nombre, valor]) =>
                valor && (
                  <MetadataListItem key={nombre} label={nombre!}>
                    {valor}
                  </MetadataListItem>
                ),
            )}
          </MetadataList>
        </Collapsible>
      </Card>
      <Button label="Corregir mis datos" href="/perfil/datos" />
      <ClickableCard
        label={`Mis beneficiarios: ${beneficiarios()}`}
        onClick={() => {
          elegir(null)
          irA('/')
        }}
      >
        <Opcion icono={Grupo} titulo="Mis beneficiarios" detalle={beneficiarios()} flecha />
      </ClickableCard>
      <ClickableCard label={`Mi credencial: ${miCredencial()}`} href="/mi-credencial">
        <Opcion icono={Credencial} titulo="Mi credencial" detalle={miCredencial()} flecha />
      </ClickableCard>
      {sesion.roles.length > 1 && (
        <Card>
          <Collapsible defaultIsOpen={false} trigger={<Opcion icono={Cambio} titulo="Cambiar de rol" detalle={`Ahora: ${nombreRol[sesion.rol]}`} />}>
            <VStack gap={2} paddingBlockStart={3}>
              {sesion.roles
                .filter((rol) => rol !== sesion.rol)
                .map((rol) => (
                  <Button key={rol} label={nombreRol[rol]} onClick={() => cambiarRol(rol)} />
                ))}
            </VStack>
          </Collapsible>
        </Card>
      )}
      <ClickableCard label="Salir" onClick={salir}>
        <Opcion icono={Puerta} titulo="Salir" />
      </ClickableCard>
    </Pagina>
  )
}
