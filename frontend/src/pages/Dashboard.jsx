import { useCallback, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api.js'
import { formatMoney } from '../format.js'
import TransactionList from '../components/TransactionList.jsx'

export default function Dashboard() {
  const [wallet, setWallet] = useState(null)
  const [recent, setRecent] = useState([])
  const [loadError, setLoadError] = useState('')

  const [topUp, setTopUp] = useState({ amount: '', note: '' })
  const [topUpMsg, setTopUpMsg] = useState({ type: '', text: '' })
  const [topUpBusy, setTopUpBusy] = useState(false)

  const [send, setSend] = useState({ toEmail: '', amount: '', note: '' })
  const [sendMsg, setSendMsg] = useState({ type: '', text: '' })
  const [sendBusy, setSendBusy] = useState(false)
  // One key per "attempt". If the request is retried the key stays the same, so money moves only once.
  const idempotencyKey = useRef(crypto.randomUUID())

  const refresh = useCallback(async () => {
    try {
      const [w, page] = await Promise.all([api.wallet(), api.transactions({ size: 5 })])
      setWallet(w)
      setRecent(page.items)
      setLoadError('')
    } catch (err) {
      setLoadError(err.message)
    }
  }, [])

  useEffect(() => {
    refresh()
  }, [refresh])

  const submitTopUp = async (event) => {
    event.preventDefault()
    setTopUpMsg({ type: '', text: '' })
    setTopUpBusy(true)
    try {
      await api.topUp(Number(topUp.amount), topUp.note)
      setTopUp({ amount: '', note: '' })
      setTopUpMsg({ type: 'success', text: 'Money added to your wallet.' })
      await refresh()
    } catch (err) {
      setTopUpMsg({ type: 'error', text: err.message })
    } finally {
      setTopUpBusy(false)
    }
  }

  const submitSend = async (event) => {
    event.preventDefault()
    setSendMsg({ type: '', text: '' })
    setSendBusy(true)
    try {
      await api.transfer(send.toEmail, Number(send.amount), send.note, idempotencyKey.current)
      setSend({ toEmail: '', amount: '', note: '' })
      idempotencyKey.current = crypto.randomUUID() // next transfer is a new attempt
      setSendMsg({ type: 'success', text: 'Money sent successfully.' })
      await refresh()
    } catch (err) {
      // Keep the same key: if the server actually processed it, a retry will not pay twice.
      setSendMsg({ type: 'error', text: err.message })
    } finally {
      setSendBusy(false)
    }
  }

  return (
    <>
      <div className="balance-card">
        <span>Available balance</span>
        <strong>{wallet ? formatMoney(wallet.balance) : '...'}</strong>
        {wallet && <small>{wallet.email}</small>}
      </div>
      {loadError && <p className="error">{loadError}</p>}

      <div className="two-col">
        <section className="card">
          <h2>Send money</h2>
          <form onSubmit={submitSend}>
            <label>
              Receiver email
              <input
                type="email"
                value={send.toEmail}
                onChange={(e) => setSend({ ...send, toEmail: e.target.value })}
                required
              />
            </label>
            <label>
              Amount (₹)
              <input
                type="number"
                min="1"
                step="0.01"
                value={send.amount}
                onChange={(e) => setSend({ ...send, amount: e.target.value })}
                required
              />
            </label>
            <label>
              Note (optional)
              <input
                maxLength={100}
                value={send.note}
                onChange={(e) => setSend({ ...send, note: e.target.value })}
              />
            </label>
            {sendMsg.text && <p className={sendMsg.type}>{sendMsg.text}</p>}
            <button className="btn btn-primary btn-block" disabled={sendBusy}>
              {sendBusy ? 'Sending...' : 'Send money'}
            </button>
          </form>
        </section>

        <section className="card">
          <h2>Add money</h2>
          <p className="muted small">Demo only: no real payment, the amount is simply added to your wallet.</p>
          <form onSubmit={submitTopUp}>
            <label>
              Amount (₹)
              <input
                type="number"
                min="1"
                step="0.01"
                value={topUp.amount}
                onChange={(e) => setTopUp({ ...topUp, amount: e.target.value })}
                required
              />
            </label>
            <label>
              Note (optional)
              <input
                maxLength={100}
                value={topUp.note}
                onChange={(e) => setTopUp({ ...topUp, note: e.target.value })}
              />
            </label>
            {topUpMsg.text && <p className={topUpMsg.type}>{topUpMsg.text}</p>}
            <button className="btn btn-primary btn-block" disabled={topUpBusy}>
              {topUpBusy ? 'Adding...' : 'Add money'}
            </button>
          </form>
        </section>
      </div>

      <section className="card">
        <div className="row-between">
          <h2>Recent activity</h2>
          <Link to="/history">View all</Link>
        </div>
        <TransactionList items={recent} />
      </section>
    </>
  )
}
