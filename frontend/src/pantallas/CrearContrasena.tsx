import { useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { CheckboxInput } from '@astryxdesign/core/CheckboxInput'
import { FormLayout } from '@astryxdesign/core/FormLayout'
import { Text } from '@astryxdesign/core/Text'
import { TextInput } from '@astryxdesign/core/TextInput'
import { api, ErrorApi } from '../api'
import SinSesion from '../componentes/SinSesion'
import type { Sesion } from '../tipos'

const PIDE_OTRO = 'Pide al administrador del grupo un enlace nuevo. Cada enlace dura 48 horas y sirve una sola vez.'

export default function CrearContrasena({ revisarSesion }: { revisarSesion: () => Promise<Sesion | null> }) {
  const irA = useNavigate()
  const [parametros, setParametros] = useSearchParams()
  // El código queda solo en la memoria de esta pantalla
  const [codigo] = useState(() => parametros.get('codigo'))
  const [contrasena, setContrasena] = useState('')
  const [repetida, setRepetida] = useState('')
  const [ver, setVer] = useState(false)
  const [enviando, setEnviando] = useState(false)
  const [revisado, setRevisado] = useState(false)
  const [error, setError] = useState('')
  const [enlaceMalo, setEnlaceMalo] = useState(!codigo)
  const [lista, setLista] = useState(false)

  useEffect(() => {
    if (parametros.has('codigo')) setParametros({}, { replace: true })
  }, [parametros, setParametros])

  // Las mismas reglas del backend: 8 caracteres y no más de 72 bytes
  const corta = [...contrasena].length < 8
  const larga = new TextEncoder().encode(contrasena).length > 72
  const distinta = contrasena !== repetida

  async function guardar(evento: React.FormEvent) {
    evento.preventDefault()
    setRevisado(true)
    setError('')
    if (corta || larga || distinta) return
    setEnviando(true)
    try {
      await revisarSesion()
      await api('POST', '/api/contrasena', { codigo, contrasena })
      // Si había otra cuenta abierta en este equipo, se cierra para entrar con la nueva
      if (await revisarSesion()) {
        await api('DELETE', '/api/sesion')
        await revisarSesion()
      }
      setLista(true)
    } catch (e) {
      const fallo = e as ErrorApi
      // Con la contraseña ya revisada, un 400 solo puede ser el enlace
      if (fallo.status === 400) setEnlaceMalo(true)
      else setError(fallo.message)
    }
    setEnviando(false)
  }

  if (lista) {
    return (
      <SinSesion titulo="Contraseña guardada">
        <Text display="block">Ya puedes entrar con tu correo o teléfono y tu contraseña nueva.</Text>
        <Button variant="primary" label="Ir a Entrar" onClick={() => irA('/entrar')} />
      </SinSesion>
    )
  }

  if (enlaceMalo) {
    return (
      <SinSesion titulo="Este enlace no sirve">
        <Text display="block">{codigo ? 'El enlace ya se usó o venció.' : 'Falta una parte del enlace. Ábrelo de nuevo desde el mensaje que recibiste.'}</Text>
        <Text display="block">{PIDE_OTRO}</Text>
        <Button label="Ir a Entrar" onClick={() => irA('/entrar')} />
      </SinSesion>
    )
  }

  const problema = corta ? 'Usa al menos 8 caracteres.' : larga ? 'Es demasiado larga. Usa una más corta.' : ''

  return (
    <SinSesion titulo="Crear contraseña">
      {error && <Banner status="error" title={error} />}
      <form onSubmit={guardar} noValidate>
        <FormLayout>
          <TextInput
            label="Contraseña nueva"
            description="Mínimo 8 caracteres y máximo 72. Las tildes y la ñ cuentan doble para el máximo."
            type={ver ? 'text' : 'password'}
            value={contrasena}
            onChange={setContrasena}
            autoComplete="new-password"
            status={revisado && problema ? { type: 'error', message: problema } : undefined}
          />
          <TextInput
            label="Repite la contraseña"
            type={ver ? 'text' : 'password'}
            value={repetida}
            onChange={setRepetida}
            autoComplete="new-password"
            status={revisado && distinta ? { type: 'error', message: 'Las dos contraseñas no son iguales.' } : undefined}
          />
          <CheckboxInput label="Mostrar contraseñas" value={ver} onChange={setVer} />
          <Button type="submit" variant="primary" label="Guardar contraseña" isLoading={enviando} />
        </FormLayout>
      </form>
    </SinSesion>
  )
}
