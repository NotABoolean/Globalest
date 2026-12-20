import { TabList, TabSlot, TabTrigger, Tabs } from 'expo-router/ui';
import { BottomBar, TABS, TopBar } from '../../components/NavBar';
import { useLayout } from '../../theme';

/**
 * Las cuatro pantallas principales. Al cambiar de una a otra no se destruyen: si vuelves a Explorar,
 * sigue donde la dejaste. El menú va arriba en el ordenador y abajo en el móvil.
 */
export default function TabsLayout() {
  const { wide } = useLayout();
  return (
    <Tabs style={{ flex: 1 }}>
      {wide && <TopBar />}
      <TabSlot style={{ flex: 1 }} />
      {!wide && <BottomBar />}
      {/* Esta lista solo declara qué pantallas hay. El menú que se ve es TopBar o BottomBar. */}
      <TabList style={{ display: 'none' }}>
        {TABS.map((tab) => (
          <TabTrigger key={tab.href} name={tab.label} href={tab.href} />
        ))}
      </TabList>
    </Tabs>
  );
}
