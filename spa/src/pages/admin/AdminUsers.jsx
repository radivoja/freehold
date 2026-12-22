import { useState, useEffect } from 'react'
import { adminApi } from '../../api'

export default function AdminUsers() {
  const [users, setUsers] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  useEffect(() => {
    adminApi.getUsers()
      .then(data => { setUsers(data); setLoading(false) })
      .catch(e => { setError(e.message); setLoading(false) })
  }, [])

  if (error) return <p className="center error">Error: {error}</p>

  return (
    <div>
      <p className="muted">{users.length} users</p>
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Email</th>
              <th>Role</th>
              <th>Created</th>
            </tr>
          </thead>
          <tbody>
            {loading ? (
              <tr><td colSpan={3} className="center">Loading...</td></tr>
            ) : users.length === 0 ? (
              <tr><td colSpan={3} className="center">No users</td></tr>
            ) : (
              users.map(u => (
                <tr key={u.sub}>
                  <td>{u.email}</td>
                  <td><span className="tag">{u.role || '—'}</span></td>
                  <td className="muted">{u.createdAt ? new Date(u.createdAt).toLocaleString() : '—'}</td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
    </div>
  )
}
