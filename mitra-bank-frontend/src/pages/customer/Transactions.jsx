import { useEffect, useState } from 'react';

import { Link } from 'react-router-dom';

import {
    getTransactions
} from '../../services/transactionService';

import {
    formatCurrency
} from '../../utils/currencyFormatter';

import '../../styles/transactions.css';

export default function Transactions() {

    const [transactions, setTransactions] = useState([]);

    const [loading, setLoading] = useState(true);

    const [error, setError] = useState('');

    const [direction, setDirection] = useState('ALL');

    const [status, setStatus] = useState('ALL');

    const [fromDate, setFromDate] = useState('');

    const [toDate, setToDate] = useState('');

    const [page, setPage] = useState(0);

    const [totalPages, setTotalPages] = useState(0);

    const [totalElements, setTotalElements] = useState(0);

    const [refreshCount, setRefreshCount] = useState(0);

    const pageSize = 10;

    // Fetch transactions from backend
    useEffect(() => {

        let active = true;

        const loadTransactions = async () => {

            setLoading(true);
            setError('');

            try {

                if (fromDate && toDate && fromDate > toDate) {

                    throw new Error(
                        'From date cannot be after To date.'
                    );
                }

                const response = await getTransactions({

                    page,
                    size: pageSize,
                    direction,
                    status,
                    fromDate,
                    toDate

                });

                if (!active) return;

                if (!Array.isArray(response.transactions)) {

                    throw new Error(
                        'Invalid transaction response.'
                    );
                }

                setTransactions(response.transactions);

                setTotalPages(response.totalPages ?? 0);

                setTotalElements(response.totalElements ?? 0);

            } catch (err) {

                if (!active) return;

                setTransactions([]);

                setTotalPages(0);

                setTotalElements(0);

                setError(
                    err.response?.data?.message ||
                    err.message ||
                    'Unable to load transactions.'
                );

            } finally {

                if (active) {
                    setLoading(false);
                }

            }
        };

        loadTransactions();

        return () => {
            active = false;
        };

    }, [
        page,
        direction,
        status,
        fromDate,
        toDate,
        refreshCount
    ]);

    // Refresh
    const handleRefresh = () => {

        setRefreshCount(previous => previous + 1);

    };

    // Reset filters
    const resetFilters = () => {

        setDirection('ALL');
        setStatus('ALL');
        setFromDate('');
        setToDate('');
        setPage(0);

    };

    // Date formatting
    const formatDate = (date) => {

        if (!date) return 'N/A';

        const utcDate = /Z$|[+-]\d{2}:\d{2}$/.test(date)
            ? date
            : date + 'Z';

        const value = new Date(utcDate);

        if (Number.isNaN(value.getTime())) {
            return 'N/A';
        }

        return value.toLocaleString('en-IN', {
            timeZone: 'Asia/Kolkata',
            day: '2-digit',
            month: '2-digit',
            year: 'numeric',
            hour: '2-digit',
            minute: '2-digit',
            second: '2-digit',
            hour12: true
        });
    };

    // Transaction status
    const getStatusClass = (value) => {

        switch (value) {

            case 'SUCCESS':
                return 'bg-success';

            case 'FAILED':
                return 'bg-danger';

            case 'PENDING':
                return 'bg-warning text-dark';

            default:
                return 'bg-secondary';

        }

    };

    return (

        <div className="transactions-container">

            {/* Page Header */}

            <div className="transactions-header">

                <div>

                    <h2>

                        <i className="bi bi-clock-history me-2" />

                        Transaction History

                    </h2>

                    <p>
                        View your banking transactions
                    </p>

                </div>

                <button
                    className="btn btn-outline-light"
                    onClick={handleRefresh}
                    disabled={loading}
                >

                    <i className="bi bi-arrow-clockwise me-2" />

                    Refresh

                </button>

            </div>

            {/* Transaction Count */}

            <div className="transaction-count-card">

                <i className="bi bi-receipt" />

                <div>

                    <p>Total Matching Transactions</p>

                    <h2>{loading ? '—' : totalElements}</h2>

                </div>

            </div>

            {/* Filters */}

            <div className="transaction-filter-card">

                <div className="transaction-filter-grid">

                    <div>

                        <label htmlFor="direction">
                            Transaction Direction
                        </label>

                        <select
                            id="direction"
                            className="form-select"
                            value={direction}
                            onChange={event => {

                                setDirection(event.target.value);
                                setPage(0);

                            }}
                        >

                            <option value="ALL">
                                All Transactions
                            </option>

                            <option value="DEBIT">
                                Money Sent
                            </option>

                            <option value="CREDIT">
                                Money Received
                            </option>

                        </select>

                    </div>

                    <div>

                        <label htmlFor="status">
                            Transaction Status
                        </label>

                        <select
                            id="status"
                            className="form-select"
                            value={status}
                            onChange={event => {

                                setStatus(event.target.value);
                                setPage(0);

                            }}
                        >

                            <option value="ALL">
                                All Statuses
                            </option>

                            <option value="SUCCESS">
                                Success
                            </option>

                            <option value="FAILED">
                                Failed
                            </option>

                            <option value="PENDING">
                                Pending
                            </option>

                            <option value="REVERSED">
                                Reversed
                            </option>

                        </select>

                    </div>

                    <div>

                        <label htmlFor="fromDate">
                            From Date
                        </label>

                        <input
                            id="fromDate"
                            type="date"
                            className="form-control"
                            value={fromDate}
                            max={toDate || undefined}
                            onChange={event => {

                                setFromDate(event.target.value);
                                setPage(0);

                            }}
                        />

                    </div>

                    <div>

                        <label htmlFor="toDate">
                            To Date
                        </label>

                        <input
                            id="toDate"
                            type="date"
                            className="form-control"
                            value={toDate}
                            min={fromDate || undefined}
                            onChange={event => {

                                setToDate(event.target.value);
                                setPage(0);

                            }}
                        />

                    </div>

                </div>

                <button
                    className="btn btn-outline-light mt-3"
                    onClick={resetFilters}
                >

                    <i className="bi bi-x-circle me-2" />

                    Reset Filters

                </button>

            </div>

            {/* Loading */}

            {loading && (

                <div
                    className="transaction-empty"
                    role="status"
                >

                    <div className="spinner-border text-light" />

                    <p className="mt-3">
                        Loading transactions...
                    </p>

                </div>

            )}

            {/* Error */}

            {!loading && error && (

                <div className="alert alert-danger" role="alert">

                    {error}

                    <button
                        className="btn btn-outline-danger ms-3"
                        onClick={handleRefresh}
                    >
                        Retry
                    </button>

                </div>

            )}

            {/* Empty Transactions */}

            {!loading && !error && transactions.length === 0 && (

                <div className="transaction-empty">

                    <i className="bi bi-receipt" />

                    <h4>No Transactions Found</h4>

                    <p>
                        Your matching transactions will appear here.
                    </p>

                </div>

            )}

            {/* Transaction List */}

            {!loading && !error && transactions.length > 0 && (

                <>

                    <div className="transaction-list">

                        {transactions.map(transaction => {

                            const isCredit =
                                transaction.direction === 'CREDIT';

                            const isDebit =
                                transaction.direction === 'DEBIT';

                            return (

                                <div
                                    className="transaction-card"
                                    key={transaction.transactionId}
                                >

                                    <div
                                        className={`transaction-icon ${
                                            isCredit
                                                ? 'credit-icon'
                                                : isDebit
                                                    ? 'debit-icon'
                                                    : 'internal-icon'
                                        }`}
                                    >

                                        <i
                                            className={`bi ${
                                                isCredit
                                                    ? 'bi-arrow-down-left'
                                                    : isDebit
                                                        ? 'bi-arrow-up-right'
                                                        : 'bi-arrow-left-right'
                                            }`}
                                        />

                                    </div>

                                    
                                    <div className="transaction-information">

                                        <h5>
                                            {isCredit
                                                ? 'Money Received'
                                                : isDebit
                                                    ? 'Money Sent'
                                                    : 'Internal Transfer'}
                                        </h5>

                                        <p>
                                            {isDebit
                                                ? `To: ${transaction.receiverName || 'N/A'}`
                                                : isCredit
                                                    ? `From: ${transaction.senderName || 'N/A'}`
                                                    : `From: ${transaction.senderName || 'N/A'}`}
                                        </p>

                                        {transaction.direction === 'INTERNAL' && (
                                            <p>
                                                To: {transaction.receiverName || 'N/A'}
                                            </p>
                                        )}

                                        <p>
                                            Reference: {transaction.referenceNumber}
                                        </p>

                                        <small>
                                            {formatDate(transaction.createdAt)}
                                        </small>

                                    </div>


                                    <div className="transaction-amount-section">

                                        <h5
                                            className={
                                                isCredit
                                                    ? 'credit-amount'
                                                    : isDebit
                                                        ? 'debit-amount'
                                                        : 'internal-amount'
                                            }
                                        >

                                            {isCredit
                                                ? '+ '
                                                : isDebit
                                                    ? '- '
                                                    : ''}

                                            {formatCurrency(
                                                transaction.amount
                                            )}

                                        </h5>

                                        <span
                                            className={`badge ${
                                                getStatusClass(
                                                    transaction.status
                                                )
                                            }`}
                                        >

                                            {transaction.status}

                                        </span>

                                    </div>

                                    <Link
                                        to={`/customer/transactions/${transaction.transactionId}`}
                                        className="btn btn-outline-light"
                                    >

                                        View Details

                                        <i className="bi bi-arrow-right ms-2" />

                                    </Link>

                                </div>

                            );

                        })}

                    </div>

                    {/* Pagination */}

                    <div className="transaction-pagination">

                        <button
                            className="btn btn-outline-light"
                            disabled={page === 0}
                            onClick={() => setPage(previous => previous - 1)}
                        >

                            Previous

                        </button>

                        <span>

                            Page {page + 1} of {totalPages}

                        </span>

                        <button
                            className="btn btn-outline-light"
                            disabled={page + 1 >= totalPages}
                            onClick={() => setPage(previous => previous + 1)}
                        >

                            Next

                        </button>

                    </div>

                </>

            )}

        </div>

    );

}