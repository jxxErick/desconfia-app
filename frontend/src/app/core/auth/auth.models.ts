export type Role = 'GUARDIAN' | 'PROTECTED';

export interface Member {
  id: number;
  username: string;
  name: string;
  email: string | null;
  role: Role;
  autoHelp: boolean;
  largeText: boolean;
  notifyByEmail: boolean;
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
