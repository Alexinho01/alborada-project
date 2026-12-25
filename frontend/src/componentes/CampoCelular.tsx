import { TextInput } from '@astryxdesign/core/TextInput'
import { soloNumeros } from '../formato'

interface Props {
  value: string
  onChange: (numeros: string) => void
  description: string
  status?: { type: 'error'; message: string }
}

export default function CampoCelular({ value, onChange, description, status }: Props) {
  return (
    <TextInput
      label="Celular"
      type="tel"
      inputMode="numeric"
      description={description}
      placeholder="9 1234 5678"
      startIcon={<b>+56</b>}
      value={value}
      onChange={(v) => onChange(soloNumeros(v))}
      status={status}
      autoComplete="off"
    />
  )
}
