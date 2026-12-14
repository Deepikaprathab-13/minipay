import { useEffect, useState } from 'react'
import { api } from '../api.js'
import TransactionList from '../components/TransactionList.jsx'

const FILTERS = [
  { value: '', label: 'All' },
  { value: 'TRANSFER', label: 'Transfers' },
  { value: 'TOPUP', label: 'Top-ups' },
]

export default function History() {
  const [type, setType] = useState('')
  const [page, setPage] = useState(0)
  const [data, setData] = useState(null)
  const [error, setError] = useState('')

  useEffect(() => {
    let cancelled = false
    api
      .transactions({ type, page, size: 10 })
      .then((result) => {
        if (!cancelled) {
          setData(result)
          setError('')
        }
      })
      .catch((err) => {
        if (!cancelled) setError(err.message)
      })
    return () => {
      cancelled = true
    }
  }, [type, page])

  const changeFilter = (value) => {
    setType(value)
    setPage(0)
  }

  return (
    <>
      <div className="page-head">
        <h1>Transaction history</h1>
        <div className="segmented">
          {FILTERS.map((f) => (
            <button
              key={f.value}
              className={type === f.value ? 'seg active' : 'seg'}
              onClick={() => changeFilter(f.value)}
            >
              {f.label}
            </button>
          ))}
        </div>
      </div>
      {error && <p className="error">{error}</p>}
      <section className="card">
        {data ? <TransactionList items={data.items} /> : <p className="muted">Loading...</p>}
        {data && data.totalPages > 1 && (
          <div className="pager">
            <button className="btn btn-ghost" disabled={page === 0} onClick={() => setPage(page - 1)}>
              Previous
            </button>
            <span className="muted">
              Page {data.page + 1} of {data.totalPages}
            </span>
            <button
              className="btn btn-ghost"
              disabled={page + 1 >= data.totalPages}
              onClick={() => setPage(page + 1)}
            >
              Next
            </button>
          </div>
        )}
      </section>
    </>
  )
}
