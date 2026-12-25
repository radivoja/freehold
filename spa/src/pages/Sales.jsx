import { useState, useEffect, useCallback } from 'react'
import { goodsApi } from '../api'
import { useAuth } from '../auth/AuthContext'

export default function Sales() {
  const { user } = useAuth()
  const [events, setEvents] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  const loadEvents = useCallback(() => {
    if (!user?.sub) return
    setLoading(true)
    goodsApi.getEvents(user.sub)
      .then(data => {
        setEvents(data || [])
        setLoading(false)
      })
      .catch(e => { setError(e.message); setLoading(false) })
  }, [user?.sub])

  useEffect(() => { loadEvents() }, [loadEvents])

  if (error) return <p className="center error">Error: {error}</p>

  return (
    <div>
      <h1>Sales</h1>

      {events.length === 0 && !loading ? (
        <p className="muted">No purchases yet</p>
      ) : (
        <>
          <p className="muted">{events.length} purchases from your goods</p>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Customer</th>
                  <th>Goods</th>
                  <th className="num">Amount</th>
                  <th className="num">Date</th>
                </tr>
              </thead>
              <tbody>
                {loading ? (
                  <tr><td colSpan={4} className="center">Loading...</td></tr>
                ) : (
                  events.map(e => (
                    <tr key={e.eventId}>
                      <td>{e.customerName}</td>
                      <td>{e.goodsName}</td>
                      <td className="num">{e.amount}</td>
                      <td className="muted num">{new Date(e.createdAt).toLocaleString()}</td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </>
      )}
    </div>
  )
}
