export type Role = 'GUARDIAN' | 'PROTECTED';

export interface Member {
  id: number;
  username: string;
  name: string;
  email: string | null;
  role: Role;
  autoHelp: boolean;
  largeText: boolean;
  highContrast: boolean;
  notifyByEmail: boolean;
  /** Who a protected member asks for help ("Perguntar pro Erick"). */
  guardianName: string | null;
}

export interface AuthStatus {
  setupRequired: boolean;
  user: Member | null;
}

export interface Credentials {
  username: string;
  password: string;
}

export interface SetupRequest {
  name: string;
  username: string;
  email: string;
  password: string;
  confirmation: string;
}

/** What the invite link page shows before the person picks a username. */
export interface InvitePreview {
  name: string;
  role: Role;
  invitedBy: string;
}

export interface AcceptInviteRequest {
  username: string;
  email: string;
  password: string;
  confirmation: string;
}

/** Each member's own settings (RNF03, RF34). */
export interface Preferences {
  largeText: boolean;
  highContrast: boolean;
  notifyByEmail: boolean;
  email: string | null;
}
