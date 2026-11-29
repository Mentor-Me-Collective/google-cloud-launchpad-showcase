import { NativeTabs } from 'expo-router/unstable-native-tabs';
import { useThemeColor } from 'heroui-native';

import { Palette } from '@/constants/theme';

export default function AppTabs() {
  const accent = useThemeColor('accent');
  // Every Trigger keeps `disableAutomaticContentInsets`: the screens' safe-area classes are
  // the one inset mechanism.
  return (
    <NativeTabs backgroundColor={Palette.white} tintColor={accent}>
      <NativeTabs.Trigger name="index" disableAutomaticContentInsets>
        <NativeTabs.Trigger.Label>Home</NativeTabs.Trigger.Label>
        <NativeTabs.Trigger.Icon sf="house.fill" md="home" />
      </NativeTabs.Trigger>
      <NativeTabs.Trigger name="stock-check" disableAutomaticContentInsets>
        <NativeTabs.Trigger.Label>Stock Check</NativeTabs.Trigger.Label>
        <NativeTabs.Trigger.Icon sf="checklist" md="fact_check" />
      </NativeTabs.Trigger>
      <NativeTabs.Trigger name="impact" disableAutomaticContentInsets>
        <NativeTabs.Trigger.Label>Impact</NativeTabs.Trigger.Label>
        <NativeTabs.Trigger.Icon sf="leaf" md="eco" />
      </NativeTabs.Trigger>
      <NativeTabs.Trigger name="history" disableAutomaticContentInsets>
        <NativeTabs.Trigger.Label>History</NativeTabs.Trigger.Label>
        <NativeTabs.Trigger.Icon sf="clock.arrow.circlepath" md="history" />
      </NativeTabs.Trigger>
    </NativeTabs>
  );
}
