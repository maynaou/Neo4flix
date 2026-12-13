export interface Profile {
  id: string;
  username: string;
  email: string;
  role: string;
}

export interface UpdateProfileRequest {
  username?: string;
  email?: string;
  currentPassword?: string;
  newPassword?: string;
}
