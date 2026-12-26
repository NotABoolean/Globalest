import Settings from '../components/Settings';
import SubPage from '../components/SubPage';
import { tr } from '../i18n';
import SeoHead from '../seo/SeoHead';

/** Los ajustes a pantalla completa: es lo que abre el botón del menú en el móvil. */
export default function SettingsScreen() {
  return (
    <SubPage title={tr('Ajustes')}>
      <SeoHead title={tr('Ajustes')} noIndex />
      <Settings />
    </SubPage>
  );
}
