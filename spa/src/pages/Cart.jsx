import { useState } from 'react'
import { useCart } from '../cart/CartContext'
import { useAuth } from '../auth/AuthContext'
import { orderApi } from '../api'
import { useNavigate } from 'react-router-dom'

export default function Cart() {
  const { items, totalPrice, updateQuantity, removeItem, clearCart } = useCart()
  const { user } = useAuth()
  const navigate = useNavigate()
  const [placing, setPlacing] = useState(false)
  const [error, setError] = useState(null)

  async function handlePlaceOrder() {
    setPlacing(true)
    setError(null)
    try {
      await orderApi.create({
        customerId: user.sub,
        items: items.map(i => ({
          goodsId: i.goodsId,
          quantity: i.quantity,
          unitPrice: i.unitPrice
        }))
      })
      clearCart()
      navigate('/orders')
    } catch (e) {
      setError(e.message)
    } finally {
      setPlacing(false)
    }
  }

  if (items.length === 0) {
    return (
      <div>
        <h1>Cart</h1>
        <p className="muted">Your cart is empty. Browse the Marketplace to add items.</p>
      </div>
    )
  }

  return (
    <div>
      <h1>Cart</h1>
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Name</th>
              <th>Unit Price</th>
              <th>Quantity</th>
              <th>Subtotal</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {items.map(item => (
              <tr key={item.id}>
                <td>{item.goodsName}</td>
                <td className="num">{item.unitPrice.toFixed(2)} RSD</td>
                <td className="num">
                  <button className="btn-secondary" style={{ padding: '0 0.4rem' }} onClick={() => updateQuantity(item.id, item.quantity - 1)}>-</button>
                  <span style={{ margin: '0 0.5rem' }}>{item.quantity}</span>
                  <button className="btn-secondary" style={{ padding: '0 0.4rem' }} onClick={() => updateQuantity(item.id, item.quantity + 1)}>+</button>
                </td>
                <td className="num">{(item.unitPrice * item.quantity).toFixed(2)} RSD</td>
                <td>
                  <button className="btn-danger-sm" onClick={() => removeItem(item.id)}>Remove</button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <p className="muted"><strong>Total: {totalPrice.toFixed(2)} RSD</strong></p>

      {error && <p className="error">{error}</p>}

      <button className="btn-primary" onClick={handlePlaceOrder} disabled={placing}>
        {placing ? 'Placing Order...' : 'Place Order'}
      </button>
    </div>
  )
}
