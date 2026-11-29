import { Tabs, TabList, TabTrigger, TabSlot, TabTriggerSlotProps, TabListProps } from 'expo-router/ui';
import { Pressable, Text, View } from 'react-native';
import { useWindowDimensions } from 'react-native';

export default function AppTabs() {
  const { width } = useWindowDimensions();
  const desktop = width >= 1024;

  return (
    <Tabs>
      <TabSlot
        style={
          desktop
            ? { position: 'absolute', top: 0, right: 0, bottom: 0, left: 256 }
            : { height: '100%' }
        }
      />
      <TabList asChild>
        <CustomTabList desktop={desktop}>
          {desktop ? (
            <View className="mb-5 gap-1 px-3">
              <Text className="text-xl font-extrabold text-foreground">ShelfSense</Text>
              <Text className="text-xs text-muted">Shop workspace</Text>
            </View>
          ) : null}
          <TabTrigger name="index" href="/" asChild>
            <TabButton desktop={desktop}>Home</TabButton>
          </TabTrigger>
          <TabTrigger name="stock-check" href="/stock-check" asChild>
            <TabButton desktop={desktop}>Stock Check</TabButton>
          </TabTrigger>
          <TabTrigger name="impact" href="/impact" asChild>
            <TabButton desktop={desktop}>Impact</TabButton>
          </TabTrigger>
          <TabTrigger name="history" href="/history" asChild>
            <TabButton desktop={desktop}>History</TabButton>
          </TabTrigger>
          {desktop ? (
            <View className="mt-auto rounded-2xl bg-mint px-3 py-3">
              <Text className="text-xs font-bold text-accent">Your daily rhythm</Text>
              <Text className="mt-1 text-xs leading-5 text-muted">Count stock, review cards, then track what sold.</Text>
            </View>
          ) : null}
        </CustomTabList>
      </TabList>
    </Tabs>
  );
}

export function TabButton({ children, isFocused, desktop, ...props }: TabTriggerSlotProps & { desktop: boolean }) {
  const active = isFocused ? 'rounded-xl bg-mint' : 'rounded-xl active:opacity-70';
  return (
    <Pressable
      {...props}
      style={(state) => [
        typeof props.style === 'function' ? props.style(state) : props.style,
        desktop ? undefined : { justifyContent: 'center' },
      ]}
      className={
        desktop
          ? `w-full ${active} px-4 py-3`
          : `min-w-0 flex-1 items-center justify-center ${active} px-0.5 py-2`
      }
    >
      <Text
        className={`${desktop ? 'text-sm' : 'whitespace-nowrap text-[11px]'} ${
          isFocused ? 'font-semibold text-accent' : 'font-medium text-muted'
        }`}
      >
        {children}
      </Text>
    </Pressable>
  );
}

export function CustomTabList({ desktop, ...props }: TabListProps & { desktop: boolean }) {
  return (
    <View
      {...props}
      className={
        desktop
          ? 'absolute bottom-0 left-0 top-0 w-64 flex-col border-r border-border bg-white px-4 py-7'
          : 'absolute bottom-0 w-full flex-row items-center justify-center p-4'
      }
    >
      <View
        className={
          desktop
            ? 'h-full w-full gap-1'
            : 'w-full max-w-3xl flex-row items-center gap-1 rounded-2xl border border-border bg-surface px-2 py-2'
        }
      >
        {props.children}
      </View>
    </View>
  );
}
