export function money(minor: number | null | undefined, currency = "EUR") {
  if (minor == null) return "—"
  return new Intl.NumberFormat("de-DE", { style: "currency", currency }).format(minor / 100)
}

export function percent(value: number) {
  return new Intl.NumberFormat("de-DE", { style: "percent", maximumFractionDigits: 1 }).format(value)
}

export function when(value: string | null | undefined) {
  if (!value) return "—"
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return new Intl.DateTimeFormat("de-DE", {
    dateStyle: "medium",
    timeStyle: "short",
    timeZone: "Europe/Berlin",
  }).format(date) + " CET/CEST"
}

export function planLabel(code: string | null | undefined) {
  if (!code) return "No plan"
  return code.charAt(0) + code.slice(1).toLowerCase()
}
