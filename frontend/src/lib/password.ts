/**
 * Zasady długości hasła — te same co w backendzie (`identity.domain.PasswordPolicy`, który je wymusza).
 * Długość liczymy w znakach (code points), jak backend, a nie w jednostkach UTF-16 (`string.length`).
 */
export const PASSWORD_MIN = 12;
export const PASSWORD_MAX = 128;

export function isAcceptablePasswordLength(password: string) {
  const length = [...password].length;
  return length >= PASSWORD_MIN && length <= PASSWORD_MAX;
}
