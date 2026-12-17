import Decimal from 'decimal.js';

// ==========================================
// 1. FORMAT INDIAN CURRENCY
// ==========================================

export const formatCurrency = (amount) => {

    if (amount === null || amount === undefined) {
        return 'N/A';
    }

    try {

        const value = new Decimal(amount);

        if (!value.isFinite()) {
            return 'N/A';
        }

        const sign = value.isNegative() ? '-' : '';

        const [integer, fraction] = value
            .abs()
            .toFixed(2)
            .split('.');

        const formattedInteger =
            BigInt(integer).toLocaleString('en-IN');

        return `${sign}₹${formattedInteger}.${fraction}`;

    } catch {

        return 'N/A';

    }

};

// ==========================================
// 2. MASK BANK ACCOUNT NUMBER
// ==========================================

export const maskAccountNumber = (accountNumber) => {

    if (!accountNumber) {
        return 'N/A';
    }

    const account = String(accountNumber);

    return `XXXX XXXX ${account.slice(-4)}`;

};

// ==========================================
// 3. CALCULATE TOTAL ACCOUNT BALANCE
// ==========================================

export const calculateTotalBalance = (accounts = []) => {

    return accounts.reduce(

        (total, account) =>
            total.plus(account.balance),

        new Decimal(0)

    );

};

// ==========================================
// 4. CALCULATE ACTIVE ACCOUNT BALANCE
// ==========================================

export const calculateActiveBalance = (accounts = []) => {

    return accounts

        .filter(account => account.status === 'ACTIVE')

        .reduce(

            (total, account) =>
                total.plus(account.balance),

            new Decimal(0)

        );

};