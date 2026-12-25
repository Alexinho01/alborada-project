import { useNavigate } from 'react-router'
import { Button } from '@astryxdesign/core/Button'
import { Link } from '@astryxdesign/core/Link'
import { MediaTheme } from '@astryxdesign/core/theme'
import MisCampamentos from '../componentes/campamentos/MisCampamentos'
import ConPersonas from '../componentes/ConPersonas'
import Franja from '../componentes/Franja'
import ListaPorPagar from '../componentes/ListaPorPagar'
import { useApoderado } from '../componentes/MarcoApoderado'
import SeccionNoticias from '../componentes/SeccionNoticias'
import TablaCuotas from '../componentes/TablaCuotas'
import { fecha, fechaBreve, monto } from '../formato'
import { deQuien, estadoDeCuenta, historial, mesEnChile, nombreCorto, queSePago, quienDebe, type ConDeudas } from '../resumen'
import banderas from '../tema/banderas.jpg'
import { useTitulo } from '../useTitulo'

function Portada({ personas, nombre, anio }: { personas: ConDeudas[]; nombre: string; anio: string }) {
  const { elegir } = useApoderado()
  const irA = useNavigate()
  const { tipo, total, plazo } = estadoDeCuenta(personas.flatMap((p) => p.deudas))
  const ultimo = historial(personas)[0]

  function apoyo() {
    if (tipo === 'atrasado') return quienDebe(personas, anio)
    if (tipo === 'porPagar') {
      const quien = personas.filter((p) => estadoDeCuenta(p.deudas).plazo === plazo).map((p) => deQuien(nombreCorto(p, personas)))
      return `El plazo más cercano es el ${fecha(plazo)}, de ${new Intl.ListFormat('es-CL').format(quien)}.`
    }
    return ultimo && `El último pago fue de ${monto(ultimo.total)}, el ${fecha(ultimo.fechaPago)}.`
  }

  return (
    <MediaTheme mode="dark">
      <section className="pc-portada">
        <div className="pc-portada-texto">
          {tipo === 'alDia' ? (
            <h1 className="pc-al-dia">{nombre}, estás al día</h1>
          ) : (
            <h1>
              <span>
                {nombre}, {tipo === 'atrasado' ? 'debes' : 'tienes por pagar'}
              </span>
              <span className="pc-monto">{monto(total)}</span>
            </h1>
          )}
          <p>{apoyo()}</p>
          <Button
            variant="primary"
            size="lg"
            label={tipo === 'alDia' ? 'Ver mis pagos' : 'Ver qué debo'}
            onClick={() => {
              elegir(null)
              irA('/pagos')
            }}
          />
        </div>
        <div className="pc-foto">
          <img src={banderas} width={1080} height={1440} alt="" />
        </div>
      </section>
    </MediaTheme>
  )
}

export default function InicioAncho() {
  const { sesion, elegir } = useApoderado()
  const nombre = sesion.nombre.split(' ')[0]
  const hoy = mesEnChile()
  const anio = hoy.slice(0, 4)
  useTitulo('Inicio')

  return (
    <ConPersonas
      envolver={(estado) => (
        <>
          <Franja titulo={`Hola, ${nombre}`} pestana="Inicio" />
          <div className="pc-sec">{estado}</div>
        </>
      )}
    >
      {/* En Inicio se ven siempre todos: el filtro vive en Pagos */}
      {(_, todas, conPropio) => {
        const cuentas = conPropio(todas)
        const pagos = historial(cuentas)
        const { tipo, total } = estadoDeCuenta(cuentas.flatMap((p) => p.deudas))
        return (
          <>
            <Portada personas={cuentas} nombre={nombre} anio={anio} />
            <SeccionNoticias ancha />
            <TablaCuotas personas={todas} hoy={hoy} />
            <div className="pc-sec">
              <MisCampamentos personas={todas} />
            </div>
            <div className="pc-sec pc-dos">
              <section>
                <div className="pc-cab">
                  <h2>Por pagar</h2>
                </div>
                {tipo === 'alDia' ? (
                  <p className="pc-vacio">No hay nada pendiente.</p>
                ) : (
                  <>
                    <ListaPorPagar personas={cuentas} anio={anio} />
                    <p className="pc-total">
                      <span>Total</span>
                      <span>{monto(total)}</span>
                    </p>
                  </>
                )}
              </section>
              <section>
                <div className="pc-cab">
                  <h2>Últimos pagos</h2>
                  {pagos.length > 3 && (
                    <Link href="/pagos" onClick={() => elegir(null)}>
                      Ver todos en Pagos
                    </Link>
                  )}
                </div>
                {pagos.length === 0 ? (
                  <p className="pc-vacio">Todavía no hay pagos.</p>
                ) : (
                  <ul className="pc-lista">
                    {pagos.slice(0, 3).map((pago) => (
                      <li key={`${pago.persona.id} ${pago.fechaPago}`}>
                        <span>
                          <b>{queSePago(pago.deudas, anio)}</b>
                          <span className="pc-nota">
                            {pago.persona.nombre}, {fechaBreve(pago.fechaPago, anio)}
                          </span>
                        </span>
                        <span>{monto(pago.total)}</span>
                      </li>
                    ))}
                  </ul>
                )}
              </section>
            </div>
          </>
        )
      }}
    </ConPersonas>
  )
}
