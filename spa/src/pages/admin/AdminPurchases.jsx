import { useState, useEffect, useCallback } from 'react'
import { adminApi } from '../../api'

function todayString() {
  return new Date().toISOString().slice(0, 10)
}

export default function AdminPurchases() {
  const [events, setEvents] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [date, setDate] = useState(todayString)

  const loadEvents = useCallback(() => {
    setLoading(true)
    adminApi.getEventsByDate(date)
      .then(data => {
        setEvents(data || [])
        setLoading(false)
      })
      .catch(e => { setError(e.message); setLoading(false) })
  }, [date])

  useEffect(() => { loadEvents() }, [loadEvents])

  if (error) return <p className="center error">Error: {error}</p>

  return (
    <div>
      <div style={{ display: 'flex', alignItems: 'center', gap: '1rem', marginBottom: '1rem' }}>
        <label>Date:</label>
        <input type="date" value={date} onChange={e => setDate(e.target.value)} />
      </div>
      <p className="muted">{events.length} purchases on {date}</p>
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Customer</th>
              <th>Landowner</th>
              <th>Goods</th>
              <th className="num">Amount</th>
              <th className="num">Time</th>
            </tr>
          </thead>
          <tbody>
            {loading ? (
              <tr><td colSpan={5} className="center">Loading...</td></tr>
            ) : events.length === 0 ? (
              <tr><td colSpan={5} className="center">No purchases on this date</td></tr>
            ) : (
              events.map(e => (
                <tr key={e.eventId}>
                  <td>{e.customerName}</td>
                  <td className="muted" style={{ fontSize: '0.78rem' }}>{e.landownerId.substring(0, 8)}…</td>
                  <td>{e.goodsName}</td>
                  <td className="num">{e.amount}</td>
                  <td className="muted num">{new Date(e.createdAt).toLocaleTimeString()}</td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
    </div>
  )
}
