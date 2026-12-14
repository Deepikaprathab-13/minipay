// Small helpers to show money and dates nicely.
const money = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' })

export function formatMoney(value) {
  return money.format(Number(value))
}

export function formatDate(iso) {
  return new Date(iso).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' })
}
