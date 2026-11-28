import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach } from 'vitest'

// jsdom no implementa scrollIntoView y las pantallas lo usan al aparecer (ver componentes/desdeArriba).
// Los tests con entorno node no tienen DOM.
if (typeof Element !== 'undefined') {
  Element.prototype.scrollIntoView = () => {}
}

afterEach(() => {
  cleanup()
})
