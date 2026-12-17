import Decimal from 'decimal.js';

// ==========================================
// 1. CHECK ACTIVE ACCOUNT
// ==========================================

export const isActiveAccount = (account) => {

    return account?.status === 'ACTIVE';

};

// ==========================================
// 2. CHECK BLOCKED ACCOUNT
// ==========================================

export const isBlockedAccount = (account) => {

    return account?.status === 'BLOCKED';

};

// ==========================================
// 3. CHECK CLOSED ACCOUNT
// ==========================================

export const isClosedAccount = (account) => {

    return account?.status === 'CLOSED';

};

// ==========================================
// 4. CHECK TRANSFER ELIGIBILITY
// ==========================================

export const canTransfer = (account) => {

    if (!isActiveAccount(account)) {
        return false;
    }

    return new Decimal(
        account.balance ?? 0
    ).greaterThan(0);

};

// ==========================================
// 5. GET ACCOUNT STATUS CSS CLASS
// ==========================================

export const getAccountStatusClass = (status) => {

    switch (status) {

        case 'ACTIVE':
            return 'bg-success';

        case 'BLOCKED':
            return 'bg-danger';

        case 'CLOSED':
            return 'bg-secondary';

        default:
            return 'bg-warning text-dark';
    }

};

// ==========================================
// 6. GET ACCOUNT STATUS MESSAGE
// ==========================================

export const getAccountStatusMessage = (status) => {

    switch (status) {

        case 'ACTIVE':
            return 'Account is active';

        case 'BLOCKED':
            return 'Transfers are disabled for this account';

        case 'CLOSED':
            return 'This account is permanently closed';

        default:
            return 'Account status is unavailable';
    }

};