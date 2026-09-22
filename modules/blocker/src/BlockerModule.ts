import { NativeModule, requireNativeModule } from 'expo';

export type AppInfo = {
  packageName: string;
  label: string;
  blocked: boolean;
};

export type UnblockRequest = {
  /** True when the challenge screen was opened. */
  started: boolean;
  /** Time left in the cooldown when the challenge could not start. */
  cooldownMs: number;
};

declare class BlockerModule extends NativeModule<{}> {
  isServiceEnabled(): boolean;
  openAccessibilitySettings(): Promise<void>;
  /** Launchable apps, sorted by name. Settings, dialer, launcher and this app are left out. */
  getApps(): Promise<AppInfo[]>;
  /** Blocks right away. Returns false for apps that can never be blocked. */
  blockApp(packageName: string): boolean;
  /** Opens the typing challenge. The app is removed from the list only if it succeeds. */
  requestUnblock(packageName: string): Promise<UnblockRequest>;
}

export default requireNativeModule<BlockerModule>('Blocker');
