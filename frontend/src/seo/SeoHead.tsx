import Head from 'expo-router/head';
import { Platform } from 'react-native';
import { DEMO_MODE } from '../api';
import { tr } from '../i18n';

/**
 * Metadatos dinámicos de SEO y OpenGraph solo en web. En iOS y Android no renderiza nada.
 */
export default function SeoHead({
  title,
  description,
  image,
  noIndex = false,
  jsonLd = null,
}: {
  title?: string;
  description?: string;
  image?: string | null;
  noIndex?: boolean;
  jsonLd?: Record<string, unknown> | null;
}) {
  if (Platform.OS !== 'web') return null;

  const fullTitle = title ? `${title} — Globalest` : tr('Globalest — Descubre y reserva tours locales');
  const safeDescription =
    description || tr('Descubre y reserva tours locales sobre un globo que se convierte en mapa de calles.');
  const safeImage = image && /^https?:\/\//.test(image) ? image : null;

  return (
    <Head>
      <title>{fullTitle}</title>
      <meta name="description" content={safeDescription} />
      {/* La demo enseña tours y opiniones inventados: que no salgan en los buscadores. */}
      {(noIndex || DEMO_MODE) && <meta name="robots" content="noindex, nofollow" />}
      <meta property="og:type" content="website" />
      <meta property="og:site_name" content="Globalest" />
      <meta property="og:title" content={fullTitle} />
      <meta property="og:description" content={safeDescription} />
      {safeImage && <meta property="og:image" content={safeImage} />}
      <meta name="twitter:card" content={safeImage ? 'summary_large_image' : 'summary'} />
      <meta name="twitter:title" content={fullTitle} />
      <meta name="twitter:description" content={safeDescription} />
      {safeImage && <meta name="twitter:image" content={safeImage} />}
      {jsonLd && (
        <script type="application/ld+json">
          {JSON.stringify(jsonLd).replace(/</g, '\\u003c')}
        </script>
      )}
    </Head>
  );
}
