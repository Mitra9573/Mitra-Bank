
import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';

import {
    getTransactionById
} from '../../services/transactionService';

import {
    formatCurrency
} from '../../utils/currencyFormatter';

import '../../styles/transactions.css';

export default function TransactionDetails() {

    const { transactionId } = useParams();

    const [transaction, setTransaction] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');

    useEffect(() => {

        let active = true;

        const loadTransaction = async () => {

            setLoading(true);
            setError('');
            setTransaction(null);

            try {

                const response = await getTransactionById(
                    transactionId
                );

                if (active) {
                    setTransaction(response);
                }

            } catch (err) {

                if (active) {
                    setError(
                        err.response?.data?.message ||
                        'Unable to retrieve transaction.'
                    );
                }

            } finally {

                if (active) {
                    setLoading(false);
                }

            }
        };

        loadTransaction();

        return () => {
            active = false;
        };

    }, [transactionId]);

    return (

        <div className="transaction-details-container">

            <Link
                to="/customer/transactions"
                className="btn btn-outline-light mb-4"
            >
                <i className="bi bi-arrow-left me-2" />
                Back to Transactions
            </Link>

            <h2 className="text-white mb-4">
                Transaction Details
            </h2>

            {loading && (
                <div className="transaction-empty" role="status">
                    <div className="spinner-border text-light" />
                    <p>Loading transaction...</p>
                </div>
            )}

            {!loading && error && (
                <div className="alert alert-danger">
                    {error}
                </div>
            )}

            {!loading && !error && transaction && (

                <div className="transaction-details-card">

                    <div className="transaction-details-banner">

                        <i className="bi bi-receipt" />

                        <p>Transaction Amount</p>

                        <h1>
                            {formatCurrency(transaction.amount)}
                        </h1>

                        <span
                            className={`badge ${
                                transaction.status === 'SUCCESS'
                                    ? 'bg-success'
                                    : 'bg-secondary'
                            }`}
                        >
                            {transaction.status}
                        </span>

                    </div>

                    <div className="transaction-detail-row">
                        <span>Transaction ID</span>
                        <strong>
                            {transaction.transactionId}
                        </strong>
                    </div>

                    <div className="transaction-detail-row">
                        <span>Reference Number</span>
                        <strong>
                            {transaction.referenceNumber}
                        </strong>
                    </div>

                    <div className="transaction-detail-row">
                        <span>Transaction Type</span>
                        <strong>
                            {transaction.transactionType}
                        </strong>
                    </div>

                    <div className="transaction-detail-row">
                        <span>Direction</span>
                        <strong>
                            {transaction.direction}
                        </strong>
                    </div>

                    {/* Sender Name */}

                    <div className="transaction-detail-row">
                        <span>Sender Name</span>
                        <strong>
                            {transaction.senderName || 'N/A'}
                        </strong>
                    </div>

                    {/* Receiver Name */}

                    <div className="transaction-detail-row">
                        <span>Receiver Name</span>
                        <strong>
                            {transaction.receiverName || 'N/A'}
                        </strong>
                    </div>

                    <div className="transaction-detail-row">
                        <span>From Account ID</span>
                        <strong>
                            {transaction.fromAccountId}
                        </strong>
                    </div>

                    <div className="transaction-detail-row">
                        <span>To Account ID</span>
                        <strong>
                            {transaction.toAccountId}
                        </strong>
                    </div>

                    <div className="transaction-detail-row">
                        <span>Transaction Date</span>
                        <strong>
                            {transaction.createdAt
                                ? new Date(
                                    transaction.createdAt.endsWith('Z') ||
                                    /[+-]\d{2}:\d{2}$/.test(transaction.createdAt)
                                        ? transaction.createdAt
                                        : transaction.createdAt + 'Z'
                                ).toLocaleString('en-IN', {
                                    timeZone: 'Asia/Kolkata',
                                    day: '2-digit',
                                    month: '2-digit',
                                    year: 'numeric',
                                    hour: '2-digit',
                                    minute: '2-digit',
                                    second: '2-digit',
                                    hour12: true
                                })
                                : 'N/A'}
                        </strong>
                    </div>

                    <div className="transaction-detail-row">
                        <span>Status</span>
                        <strong>
                            {transaction.status}
                        </strong>
                    </div>

                </div>

            )}

        </div>
    );
}
