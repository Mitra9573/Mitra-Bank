import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import Swal from 'sweetalert2';
import '../../styles/transfer.css';
import { useAuth } from '../../context/AuthContext';
import { getErrorMessage } from '../../utils/errorHandler';
import { getTransferOptions, transferMoney } from '../../services/transferService';
import { toPaise, formatPaise, decimalAmount, searchBeneficiaries } from '../../utils/transferValidation';
import { acquireTransferAttempt, clearTransferAttempt } from '../../utils/transferAttempt';

export default function Transfer() {
    const { user } = useAuth();
    const [accounts, setAccounts] = useState([]);
    const [beneficiaries, setBeneficiaries] = useState([]);
    const [fromAccountId, setFromAccountId] = useState('');
    const [beneficiaryId, setBeneficiaryId] = useState('');
    const [search, setSearch] = useState('');
    const [amount, setAmount] = useState('');
    const [reason, setReason] = useState('');
    const [loading, setLoading] = useState(true);
    const [submitting, setSubmitting] = useState(false);
    const [error, setError] = useState('');
    const [success, setSuccess] = useState('');
    const [reload, setReload] = useState(0);
    const busy = useRef(false);

    useEffect(() => {
        const controller = new AbortController();
        let active = true;
        setLoading(true);
        getTransferOptions(controller.signal).then(data => {
            if (!active) return;
            const nextAccounts = Array.isArray(data?.accounts) ? data.accounts : [];
            const nextBeneficiaries = Array.isArray(data?.beneficiaries) ? data.beneficiaries : [];
            setAccounts(nextAccounts); setBeneficiaries(nextBeneficiaries);
            setFromAccountId(previous => nextAccounts.some(a => String(a.accountId) === previous)
                ? previous : String(nextAccounts[0]?.accountId ?? ''));
            setBeneficiaryId(previous => nextBeneficiaries.some(b => String(b.beneficiaryId) === previous)
                ? previous : '');
        }).catch(err => { if (active) setError(getErrorMessage(err)); })
          .finally(() => { if (active) setLoading(false); });
        return () => { active = false; controller.abort(); };
    }, [reload]);

    const account = accounts.find(a => String(a.accountId) === fromAccountId);
    const beneficiary = beneficiaries.find(b => String(b.beneficiaryId) === beneficiaryId);
    const visible = searchBeneficiaries(beneficiaries, search);
    const balance = account ? toPaise(account.balance) : null;
    const value = toPaise(amount);
    const remaining = balance !== null && value !== null ? balance - value : null;

    async function insufficient(available, requested) {
        // Only text is inserted into the popup, never HTML returned by an API.
        await Swal.fire({
            icon: 'warning', title: 'Insufficient Balance',
            text: 'Available balance: ' + formatPaise(available)
                + '\nRequested amount: ' + formatPaise(requested)
                + (available !== null && requested !== null && requested > available
                    ? '\nAdditional funds required: ' + formatPaise(requested - available) : ''),
            confirmButtonText: 'OK', customClass: { popup: 'bank-alert-popup' }
        });
    }

    async function handleTransfer(event) {
        event.preventDefault();
        if (busy.current) return;
        setError(''); setSuccess('');
        if (!account || !beneficiary) { setError('Select a source account and beneficiary.'); return; }
        if (value === null || value <= 0n) {
            setError('Enter a positive amount with at most 13 integer digits and two decimal places.'); return;
        }
        if (!reason.trim() || reason.trim().length > 255) {
            setError('Enter a transaction reason (maximum 255 characters).'); return;
        }
        const sourceId = Number(fromAccountId);
        const targetId = Number(beneficiaryId);
        if (!Number.isSafeInteger(sourceId) || !Number.isSafeInteger(targetId) || sourceId <= 0 || targetId <= 0) {
            setError('Invalid account or beneficiary ID. Reload the page.'); return;
        }

        busy.current = true; setSubmitting(true);
        let key;
        let reused = false;
        try {
            // Displayed balance is a snapshot. A replay of a committed transfer must
            // reach the backend even if the account balance has subsequently changed.
            // The backend checks the latest balance inside its locked transaction.
            const confirmation = await Swal.fire({
                title: 'Confirm transfer', icon: 'question',
                text: formatPaise(value) + ' to ' + beneficiary.beneficiaryName
                    + ' (account ending ' + String(beneficiary.accountNumber).slice(-4) + ')',
                confirmButtonText: 'Confirm', showCancelButton: true,
                cancelButtonText: 'Cancel', customClass: { popup: 'bank-alert-popup' }
            });
            if (!confirmation.isConfirmed) return;
            const request = {
                fromAccountId: sourceId, beneficiaryId: targetId,
                // Maximum 13 integer digits and two decimals is within safe paise range.
                amount: Number(decimalAmount(value)), reason: reason.trim()
            };
            ({ key, reused } = await acquireTransferAttempt(user?.customerId, request));
            const response = await transferMoney(request, key);
            if (response?.status !== 'SUCCESS' || !response?.referenceNumber) {
                setError('Transfer response could not be confirmed. Check history or retry the original details with the same key.');
                return;
            }
            clearTransferAttempt(user.customerId, key);
            setSuccess('Transfer completed. Reference: ' + response.referenceNumber);
            setAmount(''); setReason(''); setReload(n => n + 1);
        } catch (err) {
            const data = err.response?.data;
            if (data?.code === 'INSUFFICIENT_BALANCE') {
                if (key) clearTransferAttempt(user?.customerId, key);
                const available = toPaise(data.details?.availableBalance);
                const requested = toPaise(data.details?.requestedAmount) ?? value;
                await insufficient(available, requested);
                setReload(n => n + 1);
            } else if (!key) {
                setError(err.message || 'Unable to prepare transfer.');
            } else {
                const status = err.response?.status;
                // A first-attempt definite client rejection can be corrected and resubmitted.
                // A previously ambiguous attempt is never cleared based on an unrelated failure.
                if (!reused && [400, 401, 403, 404, 409, 413, 415, 422, 429].includes(status)
                    && !['IDEMPOTENCY_CONFLICT', 'TRANSFER_PENDING'].includes(data?.code)) {
                    clearTransferAttempt(user?.customerId, key);
                }
                // Keep the original key when response/commit is uncertain, including
                // timeouts and 5xx. Never silently send a new logical transfer.
                setError(getErrorMessage(err) + ' Check transaction history before retrying; retry the original details.');
            }
        } finally { busy.current = false; setSubmitting(false); }
    }

    if (loading) return <div className="transfer-loading">Loading transfer details...</div>;

    return (
        <div className="transfer-container">
            <div className="transfer-header"><h2>Fund Transfer</h2><p>Send money securely to your beneficiaries</p></div>
            {error && <div className="transfer-error" role="alert">{error} <Link to="/customer/transactions">View transaction history</Link></div>}
            {success && <div className="transfer-success" role="status">{success}</div>}
            <div className="transfer-card">
                <div className="balance-card"><span>Available Balance</span><h1>{formatPaise(balance)}</h1></div>
                <form onSubmit={handleTransfer} noValidate>
                    <div className="transfer-grid">
                        <div className="transfer-form-fields">
                            <label htmlFor="fromAccountId">From Account</label>
                            <select id="fromAccountId" value={fromAccountId} onChange={e => setFromAccountId(e.target.value)} disabled={submitting}>
                                <option value="">Select Account</option>
                                {accounts.map(a => <option key={a.accountId} value={a.accountId}>
                                    {a.accountType} - XXXX XXXX {String(a.accountNumber).slice(-4)} - {formatPaise(toPaise(a.balance))}
                                </option>)}
                            </select>
                            <label htmlFor="beneficiarySearch">Search Beneficiary</label>
                            <input id="beneficiarySearch" type="search" className="form-control mb-2"
                                placeholder="Search name, account or bank" value={search}
                                onChange={e => setSearch(e.target.value)} disabled={submitting}/>
                            <label htmlFor="beneficiaryId">Select Beneficiary</label>
                            <select id="beneficiaryId" value={beneficiaryId} disabled={submitting}
                                onChange={e => setBeneficiaryId(e.target.value)}>
                                <option value="">Select Beneficiary</option>
                                {beneficiary && !visible.some(b => String(b.beneficiaryId) === beneficiaryId) &&
                                    <option value={beneficiaryId}>{beneficiary.beneficiaryName} - XXXX {String(beneficiary.accountNumber).slice(-4)}</option>}
                                {visible.map(b => <option key={b.beneficiaryId} value={b.beneficiaryId}>
                                    {b.beneficiaryName} - XXXX XXXX {String(b.accountNumber).slice(-4)} ({b.bankName})
                                </option>)}
                            </select>
                            {!visible.length && <small className="text-secondary">No matching beneficiaries.</small>}
                            <label htmlFor="amount">Transfer Amount</label>
                            <div className="amount-input"><span>₹</span>
                                <input id="amount" type="text" inputMode="decimal" placeholder="0.00"
                                    value={amount} onChange={e => setAmount(e.target.value)}
                                    disabled={submitting} required/>
                            </div>
                        </div>
                        <div className="transfer-summary">
                            <div><span>Available Balance</span><strong>{formatPaise(balance)}</strong></div>
                            <div><span>Transfer Amount</span><strong>{formatPaise(value)}</strong></div>
                            <div><span>Remaining Balance (estimated)</span>
                                <strong className={remaining !== null && remaining < 0n ? 'negative-balance' : 'positive-balance'}>{formatPaise(remaining)}</strong>
                            </div>
                        </div>
                    </div>
                    <label htmlFor="reason">Transaction Reason</label>
                    <textarea id="reason" rows={3} maxLength={255} value={reason}
                        onChange={e => setReason(e.target.value)} placeholder="Enter transaction reason"
                        disabled={submitting} required/>
                    <small>{reason.length}/255 characters</small>
                    <button type="submit" disabled={submitting || !accounts.length || !beneficiaries.length}>
                        {submitting ? 'Processing Transfer...' : '⇄ Transfer Money'}
                    </button>
                </form>
            </div>
        </div>
    );
}
