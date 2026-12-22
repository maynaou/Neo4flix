export interface Profile {
  id: string;
  username: string;
  email: string;
  role: string;
  twoFactorEnabled: boolean;
}

export interface UpdateProfileRequest {
  username?: string;
  email?: string;
  currentPassword?: string;
  newPassword?: string;
}

export interface TwoFactorStatus {
  enabled: boolean;
}

export interface TwoFactorSetup {
  secret: string;
  otpauthUri: string;
}
