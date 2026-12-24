import { useNavigate } from 'react-router'
import { Button } from '@astryxdesign/core/Button'
import { HStack } from '@astryxdesign/core/Layout'
import { Text } from '@astryxdesign/core/Text'
import Pagina from '../componentes/Pagina'
import { nombreRol, type Sesion } from '../tipos'

export default function Inicio({ sesion }: { sesion: Sesion }) {
  const irA = useNavigate()
  return (
    <Pagina titulo={`Hola, ${sesion.nombre}`}>
      <Text display="block">
        Las pantallas para el rol {nombreRol[sesion.rol]} todavía no están listas. Por ahora puedes revisar tu credencial.
      </Text>
      <HStack>
        <Button label="Ver mi credencial" onClick={() => irA('/mi-credencial')} />
      </HStack>
    </Pagina>
  )
}
