import { useEffect, useState } from 'react'
import { api, egp } from '../api.js'
import { Stat } from '../components.jsx'

const purposeLabel = { DONATION: 'Donation', EVENT_TICKET: 'Event ticket' }
const methodLabel = { CARD: 'Card', WALLET: 'Wallet', BANK: 'Bank' }

// Admin: every online payment (donations and event tickets), and full refunds.
export default function PaymentsAdmin({ onChanged }) {
    const [data, setData] = useState(null)
    const [error, setError] = useState('')
    const [filter, setFilter] = useState('ALL')
    const [refunding, setRefunding] = useState(null)

    const load = () =>
        api.payments().then(setData).catch((e) => setError(e.message))
    useEffect(() => { load() }, [])

    if (!data) return error ? <div className="error">{error}</div> : <p className="muted">Loading…</p>

    const shown = data.payments.filter((p) => filter === 'ALL' || p.status === filter)

    return (
        <>
            <div className="section-head">
                <h2>Payments</h2>
                <div className="notification-controls">
                    <label>
                        Show
                        <select value={filter} onChange={(e) => setFilter(e.target.value)}>
                            <option value="ALL">All</option>
                            <option value="SUCCESS">Successful</option>
                            <option value="REFUNDED">Refunded</option>
                            <option value="FAILED">Failed</option>
                        </select>
                    </label>
                    <button onClick={load}>Refresh</button>
                </div>
            </div>
            {error && <div className="error" onClick={() => setError('')}>{error}</div>}
            <div className="stats">
                <Stat label="Collected (net)" value={egp(data.totalCollected)} />
                <Stat label="Refunded" value={egp(data.totalRefunded)} />
                <Stat label="Successful" value={data.successCount} />
                <Stat label="Refunds" value={data.refundCount} />
                <Stat label="Failed" value={data.failedCount} />
            </div>
            {shown.length === 0 ? (
                <p className="muted">No payments to show. Online donations and paid event tickets appear here.</p>
            ) : (
                <div className="table-wrap">
                    <table>
                        <thead>
                        <tr>
                            <th>Date</th><th>Reference</th><th>Payer</th><th>For</th>
                            <th>Method</th><th>Amount</th><th>Status</th><th />
                        </tr>
                        </thead>
                        <tbody>
                        {shown.map((p) => (
                            <tr key={p.id}>
                                <td>{new Date(p.createdAt).toLocaleString()}</td>
                                <td>{p.reference ?? '—'}</td>
                                <td>{p.payerName}<div className="muted">{p.payerEmail}</div></td>
                                <td>
                                    {purposeLabel[p.purpose] ?? p.purpose}
                                    <div className="muted">{p.description}</div>
                                </td>
                                <td>{methodLabel[p.method] ?? p.method}</td>
                                <td>{egp(p.amount)}</td>
                                <td>
                                    <span className={`badge payment-${p.status.toLowerCase()}`}>{p.status}</span>
                                    {p.status === 'REFUNDED' && (
                                        <div className="muted">
                                            {p.refundReference} · {new Date(p.refundedAt).toLocaleDateString()}
                                            {p.refundedBy && <> · by {p.refundedBy}</>}
                                            {p.refundReason && <><br />“{p.refundReason}”</>}
                                        </div>
                                    )}
                                </td>
                                <td className="actions">
                                    {p.status === 'SUCCESS' && (
                                        <button className="danger" onClick={() => setRefunding(p)}>Refund</button>
                                    )}
                                </td>
                            </tr>
                        ))}
                        </tbody>
                    </table>
                </div>
            )}
            {refunding && (
                <RefundForm
                    payment={refunding}
                    onClose={() => setRefunding(null)}
                    onRefund={(reason) =>
                        api.refundPayment(refunding.id, reason).then(() => {
                            setRefunding(null)
                            load()
                            onChanged?.() // donation totals / ticket lists changed
                        })
                    }
                />
            )}
        </>
    )
}

function RefundForm({ payment, onClose, onRefund }) {
    const [reason, setReason] = useState('')
    const [error, setError] = useState('')
    const [busy, setBusy] = useState(false)

    const submit = (e) => {
        e.preventDefault()
        setError('')
        setBusy(true)
        onRefund(reason).catch((err) => { setError(err.message); setBusy(false) })
    }

    return (
        <div className="modal-backdrop" onClick={onClose}>
            <form className="modal" onClick={(e) => e.stopPropagation()} onSubmit={submit}>
                <h2>Refund payment</h2>
                <p>
                    Refund <strong>{egp(payment.amount)}</strong> ({methodLabel[payment.method] ?? payment.method},{' '}
                    {payment.reference}) to {payment.payerName}?
                </p>
                <p className="muted">
                    {payment.purpose === 'DONATION'
                        ? 'The donation will no longer count towards its campaign.'
                        : 'The ticket will be cancelled and the resident can register again.'}{' '}
                    The payer is notified. Refunds are always for the full amount.
                </p>
                <label>Reason (optional)
                    <input value={reason} onChange={(e) => setReason(e.target.value)} maxLength={200} />
                </label>
                {error && <div className="error">{error}</div>}
                <div className="row-end">
                    <button type="button" onClick={onClose}>Cancel</button>
                    <button className="danger" type="submit" disabled={busy}>{busy ? 'Refunding…' : 'Refund'}</button>
                </div>
            </form>
        </div>
    )
}
