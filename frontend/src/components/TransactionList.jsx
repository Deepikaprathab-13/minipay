import { formatDate, formatMoney } from '../format.js'

// Shows a list of transactions. CREDIT = money in (green), DEBIT = money out (red).
export default function TransactionList({ items }) {
  if (items.length === 0) {
    return <p className="muted">No transactions yet.</p>
  }
  return (
    <ul className="tx-list">
      {items.map((t) => {
        const credit = t.direction === 'CREDIT'
        const title =
          t.type === 'TOPUP'
            ? 'Money added'
            : credit
              ? `Received from ${t.counterpartyName}`
              : `Sent to ${t.counterpartyName}`
        return (
          <li key={t.id} className="tx-item">
            <div className={credit ? 'tx-icon tx-in' : 'tx-icon tx-out'}>{credit ? '↓' : '↑'}</div>
            <div className="tx-main">
              <strong>{title}</strong>
              <small className="muted">
                {formatDate(t.createdAt)}
                {t.note ? ` · "${t.note}"` : ''}
              </small>
            </div>
            <div className={credit ? 'tx-amount amount-in' : 'tx-amount amount-out'}>
              {credit ? '+' : '-'}
              {formatMoney(t.amount)}
            </div>
          </li>
        )
      })}
    </ul>
  )
}
