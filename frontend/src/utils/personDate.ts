export function splitDate(value?: string) {
  const [, year = '', month = '', day = ''] = value?.match(/^([+-]?\d+)-(\d{2})-(\d{2})$/) ?? []
  return { day, month, year }
}

export type DateParts = ReturnType<typeof splitDate>

// An empty date is optional. A partially entered or impossible date is invalid.
export function parseDate(parts: DateParts): string | undefined | null {
  const day = parts.day.trim()
  const month = parts.month.trim()
  const year = parts.year.trim()
  if (!day && !month && !year) return undefined
  if (!/^\d{1,2}$/.test(day) || !/^\d{1,2}$/.test(month) || !/^[+-]?\d{1,9}$/.test(year)) return null

  const y = Number(year)
  const leapYear = y % 4 === 0 && (y % 100 !== 0 || y % 400 === 0)
  const daysPerMonth = [31, leapYear ? 29 : 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31]
  const maxDay = daysPerMonth[Number(month) - 1]
  if (y === 0 || maxDay === undefined || Number(day) < 1 || Number(day) > maxDay) return null

  const sign = y < 0 ? '-' : y > 9999 ? '+' : ''
  return sign + String(Math.abs(y)).padStart(4, '0') + '-' + month.padStart(2, '0') + '-' + day.padStart(2, '0')
}
