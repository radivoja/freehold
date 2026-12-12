import { useState, useEffect, useCallback } from 'react'
import { orderApi } from '../api'
import { useAuth } from '../auth/AuthContext'

const PAGE_SIZE = 10

export default function SellerOrders() {
  const { user } = useAuth()
  const [orders, setOrders] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [sort, setSort] = useState('createdAt')
  const [direction, setDirection] = useState('desc')
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)

  const loadOrders = useCallback(() => {
    if (!user?.sub) return
    setLoading(true)
    orderApi.getBySeller(user.sub, { page, size: PAGE_SIZE, sort, direction })
      .then(data => {
        setOrders(data.content || [])
        setTotalPages(data.totalPages || 0)
        setTotalElements(data.totalElements || 0)
        setLoading(false)
      })
      .catch(e => { setError(e.message); setLoading(false) })
  }, [user?.sub, page, sort, direction])

  useEffect(() => { loadOrders() }, [loadOrders])
  useEffect(() => { setPage(0) }, [sort, direction])

  function handleSort(col) {
    if (sort === col) setDirection(d => d === 'asc' ? 'desc' : 'asc')
    else { setSort(col); setDirection('asc') }
  }

  function sortIcon(col) {
    if (sort !== col) return ' ↕'
    return direction === 'asc' ? ' ↑' : ' ↓'
  }

  if (error) return <p className="center error">Error: {error}</p>

  return (
    <div>
      <h1>Incoming Orders</h1>

      {totalElements === 0 && !loading ? (
        <p className="muted">No orders for your goods yet</p>
      ) : (
        <>
          <p className="muted">
            {totalElements} orders containing your goods
            {totalPages > 1 && ` · Page ${page + 1} of ${totalPages}`}
          </p>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Your Items</th>
                  <th className="sortable" onClick={() => handleSort('totalPrice')}>Order Total{sortIcon('totalPrice')}</th>
                  <th className="sortable" onClick={() => handleSort('status')}>Status{sortIcon('status')}</th>
                  <th className="sortable" onClick={() => handleSort('createdAt')}>Created{sortIcon('createdAt')}</th>
                </tr>
              </thead>
              <tbody>
                {loading ? (
                  <tr><td colSpan={4} className="center">Loading...</td></tr>
                ) : orders.length === 0 ? (
                  <tr><td colSpan={4} className="center">No orders found</td></tr>
                ) : (
                  orders.map(o => (
                    <tr key={o.id}>
                      <td>{o.items?.filter(i => i.sellerId === user.sub).map(i => `${i.goodsName} x${i.quantity}`).join(', ')}</td>
                      <td className="num">{o.totalPrice?.toFixed(2)} RSD</td>
                      <td><span className={`status status-${o.status?.toLowerCase()}`}>{o.status}</span></td>
                      <td className="muted">{new Date(o.createdAt).toLocaleString()}</td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
          {totalPages > 1 && (
            <div className="pagination">
              <button className="btn-secondary" disabled={page === 0} onClick={() => setPage(p => p - 1)}>← Prev</button>
              <span className="muted">Page {page + 1} of {totalPages}</span>
              <button className="btn-secondary" disabled={page >= totalPages - 1} onClick={() => setPage(p => p + 1)}>Next →</button>
            </div>
          )}
        </>
      )}
    </div>
  )
}
