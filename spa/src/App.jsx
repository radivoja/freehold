import { Routes, Route, Navigate } from 'react-router-dom'
import Navbar from './components/Navbar'
import Home from './pages/Home'
import Goods from './pages/Goods'
import Marketplace from './pages/Marketplace'
import Orders from './pages/Orders'
import Cart from './pages/Cart'
import SellerOrders from './pages/SellerOrders'
import Sales from './pages/Sales'
import AdminLayout from './pages/admin/AdminLayout'
import AdminOrders from './pages/admin/AdminOrders'
import AdminGoods from './pages/admin/AdminGoods'
import AdminUsers from './pages/admin/AdminUsers'
import AdminPurchases from './pages/admin/AdminPurchases'

import Login from './pages/Login'
import Register from './pages/Register'
import { useAuth } from './auth/AuthContext'

function ProtectedRoute({ children }) {
  const { user, loading } = useAuth()
  if (loading) return <div className="center">Loading...</div>
  if (!user) return <Navigate to="/login" replace />
  return children
}

function AdminRoute({ children }) {
  const { role, loading } = useAuth()
  if (loading) return <div className="center">Loading...</div>
  if (role !== 'ADMIN') return <Navigate to="/" replace />
  return children
}

export default function App() {
  const { user, loading } = useAuth()

  if (loading) return <div className="center">Loading...</div>

  if (!user) {
    return (
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route path="/register" element={<Register />} />
        <Route path="*" element={<Navigate to="/login" replace />} />
      </Routes>
    )
  }

  return (
    <div className="app">
      <Navbar />
      <main className="page">
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="/goods" element={<Goods />} />
          <Route path="/marketplace" element={<Marketplace />} />
          <Route path="/orders" element={<Orders />} />
          <Route path="/seller-orders" element={<SellerOrders />} />
          <Route path="/sales" element={<Sales />} />
          <Route path="/cart" element={<Cart />} />

          <Route path="/admin" element={<AdminRoute><AdminLayout /></AdminRoute>}>
            <Route index element={<Navigate to="orders" replace />} />
            <Route path="orders" element={<AdminOrders />} />
            <Route path="goods" element={<AdminGoods />} />
            <Route path="users" element={<AdminUsers />} />
            <Route path="purchases" element={<AdminPurchases />} />
          </Route>

          <Route path="/login" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
    </div>
  )
}
