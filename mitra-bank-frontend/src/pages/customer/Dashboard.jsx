import { useState, useEffect } from 'react';

import { useNavigate } from 'react-router-dom';

import Decimal from 'decimal.js';

import { useAuth } from '../../context/AuthContext';

import {
    getCustomerAccounts
} from '../../services/accountService';

import {
    formatCurrency,
    maskAccountNumber
} from '../../utils/currencyFormatter';

import {
    isActiveAccount,
    isBlockedAccount,
    isClosedAccount,
    canTransfer,
    getAccountStatusClass,
    getAccountStatusMessage
} from '../../utils/accountUtils';

import AccountSkeleton
    from '../../components/common/AccountSkeleton';

import '../../styles/dashboard.css';


// ==========================================
// CUSTOMER DASHBOARD
// ==========================================

export default function Dashboard() {

    // ==========================================
    // 1. AUTHENTICATION AND NAVIGATION
    // ==========================================

    const { user } = useAuth();

    const navigate = useNavigate();

    const customerId = user?.customerId;

    const transferFeatureEnabled = true;


    // ==========================================
    // 2. COMPONENT STATE
    // ==========================================

    const [accounts, setAccounts] = useState([]);

    const [loading, setLoading] = useState(true);

    const [error, setError] = useState('');

    const [refreshCount, setRefreshCount] = useState(0);


    // ==========================================
    // 3. FETCH CUSTOMER ACCOUNTS
    // ==========================================

    useEffect(() => {

        let active = true;

        if (!customerId) {

            setAccounts([]);

            setLoading(false);

            setError(
                'Please login to view your accounts.'
            );

            return;

        }

        const loadAccounts = async () => {

            setLoading(true);

            setError('');

            setAccounts([]);

            try {

                const data = await getCustomerAccounts(
                    customerId
                );

                // Validate API response

                if (!Array.isArray(data)) {

                    throw new Error(
                        'Invalid account response'
                    );

                }

                // Validate account balances

                const validBalances = data.every(account => {

                    try {

                        return account.balance != null &&
                            new Decimal(account.balance)
                                .isFinite();

                    } catch {

                        return false;

                    }

                });

                if (!validBalances) {

                    throw new Error(
                        'Invalid account balance received'
                    );

                }

                if (active) {

                    setAccounts(data);

                }

            } catch (err) {

                if (active) {

                    setAccounts([]);

                    const status = err.response?.status;

                    if (status === 401) {

                        setError(
                            'Your session has expired. Please login again.'
                        );

                    } else if (status === 403) {

                        setError(
                            'You are not authorized to view these accounts.'
                        );

                    } else {

                        setError(
                            'Unable to load accounts. Please try again.'
                        );

                    }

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


    // ==========================================
    // 4. ACCOUNT STATUS CALCULATIONS
    // ==========================================

    const totalAccounts = accounts.length;

    const activeAccounts = accounts.filter(
        isActiveAccount
    ).length;

    const blockedAccounts = accounts.filter(
        isBlockedAccount
    ).length;

    const closedAccounts = accounts.filter(
        isClosedAccount
    ).length;


    // ==========================================
    // 5. BALANCE CALCULATIONS
    // ==========================================

    const totalBalance = accounts.reduce(

        (total, account) =>
            total.plus(account.balance),

        new Decimal(0)

    );

    const activeAccountBalance = accounts

        .filter(isActiveAccount)

        .reduce(

            (total, account) =>
                total.plus(account.balance),

            new Decimal(0)

        );


    // ==========================================
    // 6. REFRESH ACCOUNTS
    // ==========================================

    const handleRefresh = () => {

        setRefreshCount(previous => previous + 1);

    };


    // ==========================================
    // 7. FUND TRANSFER NAVIGATION
    // ==========================================

    const handleTransfer = (account) => {

        if (
            !transferFeatureEnabled ||
            !canTransfer(account)
        ) {

            return;

        }

        navigate('/customer/transfer', {

            state: {

                fromAccountId: account.accountId

            }

        });

    };


    // ==========================================
    // 8. LOADING STATE
    // ==========================================

    if (loading) {

        return (

            <div className="dashboard-container">

                <div className="dashboard-header">

                    <div>

                        <h2 className="text-white">

                            Welcome, {user?.fullName || 'Customer'}

                        </h2>

                        <p className="text-light">

                            Loading your bank accounts...

                        </p>

                    </div>

                </div>

                <AccountSkeleton />

            </div>

        );

    }


    // ==========================================
    // 9. ERROR STATE
    // ==========================================

    if (error) {

        return (

            <div className="dashboard-container">

                <div
                    className="alert alert-danger text-center p-4"
                    role="alert"
                >

                    <i className="bi bi-exclamation-triangle fs-1" />

                    <h4 className="mt-3">

                        Unable to Load Accounts

                    </h4>

                    <p>{error}</p>

                    <button
                        type="button"
                        className="btn btn-primary"
                        onClick={handleRefresh}
                    >

                        <i className="bi bi-arrow-clockwise me-2" />

                        Try Again

                    </button>

                </div>

            </div>

        );

    }


    // ==========================================
    // 10. DASHBOARD USER INTERFACE
    // ==========================================

    return (

        <div className="dashboard-container">

            {/* =================================
                WELCOME HEADER
            ================================= */}

            <div className="dashboard-header">

                <div>

                    <h2 className="text-white">

                        Welcome, {user?.fullName || 'Customer'}

                    </h2>

                    <p className="text-light">

                        Manage your bank accounts and payments

                    </p>

                </div>

                <button
                    type="button"
                    className="btn btn-outline-light"
                    onClick={handleRefresh}
                    disabled={loading}
                >

                    <i className="bi bi-arrow-clockwise me-2" />

                    Refresh

                </button>

            </div>


            {/* =================================
                TOTAL ACCOUNT BALANCE
            ================================= */}

            <div className="balance-card">

                <p className="text-white">

                    <i className="bi bi-wallet2 me-2" />

                    Total Account Balance

                </p>

                <h1 className="text-white">

                    {formatCurrency(totalBalance)}

                </h1>

                <span className="text-light">

                    Across {totalAccounts} bank accounts

                </span>

                <hr />

                <div className="mt-3">

                    <small className="text-light">

                        Active Account Balance

                    </small>

                    <h4 className="mt-2 text-white">

                        {formatCurrency(activeAccountBalance)}

                    </h4>

                </div>

            </div>


            {/* =================================
                ACCOUNT SUMMARY GRID

                All four cards are inside
                the same grid container.
            ================================= */}

            <div className="bank-summary-grid">

                {/* Total Accounts */}

                <div className="summary-card">

                    <i className="bi bi-wallet2 text-primary" />

                    <p>Total Accounts</p>

                    <h3>{totalAccounts}</h3>

                </div>


                {/* Active Accounts */}

                <div className="summary-card">

                    <i className="bi bi-check-circle text-success" />

                    <p>Active Accounts</p>

                    <h3>{activeAccounts}</h3>

                </div>


                {/* Blocked Accounts */}

                <div className="summary-card">

                    <i className="bi bi-lock text-danger" />

                    <p>Blocked Accounts</p>

                    <h3>{blockedAccounts}</h3>

                </div>


                {/* Closed Accounts */}

                <div className="summary-card">

                    <i className="bi bi-x-circle text-secondary" />

                    <p>Closed Accounts</p>

                    <h3>{closedAccounts}</h3>

                </div>

            </div>


            {/* =================================
                MY BANK ACCOUNTS HEADING
            ================================= */}

            <h4 className="mt-4 mb-3 text-white">

                <i className="bi bi-bank me-2" />

                My Bank Accounts

            </h4>


            {/* =================================
                EMPTY ACCOUNT STATE
            ================================= */}

            {accounts.length === 0 ? (

                <div className="alert alert-info text-center p-4">

                    <i className="bi bi-wallet2 fs-1" />

                    <h4 className="mt-3">

                        No Bank Accounts Found

                    </h4>

                    <p>

                        You do not have any bank accounts yet.

                        Please contact your bank administrator.

                    </p>

                </div>

            ) : (

                /* =============================
                   ACCOUNT CARDS
                ============================= */

                <div className="row g-3">

                    {accounts.map(account => {

                        const transferAllowed =
                            transferFeatureEnabled &&
                            canTransfer(account);

                        return (

                            <div
                                className="col-12 col-md-6 col-xl-4"
                                key={account.accountId}
                            >

                                <div className="account-card">

                                    {/* Account icon and status */}

                                    <div className="d-flex justify-content-between align-items-center">

                                        <i className="bi bi-bank fs-3" />

                                        <span
                                            className={`badge ${
                                                getAccountStatusClass(
                                                    account.status
                                                )
                                            }`}
                                        >

                                            {account.status}

                                        </span>

                                    </div>


                                    {/* Account Type */}

                                    <h5 className="mt-3">

                                        {account.accountType} Account

                                    </h5>


                                    {/* Account Number */}

                                    <p className="text-secondary">

                                        {maskAccountNumber(
                                            account.accountNumber
                                        )}

                                    </p>


                                    {/* Account Balance */}

                                    <small>

                                        Account Balance

                                    </small>

                                    <h3 className="mt-2">

                                        {formatCurrency(
                                            account.balance
                                        )}

                                    </h3>


                                    {/* Account Status Message */}

                                    <p className="text-secondary mt-2">

                                        {getAccountStatusMessage(
                                            account.status
                                        )}

                                    </p>

                                    <hr />


                                    {/* Transfer Money Button */}

                                    <button
                                        type="button"

                                        className={`btn w-100 ${
                                            transferAllowed
                                                ? 'btn-primary'
                                                : 'btn-secondary'
                                        }`}

                                        disabled={!transferAllowed}

                                        onClick={() =>
                                            handleTransfer(account)
                                        }
                                    >

                                        <i
                                            className={`bi ${
                                                transferAllowed
                                                    ? 'bi-arrow-left-right'
                                                    : 'bi-lock'
                                            } me-2`}
                                        />

                                        {transferAllowed

                                            ? 'Transfer Money'

                                            : !transferFeatureEnabled

                                                ? 'Transfer Coming Soon'

                                                : 'Transfer Disabled'

                                        }

                                    </button>


                                    {/* Insufficient Balance Message */}

                                    {isActiveAccount(account) &&
                                        !canTransfer(account) && (

                                        <small className="text-danger d-block mt-2">

                                            Insufficient account balance

                                        </small>

                                    )}

                                </div>

                            </div>

                        );

                    })}

                </div>

            )}


            {/* =================================
                BANKING INFORMATION
            ================================= */}

            <div className="dashboard-security-note alert alert-light border mt-4">

                <i className="bi bi-shield-check text-success me-2" />

                Your account balances are retrieved
                from the banking server.

            </div>

        </div>

    );

}