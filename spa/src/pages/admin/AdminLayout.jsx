import { NavLink, Outlet } from 'react-router-dom'

export default function AdminLayout() {
  return (
    <div>
      <h1>Admin Panel</h1>
      <div className="admin-tabs">
        <NavLink to="/admin/orders" className={({ isActive }) => isActive ? 'admin-tab active' : 'admin-tab'}>Orders</NavLink>
        <NavLink to="/admin/goods" className={({ isActive }) => isActive ? 'admin-tab active' : 'admin-tab'}>Goods</NavLink>
        <NavLink to="/admin/users" className={({ isActive }) => isActive ? 'admin-tab active' : 'admin-tab'}>Users</NavLink>
        <NavLink to="/admin/purchases" className={({ isActive }) => isActive ? 'admin-tab active' : 'admin-tab'}>Purchases</NavLink>
      </div>
      <Outlet />
    </div>
  )
}
