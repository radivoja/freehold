import { NavLink } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { useCart } from '../cart/CartContext'

export default function Navbar() {
  const { user, role, logout } = useAuth()
  const { itemCount } = useCart()

  return (
    <nav className="navbar">
      <NavLink to="/" className="logo">Freehold</NavLink>
      <div className="nav-links">
        <NavLink to="/goods">Goods</NavLink>
        <NavLink to="/marketplace">Marketplace</NavLink>
        {(role === 'CUSTOMER' || role === 'ADMIN') && (
          <NavLink to="/orders">Orders</NavLink>
        )}
        {role === 'LANDOWNER' && (
          <NavLink to="/seller-orders">Orders</NavLink>
        )}
        {role === 'LANDOWNER' && (
          <NavLink to="/sales">Sales</NavLink>
        )}
        {role === 'CUSTOMER' && (
          <NavLink to="/cart">Cart{itemCount > 0 && ` (${itemCount})`}</NavLink>
        )}
        {role === 'ADMIN' && (
          <NavLink to="/admin">Admin</NavLink>
        )}
      </div>
      {user && (
        <div className="nav-user">
          {role && <span className="role-badge">{role}</span>}
          <span className="user-email">{user.email}</span>
          <button className="sign-out-btn" onClick={logout}>Sign Out</button>
        </div>
      )}
    </nav>
  )
}
