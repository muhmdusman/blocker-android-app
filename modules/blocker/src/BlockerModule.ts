import { NativeModule, requireNativeModule } from 'expo';

export type AppInfo = {
  packageName: string;
  label: string;
  blocked: boolean;
};

export type BlockRules = {
  /** Blocked domains, for example "youtube.com". Subdomains are blocked too. */
  sites: string[];
  /** Blocked keywords, lowercase. They match anywhere in a browser's address. */
  keywords: string[];
  /** True while the adult content filter is on. */
  adult: boolean;
};

export type PrivateDns = {
  /** The Private DNS hostname Android uses right now, or "" when off, automatic or offline. */
  hostname: string;
  /** True when it is Cloudflare for Families (family.cloudflare-dns.com). */
  familyFilter: boolean;
  /** False below Android 9, where Private DNS doesn't exist. */
  supported: boolean;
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
  getRules(): BlockRules;
  getPrivateDns(): PrivateDns;
  /** Opens Network & internet, where Private DNS is set. */
  openNetworkSettings(): Promise<void>;
  /** Turns the adult filter on right away. */
  enableAdultFilter(): void;
  /** Opens the typing challenge. The filter turns off only if it succeeds. */
  requestDisableAdultFilter(): Promise<UnblockRequest>;
  /** Blocks right away. Returns false for apps that can never be blocked. */
  blockApp(packageName: string): boolean;
  /** Blocks right away. Returns the stored domain, or null if the input is not a domain. */
  addSite(input: string): string | null;
  /** Blocks right away. Returns the stored keyword, or null if it has fewer than 3 characters. */
  addKeyword(input: string): string | null;
  /** Opens the typing challenge. The rule is removed only if it succeeds. */
  requestUnblock(packageName: string): Promise<UnblockRequest>;
  requestRemoveSite(domain: string): Promise<UnblockRequest>;
  requestRemoveKeyword(keyword: string): Promise<UnblockRequest>;
}

export default requireNativeModule<BlockerModule>('Blocker');
