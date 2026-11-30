import type { VistaConteo, VistaEstadisticas } from '../api/tipos'

interface Props {
  estadisticas: VistaEstadisticas
}

function Dato({ rotulo, valor }: { rotulo: string; valor: string | number }) {
  return (
    <div className="recorrido__dato">
      <dt>{rotulo}</dt>
      <dd>{valor}</dd>
    </div>
  )
}

function FilaDeCalabozo({ numero, conteo }: { numero: number; conteo: VistaConteo }) {
  return (
    <tr>
      <th scope="row">{numero}</th>
      <td>{conteo.lanzados}</td>
      <td>{conteo.criticos}</td>
      <td>{conteo.parciales}</td>
      <td>{conteo.errores}</td>
    </tr>
  )
}

/** Los números del jugador: totales, combates perdidos y el desglose por calabozo. No pide nada ni lleva título. */
export function ResumenDeRecorrido({ estadisticas }: Props) {
  const { total, porCalabozo, combatesPerdidos } = estadisticas
  return (
    <div className="recorrido">
      <dl className="recorrido__totales">
        <Dato rotulo="Hechizos lanzados" valor={total.lanzados} />
        <Dato rotulo="Críticos" valor={total.criticos} />
        <Dato rotulo="Parciales" valor={total.parciales} />
        <Dato rotulo="Errores" valor={total.errores} />
        <Dato rotulo="Críticos sobre el total" valor={`${total.porcentajeDeCriticos} %`} />
        <Dato rotulo="Combates perdidos" valor={combatesPerdidos} />
      </dl>
      <div className="recorrido__tabla">
        <table>
          <caption>Por calabozo</caption>
          <thead>
            <tr>
              <th scope="col">Calabozo</th>
              <th scope="col">Lanzados</th>
              <th scope="col">Críticos</th>
              <th scope="col">Parciales</th>
              <th scope="col">Errores</th>
            </tr>
          </thead>
          <tbody>
            {porCalabozo.map((conteo, i) => (
              <FilaDeCalabozo key={i} numero={i + 1} conteo={conteo} />
            ))}
          </tbody>
        </table>
      </div>
    </div>
  )
}
