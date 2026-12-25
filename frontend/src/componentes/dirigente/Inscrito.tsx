import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { Banner } from '@astryxdesign/core/Banner'
import { Button } from '@astryxdesign/core/Button'
import { TextInput } from '@astryxdesign/core/TextInput'
import { celular } from '../../formato'
import type { Apoderado } from './apoderado'
import Muestra from './Muestra'

interface Props {
  nombre: string
  unidad: string
  apoderado: Apoderado
  // Lo que se escribió: el correo o el celular
  correo: string | null
  telefono: string | null
}

export default function Inscrito({ nombre, unidad, apoderado: a, correo, telefono }: Props) {
  const irA = useNavigate()
  const titulo = useRef<HTMLHeadingElement>(null)
  const [copia, setCopia] = useState('')
  const [aMano, setAMano] = useState(false)
  // El enlace solo vive en memoria: no se guarda en el navegador ni en la URL
  const enlace = a.cuentaNueva ? a.enlace : null
  const enviado = a.correo === 'ENVIADO'
  const primero = a.nombre.split(' ')[0]

  useEffect(() => titulo.current?.focus(), [])

  async function copiar() {
    try {
      await navigator.clipboard.writeText(enlace!)
      setCopia('Enlace copiado.')
    } catch {
      setAMano(true)
      setCopia('No pudimos copiarlo. Selecciónalo y cópialo a mano.')
    }
  }

  return (
    <section className="caja angosta">
      <h2 ref={titulo} tabIndex={-1}>
        {nombre} quedó en {unidad}
      </h2>
      <p className="s">Se crearon sus cobros.</p>
      {!enlace ? (
        <p>
          <b>{a.nombre} ya tiene cuenta</b>, así que entra con la suya y no necesita un enlace. Si no puede entrar, pídele uno nuevo al administrador.
        </p>
      ) : enviado ? (
        <p>
          Le enviamos el enlace a <b>{correo}</b>. Sirve por 48 horas y una sola vez. Si no lo ve, que revise los correos no deseados. Si sales de aquí, el enlace no se vuelve a mostrar.
        </p>
      ) : (
        <>
          {a.correo === 'FALLO' && (
            <div className="estirado" role="alert">
              <Banner status="warning" title="No pudimos enviar el correo." />
            </div>
          )}
          <h3>Ahora envíale el enlace a {primero}</h3>
          <p>
            {a.whatsapp && telefono ? `Le llegará al ${celular(telefono)}. Envíalo` : 'Cópialo y envíaselo'} antes de salir de esta página, porque no se vuelve a mostrar. Sirve por 48 horas.
          </p>
        </>
      )}
      {enlace && (enviado || a.whatsapp) && <Muestra porCorreo={enviado} apoderado={a.nombre} beneficiario={nombre} unidad={unidad} />}
      {aMano && (
        <div className="estirado">
          <TextInput label="Enlace para entrar" value={enlace!} onChange={() => {}} isReadOnly />
        </div>
      )}
      <div className="acc">
        {enlace && !enviado && a.whatsapp && <Button variant="primary" label="Enviar por WhatsApp" href={a.whatsapp} target="_blank" rel="noreferrer" />}
        {enlace && <Button variant={enviado || a.whatsapp ? 'secondary' : 'primary'} label="Copiar el enlace" onClick={copiar} />}
        <Button variant={!enlace || enviado ? 'primary' : 'secondary'} label="Inscribir a otra persona" onClick={() => irA('/beneficiarios/inscribir', { replace: true })} />
      </div>
      <p className="s" role="status">
        {copia}
      </p>
    </section>
  )
}
