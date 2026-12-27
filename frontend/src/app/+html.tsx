import { ScrollViewStyleReset } from 'expo-router/html';
import type { ReactNode } from 'react';

/**
 * Documento HTML raíz para Expo Web. Define el idioma, metadatos base, foco visible para teclado
 * (WCAG 2.4.7) y respeto a prefers-reduced-motion.
 */
export default function Root({ children }: { children: ReactNode }) {
  return (
    <html lang="es">
      <head>
        <meta charSet="utf-8" />
        <meta httpEquiv="X-UA-Compatible" content="IE=edge" />
        <meta name="viewport" content="width=device-width, initial-scale=1, shrink-to-fit=no" />
        <meta name="theme-color" content="#7B1126" />
        <meta name="description" content="Descubre y reserva tours locales sobre un globo que se convierte en mapa de calles." />
        <ScrollViewStyleReset />
        <style dangerouslySetInnerHTML={{ __html: GLOBAL_CSS }} />
      </head>
      <body>{children}</body>
    </html>
  );
}

const GLOBAL_CSS = `
:root { color-scheme: light dark; }
html, body { background-color: #FFFFFF; }
@media (prefers-color-scheme: dark) {
  html, body { background-color: #0D0D0D; }
}
[role="button"]:focus-visible,
[role="link"]:focus-visible,
[role="radio"]:focus-visible,
a:focus-visible,
button:focus-visible {
  outline: 2px solid #7B1126;
  outline-offset: 2px;
}
@media (prefers-color-scheme: dark) {
  [role="button"]:focus-visible,
  [role="link"]:focus-visible,
  [role="radio"]:focus-visible,
  a:focus-visible,
  button:focus-visible {
    outline-color: #F07A8D;
  }
}
@media (prefers-reduced-motion: reduce) {
  *, *::before, *::after {
    animation-duration: 0.01ms !important;
    animation-iteration-count: 1 !important;
    transition-duration: 0.01ms !important;
    scroll-behavior: auto !important;
  }
}
`;
