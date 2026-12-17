import { useState, useEffect } from 'react';

import {
    useParams,
    Link
} from 'react-router-dom';

import {
    getAccountById
} from '../../services/accountService';

import {
    formatCurrency,
    maskAccountNumber
} from '../../utils/currencyFormatter';

import {
    getAccountStatusClass,
    getAccountStatusMessage
} from '../../utils/accountUtils';

import '../../styles/accounts.css';

export default function AccountDetails() {

    const { accountId } = useParams();

    const [account, setAccount] = useState(null);

    const [loading, setLoading] = useState(true);

    const [error, setError] = useState('');

    const [refreshCount, setRefreshCount] = useState(0);

    useEffect(() => {

        let active = true;

        const loadAccount = async () => {

            setLoading(true);

            setError('');

            setAccount(null);

            try {

                const data = await getAccountById(accountId);

                if (active) {

                    setAccount(data);

                }

            } catch (error) {

                if (active) {

                    setError(
                        error.response?.data?.message ||
                        'Unable to load account details.'
                    );

                }

            } finally {

                if (active) {

                    setLoading(false);

                }

            }

        };

        loadAccount();

        return () => {

            active = false;

        };

    }, [accountId, refreshCount]);

    const handleRefresh = () => {

        setRefreshCount(previous => previous + 1);

    };

    if (loading) {

        return (

            <div className="accounts-container text-center">

                <div
                    className="spinner-border text-primary"
                    role="status"
                    aria-label="Loading account details"
                />

                <p className="mt-3">

                    Loading account details...

                </p>

            </div>

        );

    }

    if (error || !account) {

        return (

            <div className="accounts-container">

                <div className="alert alert-danger">

                    {error || 'Account not found.'}

                </div>

                <button
                    className="btn btn-primary me-2"
                    onClick={handleRefresh}
                >

                    Try Again

                </button>

                <Link
                    to="/customer/accounts"
                    className="btn btn-outline-secondary"
                >

                    Back to Accounts

                </Link>

            </div>

        );

    }

    return (

        <div className="accounts-container">

            <Link
                to="/customer/accounts"
                className="btn btn-outline-secondary mb-4"
            >

                <i className="bi bi-arrow-left me-2" />

                Back to Accounts

            </Link>

            <div className="accounts-header">

                <div>

                    <h2>Account Details</h2>

                    <p>View your bank account information</p>

                </div>

                <button
                    className="btn btn-outline-primary"
                    onClick={handleRefresh}
                >

                    Refresh

                </button>

            </div>

            <div className="account-detail-balance">

                <p>Current Account Balance</p>

                <h1>{formatCurrency(account.balance)}</h1>

                <span>

                    {account.accountType} Account

                </span>

            </div>

            <div className="account-detail-card">

                <h4 className="mb-4">

                    Account Information

                </h4>

                <div className="account-detail-row">

                    <span>Account ID</span>

                    <strong>{account.accountId}</strong>

                </div>

                <div className="account-detail-row">

                    <span>Account Number</span>

                    <strong>

                        {maskAccountNumber(
                            account.accountNumber
                        )}

                    </strong>

                </div>

                <div className="account-detail-row">

                    <span>Account Type</span>

                    <strong>{account.accountType}</strong>

                </div>

                <div className="account-detail-row">

                    <span>Account Status</span>

                    <span className={`badge ${getAccountStatusClass(account.status)}`}>

                        {account.status}

                    </span>

                </div>

                <div className="account-detail-row">

                    <span>Current Balance</span>

                    <strong>

                        {formatCurrency(account.balance)}

                    </strong>

                </div>

                <div className="alert alert-info mt-4 mb-0">

                    {getAccountStatusMessage(account.status)}

                </div>

            </div>

        </div>

    );

}