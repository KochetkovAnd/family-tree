// Single source of truth for the gender colors, so the placeholder photo and
// the always-on card accent (PersonNode.vue) can't drift apart.
export function genderColor(gender: 'MALE' | 'FEMALE' | null): string {
  if (gender === 'MALE') return '#3b6ea5'
  if (gender === 'FEMALE') return '#b5548a'
  return '#6b7280'
}

export function initialsOf(firstName: string, lastName: string): string {
  return `${firstName[0] ?? ''}${lastName[0] ?? ''}`.toUpperCase()
}
