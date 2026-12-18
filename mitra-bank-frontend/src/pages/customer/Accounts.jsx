import { useState, useEffect } from 'react';

import { Link } from 'react-router-dom';

import { useAuth } from '../../context/AuthContext';

import {
    getCustomerAccounts
} from '../../services/accountService';

import {
    formatCurrency,
    maskAccountNumber
} from '../../utils/currencyFormatter';

import {
    getAccountStatusClass,
    getAccountStatusMessage
} from '../../utils/accountUtils';

import AccountSkeleton
    from '../../components/common/AccountSkeleton';

import '../../styles/accounts.css';

// ==========================================
// MITRA BANK - MY ACCOUNTS
// ==========================================

export default function Accounts() {

    const { user } = useAuth();

    const customerId = user?.customerId;

    // 1. Component state

    const [accounts, setAccounts] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [search, setSearch] = useState('');
    const [statusFilter, setStatusFilter] = useState('ALL');
    const [refreshCount, setRefreshCount] = useState(0);

    // 2. Load customer accounts

    useEffect(() => {

        let active = true;

        if (!customerId) {
            setLoading(false);
            setError('Customer information is unavailable.');
            return;
        }

        const loadAccounts = async () => {

            setLoading(true);
            setError('');

            try {

                const data = await getCustomerAccounts(customerId);

                if (!Array.isArray(data)) {
                    throw new Error('Invalid account response');
                }

                if (active) {
                    setAccounts(data);
                }

            } catch (error) {

                if (active) {
                    setAccounts([]);
                    setError(
                        error.response?.data?.message ||
                        'Unable to load bank accounts.'
                    );
                }

            } finally {

                if (active) {
                    setLoading(false);
                }
            }
        };

        loadAccounts();

        return () => {
            active = false;
        };

    }, [customerId, refreshCount]);

    // 3. Refresh accounts

    const handleRefresh = () => {
        setRefreshCount(previous => previous + 1);
    };

    // 4. Search and status filtering

    const filteredAccounts = accounts.filter(account => {

        const searchValue = search.trim().toLowerCase();

        const matchesSearch =
            String(account.accountType ?? '')
                .toLowerCase()
                .includes(searchValue)
            ||
            maskAccountNumber(account.accountNumber)
                .toLowerCase()
                .includes(searchValue);

        const matchesStatus =
            statusFilter === 'ALL' ||
            account.status === statusFilter;

        return matchesSearch && matchesStatus;
    });

    // 5. Loading state

    if (loading) {
        return (
            <div className="accounts-container">
                <h3>Loading bank accounts...</h3>
                <AccountSkeleton />
            </div>
        );
    }

    // 6. Error state

    if (error) {
        return (
            <div className="accounts-container">

                <div className="alert alert-danger">
                    {error}
                </div>

                <button
                    className="btn btn-primary"
                    onClick={handleRefresh}
                >
                    Try Again
                </button>

            </div>
        );
    }

    // 7. Accounts user interface

    return (

        <div className="accounts-container">

            <div className="accounts-header">

                <div>
                    <h2>My Bank Accounts</h2>
                    <p>View and manage your bank accounts</p>
                </div>

                <button
                    className="btn btn-outline-primary"
                    onClick={handleRefresh}
                >
                    <i className="bi bi-arrow-clockwise me-2" />
                    Refresh
                </button>

            </div>

            {/* Search and filters */}

            <div className="bank-accounts-filter">

                <input
                    type="search"
                    className="form-control"
                    placeholder="Search account type or last 4 digits"
                    aria-label="Search accounts"
                    value={search}
                    onChange={event => setSearch(event.target.value)}
                />

                <select
                    className="form-select"
                    aria-label="Filter account status"
                    value={statusFilter}
                    onChange={event => setStatusFilter(event.target.value)}
                >
                    <option value="ALL">All Statuses</option>
                    <option value="ACTIVE">Active</option>
                    <option value="BLOCKED">Blocked</option>
                    <option value="CLOSED">Closed</option>
                </select>

            </div>

            <p className="text-secondary mt-3">
                Showing {filteredAccounts.length} of{' '}
                {accounts.length} accounts
            </p>

            {/* Empty state */}

            {filteredAccounts.length === 0 ? (

                <div className="accounts-empty">

                    <i className="bi bi-wallet2" />

                    <h4>No Accounts Found</h4>

                    <p>
                        {accounts.length === 0
                            ? 'Please contact your bank administrator to create an account.'
                            : 'No accounts match your search or filter.'
                        }
                    </p>

                </div>

            ) : (

                <div className="bank-accounts-grid">

                    {filteredAccounts.map(account => (

                        <div
                            className="bank-account-item"
                            key={account.accountId}
                        >

                            <div className="bank-account-card">

                                <div className="d-flex justify-content-between align-items-center">

                                    <i className="bi bi-bank account-bank-icon" />

                                    <span className={`badge ${getAccountStatusClass(account.status)}`}>
                                        {account.status}
                                    </span>

                                </div>

                                <h5 className="mt-3">
                                    {account.accountType} Account
                                </h5>

                                <p className="text-secondary">
                                    {maskAccountNumber(account.accountNumber)}
                                </p>

                                <small>Account Balance</small>

                                <h3 className="account-balance">
                                    {formatCurrency(account.balance)}
                                </h3>

                                <p className="text-secondary small">
                                    {getAccountStatusMessage(account.status)}
                                </p>

                                <Link
                                    className="btn btn-primary w-100 mt-3"
                                    to={`/customer/accounts/${account.accountId}`}
                                >
                                    View Account Details
                                    <i className="bi bi-arrow-right ms-2" />
                                </Link>

                            </div>

                        </div>

                    ))}

                </div>

            )}

        </div>

    );
}