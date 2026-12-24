import { useState } from 'react'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { CheckboxInput } from '@astryxdesign/core/CheckboxInput'
import { Collapsible } from '@astryxdesign/core/Collapsible'
import { FormLayout } from '@astryxdesign/core/FormLayout'
import { Text } from '@astryxdesign/core/Text'
import { TextInput } from '@astryxdesign/core/TextInput'
import { api, ErrorApi } from '../api'
import SinSesion from '../componentes/SinSesion'
import type { Sesion } from '../tipos'

interface Props {
  vencida: boolean
  revisarSesion: () => Promise<Sesion | null>
}

export default function Entrar({ vencida, revisarSesion }: Props) {
  const [usuario, setUsuario] = useState('')
  const [contrasena, setContrasena] = useState('')
  const [ver, setVer] = useState(false)
  const [enviando, setEnviando] = useState(false)
  const [error, setError] = useState('')

  async function entrar(evento: React.FormEvent) {
    evento.preventDefault()
    if (!usuario.trim() || !contrasena) return setError('Escribe tu correo o teléfono y tu contraseña.')
    setError('')
    setEnviando(true)
    try {
      // Sin esta llamada previa puede faltar la cookie de protección, por ejemplo tras un corte de red
      await revisarSesion()
      await api('POST', '/api/sesion', { usuario, contrasena })
      // La cookie de protección cambia al entrar; con la sesión lista, App sale de esta pantalla
      await revisarSesion()
    } catch (e) {
      setError((e as ErrorApi).message)
    }
    setEnviando(false)
  }

  return (
    <SinSesion titulo="Entrar">
      {error ? (
        <Banner status="error" title={error} />
      ) : (
        vencida && <Banner status="info" title="Tu sesión terminó. Vuelve a entrar." />
      )}
      <form onSubmit={entrar} noValidate>
        <FormLayout>
          <TextInput label="Correo o teléfono" value={usuario} onChange={setUsuario} htmlName="username" autoComplete="username" autoCapitalize="none" />
          <TextInput label="Contraseña" type={ver ? 'text' : 'password'} value={contrasena} onChange={setContrasena} htmlName="password" autoComplete="current-password" />
          <CheckboxInput label="Mostrar contraseña" value={ver} onChange={setVer} />
          <Button type="submit" variant="primary" label="Entrar" isLoading={enviando} />
        </FormLayout>
      </form>
      <Collapsible trigger={<Text weight="medium">¿Olvidaste tu contraseña?</Text>} defaultIsOpen={false}>
        <Text display="block">
          Pide al administrador del grupo un enlace nuevo. Con ese enlace eliges otra contraseña.
        </Text>
      </Collapsible>
    </SinSesion>
  )
}
