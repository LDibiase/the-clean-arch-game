import { Highlight, Prism, type PrismTheme } from 'prism-react-renderer'

// prism-react-renderer no trae la gramática de Java: la derivamos de `clike`, que sí trae.
if (!Prism.languages.java) {
  Prism.languages.java = Prism.languages.extend('clike', {
    'class-name': [
      { pattern: /(\b(?:class|enum|extends|implements|instanceof|interface|new|record|throws)\s+)[A-Z]\w*/, lookbehind: true },
      /\b[A-Z]\w*(?=\s+\w+\s*[=;,)(:])/,
    ],
    keyword:
      /\b(?:abstract|assert|boolean|break|byte|case|catch|char|class|continue|default|def|do|double|else|enum|extends|final|finally|float|for|if|implements|import|instanceof|int|interface|long|new|package|private|protected|public|record|return|short|static|switch|synchronized|this|throw|throws|try|var|void|volatile|while)\b/,
    function: /\b[a-z_]\w*(?=\s*\()/i,
    number: /\b0x[\da-f]+\b|\b\d+(?:\.\d+)?(?:e[+-]?\d+)?[fl]?\b/i,
  })
  Prism.languages.insertBefore('java', 'string', {
    annotation: { pattern: /(^|[^.\w])@\w+(?:\s*\.\s*\w+)*/, lookbehind: true },
  })
}

// Colores de la paleta del juego sobre fondo oscuro.
const tema: PrismTheme = {
  plain: { color: '#ece8ff', backgroundColor: '#0e0c18' },
  styles: [
    { types: ['comment'], style: { color: '#8a84ad', fontStyle: 'italic' } },
    { types: ['keyword', 'boolean'], style: { color: '#ff9ecb' } },
    { types: ['string', 'char'], style: { color: '#9be37f' } },
    { types: ['number'], style: { color: '#ffd23f' } },
    { types: ['class-name', 'builtin'], style: { color: '#5ce1e6' } },
    { types: ['function'], style: { color: '#9bb8ff' } },
    { types: ['annotation'], style: { color: '#ffb36b' } },
    { types: ['punctuation', 'operator'], style: { color: '#b4aed6' } },
  ],
}

interface Props {
  fuente: string
}

export function Codigo({ fuente }: Props) {
  return (
    <Highlight prism={Prism} theme={tema} code={fuente.replace(/\n$/, '')} language="java">
      {({ tokens, getLineProps, getTokenProps, style }) => (
        // pre-wrap + overflow-wrap: una línea de 50 columnas nunca fuerza scroll horizontal.
        <pre className="codigo" style={{ ...style, whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>
          <code>
            {tokens.map((linea, i) => (
              <div key={i} {...getLineProps({ line: linea })}>
                {linea.map((token, j) => (
                  <span key={j} {...getTokenProps({ token })} />
                ))}
              </div>
            ))}
          </code>
        </pre>
      )}
    </Highlight>
  )
}
