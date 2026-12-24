import { MediaTheme } from '@astryxdesign/core/theme'
import { useTitulo } from '../useTitulo'

// Cabecera burdeo de las vistas de computador, con el título de la página
export default function Franja({ titulo, pestana = titulo, children }: { titulo: string; pestana?: string; children?: React.ReactNode }) {
  useTitulo(pestana)
  return (
    <MediaTheme mode="dark">
      <section className="pc-franja">
        <h1>{titulo}</h1>
        {children}
      </section>
    </MediaTheme>
  )
}
