import { router, type Href } from 'expo-router';
import type { ReactNode } from 'react';
import { View } from 'react-native';
import { tr } from '../i18n';
import { colors, useLayout } from '../theme';
import { TopBar } from './NavBar';
import Page from './Page';
import { IconButton, T } from './ui';

/** Una pantalla a la que se entra desde otra: con su título y un botón para volver. "parent" es a dónde ir
 * si se ha abierto directamente desde un enlace y no hay nada detrás. */
export default function SubPage({
  title,
  parent = '/cuenta',
  width = 560,
  children,
}: {
  title: string;
  parent?: Href;
  width?: number;
  children: ReactNode;
}) {
  const { wide } = useLayout();
  return (
    <View style={{ flex: 1, backgroundColor: colors.page }}>
      {wide && <TopBar />}
      <Page width={width}>
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 14 }}>
          <IconButton
            name="arrow-left"
            label={tr('Volver')}
            onPress={() => (router.canGoBack() ? router.back() : router.replace(parent))}
          />
          <T variant="title" style={{ flex: 1 }}>{title}</T>
        </View>
        {children}
      </Page>
    </View>
  );
}
