
import { useEffect, useState, useRef } from 'react';
import { Link, useLocation } from 'react-router-dom';

import Decimal from 'decimal.js';

import { useAuth } from '../../context/AuthContext';

import { getCustomerAccounts } from '../../services/accountService';
import { getBeneficiaries } from '../../services/beneficiaryService';
import { transferFunds } from '../../services/paymentService';

import {
    formatCurrency,
    maskAccountNumber
} from '../../utils/currencyFormatter';

import '../../styles/fundTransfer.css';

import {
    confirmTransfer,
    transferSuccess,
    transferError
} from '../../utils/transferAlerts';

import '../../styles/transferAlert.css';

const UNCERTAIN_4XX = [408, 409, 429];

const isDefiniteRejection = (error) => {
    const status = error?.response?.status;

    return (
        typeof status === 'number' &&
        status >= 400 &&
        status < 500 &&
        !UNCERTAIN_4XX.includes(status)
    );
};

export default function FundTransfer() {
    const { user } = useAuth();
    const location = useLocation();

    const customerId = user?.customerId;

    const [accounts, setAccounts] = useState([]);
    const [beneficiaries, setBeneficiaries] = useState([]);

    const [fromAccountId, setFromAccountId] = useState(
        String(location.state?.fromAccountId ?? '')
    );

    const [beneficiaryId, setBeneficiaryId] = useState('');
    const [amount, setAmount] = useState('');
    const [reason, setReason] = useState('');

    const [loading, setLoading] = useState(true);
    const [processing, setProcessing] = useState(false);
    const [loadError, setLoadError] = useState('');
    const [error, setError] = useState('');
    const [receipt, setReceipt] = useState(null);
    const [pending, setPending] = useState(null);
    const [refreshCount, setRefreshCount] = useState(0);

    const submittingRef = useRef(false);
    const pendingRef = useRef(null);

    useEffect(() => {
        let active = true;

        const loadData = async () => {
            setLoading(true);
            setLoadError('');

            try {
                if (!customerId) {
                    throw new Error('Customer ID unavailable.');
                }

                const [accountData, beneficiaryData] =
                    await Promise.all([
                        getCustomerAccounts(customerId),
                        getBeneficiaries()
                    ]);

                if (
                    !Array.isArray(accountData) ||
                    !Array.isArray(beneficiaryData)
                ) {
                    throw new Error('Invalid API response.');
                }

                if (!active) {
                    return;
                }

                const activeAccounts = accountData.filter(
                    account => account.status === 'ACTIVE'
                );

                const activeBeneficiaries = beneficiaryData.filter(
                    beneficiary => beneficiary.status === 'ACTIVE'
                );

                setAccounts(activeAccounts);
                setBeneficiaries(activeBeneficiaries);

                setFromAccountId(previous => {
                    const exists = activeAccounts.some(
                        account =>
                            String(account.accountId) === previous
                    );

                    return exists
                        ? previous
                        : String(activeAccounts[0]?.accountId ?? '');
                });

            } catch (error) {
                if (active) {
                    setLoadError(
                        error.response?.data?.message ||
                        error.message ||
                        'Unable to load transfer details.'
                    );
                }
            } finally {
                if (active) {
                    setLoading(false);
                }
            }
        };

        loadData();

        return () => {
            active = false;
        };
    }, [customerId, refreshCount]);

    const selectedAccount = accounts.find(
        account => String(account.accountId) === fromAccountId
    );

    const selectedBeneficiary = beneficiaries.find(
        beneficiary =>
            String(beneficiary.beneficiaryId) === beneficiaryId
    );

    const availableBalance = new Decimal(
        selectedAccount?.balance ?? 0
    );

    const validAmount =
        /^\d+(\.\d{1,2})?$/.test(amount) &&
        new Decimal(amount).greaterThan(0) &&
        new Decimal(amount).lessThanOrEqualTo(
            '99999999999999999.99'
        );

    const remainingBalance = validAmount
        ? availableBalance.minus(amount)
        : availableBalance;

    const validateTransfer = () => {
        if (!selectedAccount) {
            return 'Please select a sender account.';
        }

        if (selectedAccount.status !== 'ACTIVE') {
            return 'Sender account must be active.';
        }

        if (!selectedBeneficiary) {
            return 'Please select a beneficiary.';
        }

        if (selectedBeneficiary.status !== 'ACTIVE') {
            return 'Beneficiary must be active.';
        }

        if (
            selectedAccount.accountNumber &&
            String(selectedAccount.accountNumber) ===
            String(selectedBeneficiary.accountNumber)
        ) {
            return 'Sender and beneficiary account cannot be the same.';
        }

        if (!validAmount) {
            return 'Enter a valid positive amount with up to 2 decimal places.';
        }

        if (new Decimal(amount).greaterThan(availableBalance)) {
            return 'Insufficient account balance.';
        }

        if (
            !Number.isSafeInteger(Number(fromAccountId)) ||
            !Number.isSafeInteger(Number(beneficiaryId)) ||
            Number(fromAccountId) <= 0 ||
            Number(beneficiaryId) <= 0
        ) {
            return 'Invalid account or beneficiary ID.';
        }

        if (!reason.trim()) {
            return 'Please enter a transaction reason.';
        }

        if (reason.trim().length > 255) {
            return 'Transaction reason cannot exceed 255 characters.';
        }

        return '';
    };

    const executeTransfer = async (request) => {
        if (submittingRef.current) {
            return;
        }

        submittingRef.current = true;

        setProcessing(true);
        setError('');

        try {
            const response = await transferFunds(
                request.payload,
                request.key
            );

            if (response?.status !== 'SUCCESS') {
                throw new Error(
                    'Transfer success could not be confirmed.'
                );
            }

            setReceipt({
                ...response,
                reason: response.reason || request.payload.reason
            });

            pendingRef.current = null;
            setPending(null);

            setAmount('');
            setReason('');

            setRefreshCount(previous => previous + 1);

        } 
        catch (error) {

        const status = error.response?.status;
        const data = error.response?.data;

        const validationErrors = Array.isArray(data?.errors)
            ? data.errors.map(item =>
                typeof item === 'string'
                    ? item
                    : item.defaultMessage || item.message
            ).filter(Boolean).join(', ')
            : '';

        const message =
            validationErrors ||
            data?.message ||
            data?.detail ||
            (status === 401 ? 'Session expired. Please login again.' : '') ||
            (status === 403 ? 'You are not authorized to perform this transfer.' : '') ||
            (status === 400 ? 'Invalid transfer request.' : '') ||
            'Transfer could not be confirmed.';

        console.error('Transfer failed:', {
            status: status,
            message: message
        });

        if (isDefiniteRejection(error)) {

            pendingRef.current = null;
            setPending(null);

            setError(
                `Transfer rejected (HTTP ${status}): ${message}`
            );

        } else {

            setError(
                message +
                ' Check transaction status before retrying. ' +
                'Retry only the same payment request.'
            );

        }

    } finally {

        submittingRef.current = false;
        setProcessing(false);

    }

    };

    const handleSubmit = async (event) => {
        event.preventDefault();

        if (
            submittingRef.current ||
            pendingRef.current ||
            loading
        ) {
            return;
        }

        setError('');

        const validationError = validateTransfer();

        if (validationError) {
            setError(validationError);
            return;
        }

        const confirmation = await confirmTransfer({
            amount: amount,
            fromAccount: "XXXX " + selectedAccount.accountNumber.slice(-4),
            beneficiary: selectedBeneficiary.beneficiaryName,
            toAccount: "XXXX " + selectedBeneficiary.accountNumber.slice(-4),
            balance: selectedAccount.balance,
            remainingBalance: remainingBalance,
            reason: reason
        });

        if (!confirmation.isConfirmed) {
            return;
        }

        const request = {
            key: crypto.randomUUID(),
            payload: {
                fromAccountId: Number(fromAccountId),
                beneficiaryId: Number(beneficiaryId),
                amount: new Decimal(amount).toFixed(2),
                reason: reason.trim()
            }
        };

        pendingRef.current = request;
        setPending(request);

        await executeTransfer(request);
    };

    const handleRetry = async () => {
        if (pendingRef.current) {
            await executeTransfer(pendingRef.current);
        }
    };

    if (receipt) {
        return (
            <div className="transfer-container">
                <div className="transfer-card text-center">

                    <i className="bi bi-check-circle-fill transfer-success-icon" />

                    <h2 className="mt-3">Transfer Successful</h2>

                    <h1 className="text-success my-4">
                        {formatCurrency(receipt.amount)}
                    </h1>

                    <div className="transfer-detail-row">
                        <span>Transaction ID</span>
                        <strong>{receipt.transactionId}</strong>
                    </div>

                    <div className="transfer-detail-row">
                        <span>Reference Number</span>
                        <strong>{receipt.referenceNumber}</strong>
                    </div>

                    <div className="transfer-detail-row">
                        <span>Receiver Account</span>
                        <strong>
                            {maskAccountNumber(receipt.toAccountNumber)}
                        </strong>
                    </div>

                    <div className="transfer-detail-row">
                        <span>Transaction Reason</span>
                        <strong>{receipt.reason || 'N/A'}</strong>
                    </div>

                    <div className="transfer-detail-row">
                        <span>Remaining Balance</span>
                        <strong>
                            {formatCurrency(receipt.remainingBalance)}
                        </strong>
                    </div>

                    <div className="transfer-detail-row">
                        <span>Status</span>
                        <span className="badge bg-success">SUCCESS</span>
                    </div>

                    <div className="d-flex flex-wrap gap-3 mt-4">
                        <Link
                            to="/customer/dashboard"
                            className="btn btn-outline-primary flex-fill"
                        >
                            Back to Dashboard
                        </Link>

                        <button
                            type="button"
                            className="btn btn-primary flex-fill"
                            onClick={() => {
                                setReceipt(null);
                                setBeneficiaryId('');
                                setAmount('');
                                setReason('');
                                setRefreshCount(previous => previous + 1);
                            }}
                        >
                            New Transfer
                        </button>
                    </div>

                </div>
            </div>
        );
    }

    if (loading && !pending) {
        return (
            <div className="text-center py-5">
                <div className="spinner-border text-primary" />
                <p className="mt-3">
                    Loading transfer details...
                </p>
            </div>
        );
    }

    return (
        <div className="transfer-container">

            <div className="transfer-header">
                <h2>Fund Transfer</h2>
                <p>
                    Send money securely to your beneficiaries
                </p>
            </div>

            {loadError && (
                <div className="alert alert-danger">
                    {loadError}

                    <button
                        type="button"
                        className="btn btn-outline-danger ms-2"
                        disabled={processing || Boolean(pending)}
                        onClick={() =>
                            setRefreshCount(previous => previous + 1)
                        }
                    >
                        Try Again
                    </button>
                </div>
            )}

            {error && (
                <div className="alert alert-danger" role="alert">
                    {error}
                </div>
            )}

            {pending && (
                <div className="alert alert-warning">
                    <strong>
                        Payment request pending confirmation
                    </strong>

                    <p className="mt-2">
                        Amount: {formatCurrency(pending.payload.amount)}
                    </p>

                    <p>
                        Reason: {pending.payload.reason}
                    </p>

                    <button
                        type="button"
                        className="btn btn-warning"
                        disabled={processing}
                        onClick={handleRetry}
                    >
                        {processing
                            ? 'Processing...'
                            : 'Retry Same Transfer'}
                    </button>
                </div>
            )}

            <div className="transfer-card">

                <div className="transfer-balance">
                    <p>Available Balance</p>
                    <h1>
                        {formatCurrency(availableBalance.toFixed(2))}
                    </h1>
                </div>

                {accounts.length === 0 && (
                    <div className="alert alert-warning">
                        No active bank accounts available.
                    </div>
                )}

                {beneficiaries.length === 0 && (
                    <div className="alert alert-warning">
                        No active beneficiaries available.

                        <Link
                            to="/customer/beneficiaries"
                            className="ms-2"
                        >
                            Manage Beneficiaries
                        </Link>
                    </div>
                )}

                <form onSubmit={handleSubmit}>
                    <fieldset
                        disabled={
                            processing ||
                            Boolean(pending) ||
                            Boolean(loadError)
                        }
                    >

                        <div className="mb-4">
                            <label
                                htmlFor="fromAccount"
                                className="form-label"
                            >
                                From Account
                            </label>

                            <select
                                id="fromAccount"
                                className="form-select"
                                value={fromAccountId}
                                onChange={event =>
                                    setFromAccountId(event.target.value)
                                }
                                required
                            >
                                <option value="">
                                    Select Account
                                </option>

                                {accounts.map(account => (
                                    <option
                                        key={account.accountId}
                                        value={account.accountId}
                                    >
                                        {account.accountType}
                                        {' - '}
                                        {maskAccountNumber(account.accountNumber)}
                                        {' - '}
                                        {formatCurrency(account.balance)}
                                    </option>
                                ))}
                            </select>
                        </div>

                        <div className="mb-4">
                            <label
                                htmlFor="beneficiary"
                                className="form-label"
                            >
                                Select Beneficiary
                            </label>

                            <select
                                id="beneficiary"
                                className="form-select"
                                value={beneficiaryId}
                                onChange={event =>
                                    setBeneficiaryId(event.target.value)
                                }
                                required
                            >
                                <option value="">
                                    Select Beneficiary
                                </option>

                                {beneficiaries.map(beneficiary => (
                                    <option
                                        key={beneficiary.beneficiaryId}
                                        value={beneficiary.beneficiaryId}
                                    >
                                        {beneficiary.beneficiaryName}
                                        {' - '}
                                        {maskAccountNumber(beneficiary.accountNumber)}
                                    </option>
                                ))}
                            </select>
                        </div>

                        <div className="mb-3">
                            <label
                                htmlFor="transferAmount"
                                className="form-label"
                            >
                                Transfer Amount
                            </label>

                            <div className="input-group">
                                <span className="input-group-text">
                                    ₹
                                </span>

                                <input
                                    id="transferAmount"
                                    type="text"
                                    inputMode="decimal"
                                    className="form-control"
                                    placeholder="Enter amount"
                                    value={amount}
                                    onChange={event =>
                                        setAmount(event.target.value)
                                    }
                                    required
                                />
                            </div>
                        </div>

                        <div className="mb-4">
                            <label
                                htmlFor="transactionReason"
                                className="form-label"
                            >
                                Transaction Reason
                            </label>

                            <textarea
                                id="transactionReason"
                                className="form-control"
                                rows="3"
                                maxLength="255"
                                placeholder="Enter reason for this transfer"
                                value={reason}
                                onChange={event =>
                                    setReason(event.target.value)
                                }
                                required
                            />

                            <small className="text-muted">
                                {reason.length}/255 characters
                            </small>
                        </div>

                        <div className="transfer-summary">

                            <div className="transfer-detail-row">
                                <span>Available Balance</span>
                                <strong>
                                    {formatCurrency(availableBalance.toFixed(2))}
                                </strong>
                            </div>

                            <div className="transfer-detail-row">
                                <span>Transfer Amount</span>
                                <strong>
                                    {formatCurrency(validAmount ? amount : 0)}
                                </strong>
                            </div>

                            <div className="transfer-detail-row">
                                <span>Remaining Balance</span>
                                <strong
                                    className={
                                        remainingBalance.isNegative()
                                            ? 'text-danger'
                                            : 'text-success'
                                    }
                                >
                                    {formatCurrency(remainingBalance.toFixed(2))}
                                </strong>
                            </div>

                        </div>

                        <button
                            type="submit"
                            className="btn btn-primary w-100 mt-4"
                            disabled={
                                processing ||
                                accounts.length === 0 ||
                                beneficiaries.length === 0 ||
                                Boolean(pending) ||
                                Boolean(loadError)
                            }
                        >
                            <i className="bi bi-arrow-left-right me-2" />

                            {processing
                                ? 'Processing Transfer...'
                                : 'Transfer Money'}
                        </button>

                    </fieldset>
                </form>

            </div>
        </div>
    );
}
